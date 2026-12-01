package com.gc.back.auth;

import com.gc.back.PruebaIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Límite de intentos al entrar. Cada prueba entra desde su propia IP pública (cabecera
 * X-Forwarded-For desde 127.0.0.1, como hace el nginx del front) para no mezclar contadores.
 */
class LimiteIntentosTest extends PruebaIntegracion {

    private ResultActions entrar(String email, String password, String ip) throws Exception {
        return mvc.perform(post("/api/auth/login").header("X-Forwarded-For", ip)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
    }

    @Test
    void alSextoIntentoElCorreoQuedaBloqueado() throws Exception {
        String email = "bloqueo.correo@prueba.com";
        String ip = "198.51.100.10";
        usuarioConRoles(email, "CLIENTE");

        for (int i = 0; i < 5; i++) {
            entrar(email, "Equivocada1", ip).andExpect(status().isUnauthorized());
        }
        entrar(email, PASSWORD, ip)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.exito").value(false))
                .andExpect(jsonPath("$.mensaje").value("Demasiados intentos. Espera 15 minutos o restablece tu contraseña"));
        // Desde otra IP el correo sigue bloqueado; otro correo desde la misma IP no.
        entrar(email, PASSWORD, "198.51.100.11").andExpect(status().isTooManyRequests());
        entrar(ADMIN_EMAIL, ADMIN_PASSWORD, ip).andExpect(status().isOk());
    }

    @Test
    void unLoginCorrectoReiniciaElContador() throws Exception {
        String email = "bloqueo.reinicio@prueba.com";
        String ip = "198.51.100.20";
        usuarioConRoles(email, "CLIENTE");

        for (int i = 0; i < 4; i++) {
            entrar(email, "Equivocada1", ip).andExpect(status().isUnauthorized());
        }
        entrar(email, PASSWORD, ip).andExpect(status().isOk());
        for (int i = 0; i < 4; i++) {
            entrar(email, "Equivocada1", ip).andExpect(status().isUnauthorized());
        }
        entrar(email, PASSWORD, ip).andExpect(status().isOk());
    }

    @Test
    void muchosCorreosDesdeLaMismaIpLaBloquean() throws Exception {
        String ip = "198.51.100.30";
        for (int i = 0; i < 20; i++) {
            entrar("nadie" + i + "@prueba.com", "Equivocada1", ip).andExpect(status().isUnauthorized());
        }
        entrar(ADMIN_EMAIL, ADMIN_PASSWORD, ip).andExpect(status().isTooManyRequests());
        entrar(ADMIN_EMAIL, ADMIN_PASSWORD, "198.51.100.31").andExpect(status().isOk());
    }

    @Test
    void laIpNoSeFalseaConLaCabecera() throws Exception {
        // El cliente manda una IP inventada a la izquierda; el proxy agrega la real a la derecha.
        String real = "198.51.100.40";
        for (int i = 0; i < 20; i++) {
            entrar("falsa" + i + "@prueba.com", "Equivocada1", "203.0.113." + i + ", " + real)
                    .andExpect(status().isUnauthorized());
        }
        entrar(ADMIN_EMAIL, ADMIN_PASSWORD, "203.0.113.99, " + real).andExpect(status().isTooManyRequests());
    }
}
