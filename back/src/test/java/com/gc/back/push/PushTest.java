package com.gc.back.push;

import com.gc.back.PruebaIntegracion;
import com.gc.back.push.repository.SuscripcionPushRepository;
import com.gc.back.push.service.CifradoPush;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Suscripciones push y envío después del commit, con el servicio push simulado. */
class PushTest extends PruebaIntegracion {

    private static final byte[] AUTH = CifradoPush.base64("BTBZMqHH6r4Tts7J_aSIgg");

    @Autowired
    private SuscripcionPushRepository suscripciones;

    private ResultActions suscribir(String token, String endpoint, KeyPair navegador) throws Exception {
        String p256dh = CifradoPush.base64(CifradoPush.punto((ECPublicKey) navegador.getPublic()));
        return mvc.perform(post("/api/push/suscripcion").header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"endpoint\":\"%s\",\"p256dh\":\"%s\",\"auth\":\"%s\",\"agente\":\"Chrome en Android\"}"
                        .formatted(endpoint, p256dh, CifradoPush.base64(AUTH))));
    }

    private ResultActions estado(String token, String endpoint) throws Exception {
        return mvc.perform(post("/api/push/suscripcion/estado").header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"endpoint\":\"%s\"}".formatted(endpoint)));
    }

    @Test
    void laClavePublicaEsPublicaYSuscribirPideSesion() throws Exception {
        mvc.perform(get("/api/push/clave"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.activo").value(true))
                .andExpect(jsonPath("$.datos.clave").isNotEmpty());
        mvc.perform(post("/api/push/suscripcion").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validaLaSuscripcion() throws Exception {
        String yo = usuarioConRoles("push.valida@prueba.com", "CLIENTE");
        mvc.perform(post("/api/push/suscripcion").header(HttpHeaders.AUTHORIZATION, yo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\":\"http://inseguro\",\"p256dh\":\"corta\",\"auth\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.endpoint").value("La dirección de la suscripción debe ser https"))
                .andExpect(jsonPath("$.errores.p256dh").value("La clave de la suscripción no es válida"));
    }

    @Test
    void guardaMueveDeCuentaYBorraLaSuscripcion() throws Exception {
        String ana = usuarioConRoles("push.ana@prueba.com", "CLIENTE");
        String beto = usuarioConRoles("push.beto@prueba.com", "CLIENTE");
        String endpoint = "https://fcm.googleapis.com/fcm/send/compartido-1";
        KeyPair navegador = CifradoPush.parNuevo();

        suscribir(ana, endpoint, navegador).andExpect(status().isOk()).andExpect(jsonPath("$.datos.suscrito").value(true));
        estado(ana, endpoint).andExpect(jsonPath("$.datos.suscrito").value(true));

        // Mismo teléfono, otra cuenta: la suscripción pasa a Beto.
        suscribir(beto, endpoint, navegador).andExpect(status().isOk());
        estado(ana, endpoint).andExpect(jsonPath("$.datos.suscrito").value(false));
        estado(beto, endpoint).andExpect(jsonPath("$.datos.suscrito").value(true));
        assertThat(suscripciones.findByEndpoint(endpoint)).isPresent();

        // Ana no puede borrar la de Beto; Beto sí.
        mvc.perform(delete("/api/push/suscripcion").header(HttpHeaders.AUTHORIZATION, ana)
                .contentType(MediaType.APPLICATION_JSON).content("{\"endpoint\":\"%s\"}".formatted(endpoint)))
                .andExpect(status().isOk());
        assertThat(suscripciones.findByEndpoint(endpoint)).isPresent();
        mvc.perform(delete("/api/push/suscripcion").header(HttpHeaders.AUTHORIZATION, beto)
                .contentType(MediaType.APPLICATION_JSON).content("{\"endpoint\":\"%s\"}".formatted(endpoint)))
                .andExpect(status().isOk());
        assertThat(suscripciones.findByEndpoint(endpoint)).isEmpty();
    }

    @SuppressWarnings("unchecked")
    @Test
    void unAvisoLlegaCifradoYUnaSuscripcionVencidaSeBorra() throws Exception {
        String email = "push.aviso@prueba.com";
        String yo = usuarioConRoles(email, "CLIENTE");
        String endpoint = "https://fcm.googleapis.com/fcm/send/vencida-1";
        KeyPair navegador = CifradoPush.parNuevo();
        suscribir(yo, endpoint, navegador).andExpect(status().isOk());
        when(clientePush.enviar(eq(endpoint), anyMap(), any(byte[].class))).thenReturn(410);

        // Cambiar la contraseña publica un AvisoCorreo para la cuenta.
        mvc.perform(put("/api/cuenta/password").header(HttpHeaders.AUTHORIZATION, yo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actual\":\"%s\",\"nueva\":\"Mueble2099\",\"confirmacion\":\"Mueble2099\"}".formatted(PASSWORD)))
                .andExpect(status().isOk());

        ArgumentCaptor<Map<String, String>> cabeceras = ArgumentCaptor.forClass(Map.class);
        ArgumentCaptor<byte[]> cuerpo = ArgumentCaptor.forClass(byte[].class);
        verify(clientePush, timeout(5000)).enviar(eq(endpoint), cabeceras.capture(), cuerpo.capture());

        assertThat(cabeceras.getValue()).containsEntry("Content-Encoding", "aes128gcm")
                .containsEntry("TTL", "86400").containsKey("Urgency");
        assertThat(cabeceras.getValue().get("Authorization")).startsWith("vapid t=");
        String mensaje = new String(DescifradoPush.descifrar(cuerpo.getValue(), navegador, AUTH), StandardCharsets.UTF_8);
        assertThat(mensaje).contains("\"titulo\":\"Tu contraseña cambió\"").contains("\"ruta\":\"/cuenta/perfil\"");

        // El servicio push respondió 410: la suscripción ya no existe.
        for (int i = 0; i < 50 && suscripciones.findByEndpoint(endpoint).isPresent(); i++) {
            Thread.sleep(100);
        }
        assertThat(suscripciones.findByEndpoint(endpoint)).isEmpty();
    }
}
