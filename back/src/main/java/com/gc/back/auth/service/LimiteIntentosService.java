package com.gc.back.auth.service;

import com.gc.back.auth.exception.DemasiadosIntentosException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límite de intentos fallidos al entrar, en memoria (una sola instancia del back).
 * Cuenta por correo y por IP. Al llegar al máximo, esa llave queda bloqueada el tiempo
 * configurado. Un login correcto limpia el contador del correo. Los fallos viejos se
 * olvidan cuando pasa la ventana sin nuevos fallos.
 * La IP tiene un máximo más alto: varias personas pueden salir por la misma IP (una red
 * de escuela o de datos móviles).
 */
@Service
public class LimiteIntentosService {

    private final int maxPorCorreo;
    private final int maxPorIp;
    private final Duration bloqueo;
    private final Clock reloj;
    private final Map<String, Registro> registros = new ConcurrentHashMap<>();

    public LimiteIntentosService(@Value("${app.login.max-intentos:5}") int maxPorCorreo,
                                 @Value("${app.login.max-intentos-ip:20}") int maxPorIp,
                                 @Value("${app.login.bloqueo-minutos:15}") long bloqueoMinutos) {
        this.maxPorCorreo = maxPorCorreo;
        this.maxPorIp = maxPorIp;
        this.bloqueo = Duration.ofMinutes(bloqueoMinutos);
        this.reloj = Clock.systemUTC();
    }

    /** Lanza 429 si el correo o la IP están bloqueados. */
    public void revisar(String email, String ip) {
        Instant ahora = reloj.instant();
        Instant hasta = mayor(bloqueadoHasta(llaveCorreo(email), ahora), bloqueadoHasta(llaveIp(ip), ahora));
        if (hasta != null) {
            long minutos = Math.max(1, (Duration.between(ahora, hasta).toSeconds() + 59) / 60);
            throw new DemasiadosIntentosException("Demasiados intentos. Espera " + minutos
                    + (minutos == 1 ? " minuto" : " minutos") + " o restablece tu contraseña");
        }
    }

    public void fallo(String email, String ip) {
        Instant ahora = reloj.instant();
        sumar(llaveCorreo(email), maxPorCorreo, ahora);
        sumar(llaveIp(ip), maxPorIp, ahora);
    }

    public void exito(String email) {
        registros.remove(llaveCorreo(email));
    }

    /** Borra los registros que ya no bloquean ni cuentan, para no crecer sin límite. */
    @Scheduled(fixedDelay = 600_000)
    public void limpiar() {
        Instant ahora = reloj.instant();
        registros.entrySet().removeIf(e -> e.getValue().vencido(ahora, bloqueo));
    }

    private void sumar(String llave, int maximo, Instant ahora) {
        registros.compute(llave, (k, r) -> {
            Registro actual = (r == null || r.vencido(ahora, bloqueo)) ? new Registro(0, ahora, null) : r;
            int fallos = actual.fallos() + 1;
            Instant hasta = fallos >= maximo ? ahora.plus(bloqueo) : actual.bloqueadoHasta();
            return new Registro(fallos >= maximo ? 0 : fallos, ahora, hasta);
        });
    }

    private Instant bloqueadoHasta(String llave, Instant ahora) {
        Registro r = registros.get(llave);
        return (r != null && r.bloqueadoHasta() != null && r.bloqueadoHasta().isAfter(ahora)) ? r.bloqueadoHasta() : null;
    }

    private static Instant mayor(Instant a, Instant b) {
        if (a == null) {
            return b;
        }
        return (b == null || a.isAfter(b)) ? a : b;
    }

    private static String llaveCorreo(String email) {
        return "correo:" + (email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
    }

    private static String llaveIp(String ip) {
        return "ip:" + ip;
    }

    /** Fallos seguidos, cuándo fue el último y hasta cuándo dura el bloqueo (si hay). */
    private record Registro(int fallos, Instant ultimo, Instant bloqueadoHasta) {

        boolean vencido(Instant ahora, Duration ventana) {
            boolean sinBloqueo = bloqueadoHasta == null || !bloqueadoHasta.isAfter(ahora);
            return sinBloqueo && ultimo.plus(ventana).isBefore(ahora);
        }
    }
}
