package com.gc.back.push.service;

import com.gc.back.common.exception.ReglaNegocioException;
import com.gc.back.correo.dto.AvisoCorreo;
import com.gc.back.notificacion.service.NotificacionService;
import com.gc.back.push.dto.ClavePushResponse;
import com.gc.back.push.dto.EstadoPushResponse;
import com.gc.back.push.dto.SuscripcionPushRequest;
import com.gc.back.push.entity.SuscripcionPush;
import com.gc.back.push.repository.SuscripcionPushRepository;
import com.gc.back.security.UsuarioPrincipal;
import com.gc.back.usuario.service.UsuarioService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.ObjectMapper;

import java.security.GeneralSecurityException;
import java.security.interfaces.ECPrivateKey;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Avisos push al teléfono. Cada {@link AvisoCorreo} que se confirma (después del commit y en
 * segundo plano, igual que el correo) se manda también a los navegadores suscritos de la cuenta.
 * Sin claves VAPID en el .env, push queda apagado: no se guardan suscripciones ni se envía nada.
 */
@Slf4j
@Service
public class PushService {

    private static final Set<String> URGENTES = Set.of("pedido", "entrega");
    private static final long TTL_SEGUNDOS = 24 * 3600;

    private final SuscripcionPushRepository suscripciones;
    private final UsuarioService usuarioService;
    private final ClientePush cliente;
    private final ObjectMapper json;
    private final String publica;
    private final String asunto;
    private final ECPrivateKey privada;

    public PushService(SuscripcionPushRepository suscripciones,
                       UsuarioService usuarioService,
                       ClientePush cliente,
                       ObjectMapper json,
                       @Value("${app.push.publica:}") String publica,
                       @Value("${app.push.privada:}") String privada,
                       @Value("${app.push.asunto:}") String asunto) {
        this.suscripciones = suscripciones;
        this.usuarioService = usuarioService;
        this.cliente = cliente;
        this.json = json;
        this.asunto = asunto.isBlank() ? "mailto:soporte@gc-confort.local" : asunto.trim();
        ECPrivateKey clave = null;
        String clavePublica = "";
        if (!publica.isBlank() && !privada.isBlank()) {
            try {
                CifradoPush.publica(CifradoPush.base64(publica));
                clave = CifradoPush.privada(CifradoPush.base64(privada));
                clavePublica = publica.trim().replace("=", "");
            } catch (GeneralSecurityException | IllegalArgumentException ex) {
                log.warn("Las claves VAPID no son válidas; los avisos push quedan apagados: {}", ex.getMessage());
            }
        } else {
            log.info("Sin VAPID_PUBLICA y VAPID_PRIVADA: los avisos push quedan apagados");
        }
        this.privada = clave;
        this.publica = clavePublica;
    }

    public boolean activo() {
        return privada != null;
    }

    public ClavePushResponse clave() {
        return new ClavePushResponse(activo() ? publica : null, activo());
    }

    /** Guarda la suscripción de este navegador. Si era de otra cuenta, pasa a la actual. */
    @Transactional
    public EstadoPushResponse guardar(SuscripcionPushRequest request, UsuarioPrincipal actual) {
        if (!activo()) {
            throw new ReglaNegocioException("Los avisos en el teléfono no están disponibles por ahora");
        }
        SuscripcionPush s = suscripciones.findByEndpoint(request.endpoint()).orElseGet(SuscripcionPush::new);
        s.setUsuario(usuarioService.obtenerEntidad(actual.id()));
        s.setEndpoint(request.endpoint());
        s.setP256dh(request.p256dh().replace("=", ""));
        s.setAuth(request.auth().replace("=", ""));
        s.setAgente(request.agente() == null || request.agente().isBlank() ? null : request.agente().trim());
        suscripciones.save(s);
        return new EstadoPushResponse(true);
    }

    @Transactional
    public void borrar(String endpoint, UsuarioPrincipal actual) {
        suscripciones.borrarDeUsuario(endpoint, actual.id());
    }

    @Transactional(readOnly = true)
    public EstadoPushResponse estado(String endpoint, UsuarioPrincipal actual) {
        return new EstadoPushResponse(activo() && suscripciones.existsByEndpointAndUsuarioId(endpoint, actual.id()));
    }

    @Async
    @TransactionalEventListener
    public void alConfirmar(AvisoCorreo aviso) {
        if (!activo()) {
            return;
        }
        List<SuscripcionPush> destinos = suscripciones.findByUsuarioEmail(UsuarioService.normalizarEmail(aviso.email()));
        if (destinos.isEmpty()) {
            return;
        }
        String tipo = aviso.tipo() != null ? aviso.tipo() : NotificacionService.tipoDe(aviso.ruta());
        Map<String, String> datos = new LinkedHashMap<>();
        datos.put("titulo", recortar(aviso.titulo(), 120));
        datos.put("texto", recortar(aviso.texto(), 300));
        datos.put("ruta", aviso.ruta() == null ? "/avisos" : aviso.ruta());
        datos.put("tipo", tipo);
        byte[] mensaje = json.writeValueAsBytes(datos);
        for (SuscripcionPush s : destinos) {
            enviar(s, mensaje, URGENTES.contains(tipo) ? "high" : "normal");
        }
    }

    /** Cifra y manda; si el servicio push dice que la suscripción ya no existe (404/410), se borra. */
    void enviar(SuscripcionPush s, byte[] mensaje, String urgencia) {
        try {
            byte[] cuerpo = CifradoPush.cifrar(mensaje, CifradoPush.base64(s.getP256dh()), CifradoPush.base64(s.getAuth()));
            Map<String, String> cabeceras = Map.of(
                    "Authorization", CifradoPush.autorizacion(s.getEndpoint(), asunto, privada, publica, Instant.now()),
                    "Content-Encoding", "aes128gcm",
                    "Content-Type", "application/octet-stream",
                    "TTL", String.valueOf(TTL_SEGUNDOS),
                    "Urgency", urgencia);
            int estado = cliente.enviar(s.getEndpoint(), cabeceras, cuerpo);
            if (estado == 404 || estado == 410) {
                suscripciones.borrarPorEndpoint(s.getEndpoint());
                log.info("Suscripción push vencida, se borró (respuesta {})", estado);
            } else if (estado >= 200 && estado < 300) {
                s.setUsadaEn(Instant.now());
                suscripciones.save(s);
            }
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            log.warn("No se pudo cifrar el aviso push: {}", ex.getMessage());
        }
    }

    private static String recortar(String texto, int maximo) {
        if (texto == null) {
            return "";
        }
        return texto.length() <= maximo ? texto : texto.substring(0, maximo - 1) + "…";
    }
}
