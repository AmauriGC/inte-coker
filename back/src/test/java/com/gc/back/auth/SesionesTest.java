package com.gc.back.auth;

import com.gc.back.PruebaIntegracion;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cerrar sesión en todos los dispositivos y cambiar la contraseña revocan los tokens anteriores. */
class SesionesTest extends PruebaIntegracion {

    /** Entra como un dispositivo más; devuelve {access, refresh}. */
    private String[] dispositivo(String email, String password) throws Exception {
        String r = login(email, password).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return new String[]{JsonPath.read(r, "$.datos.accessToken"), JsonPath.read(r, "$.datos.refreshToken")};
    }

    private void yo(String access, int estado) throws Exception {
        mvc.perform(get("/api/auth/yo").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().is(estado));
    }

    @Test
    void cerrarSesionesRevocaLosTokensDeTodosLosDispositivos() throws Exception {
        String email = "sesiones.todas@prueba.com";
        usuarioConRoles(email, "CLIENTE");
        String[] telefono = dispositivo(email, PASSWORD);
        String[] compu = dispositivo(email, PASSWORD);
        yo(compu[0], 200);

        mvc.perform(post("/api/cuenta/cerrar-sesiones").header(HttpHeaders.AUTHORIZATION, "Bearer " + telefono[0]))
                .andExpect(status().isOk());

        mvc.perform(get("/api/auth/yo").header(HttpHeaders.AUTHORIZATION, "Bearer " + compu[0]))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Tu sesión se cerró, vuelve a entrar"));
        yo(telefono[0], 401);
        enviar("/api/auth/refresh", "{\"token\":\"%s\"}".formatted(compu[1]))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Tu sesión se cerró, vuelve a entrar"));
        enviar("/api/auth/refresh", "{\"token\":\"%s\"}".formatted(telefono[1])).andExpect(status().isUnauthorized());

        // Entrar otra vez da tokens que sí sirven, también para renovar.
        String[] nuevo = dispositivo(email, PASSWORD);
        yo(nuevo[0], 200);
        enviar("/api/auth/refresh", "{\"token\":\"%s\"}".formatted(nuevo[1])).andExpect(status().isOk());
    }

    @Test
    void cambiarLaContrasenaCierraLasOtrasSesionesYDejaEstaAbierta() throws Exception {
        String email = "sesiones.password@prueba.com";
        String nueva = "Mueble2027";
        usuarioConRoles(email, "CLIENTE");
        String[] telefono = dispositivo(email, PASSWORD);
        String[] compu = dispositivo(email, PASSWORD);

        String r = mvc.perform(put("/api/cuenta/password").header(HttpHeaders.AUTHORIZATION, "Bearer " + telefono[0])
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actual\":\"%s\",\"nueva\":\"%s\",\"confirmacion\":\"%s\"}".formatted(PASSWORD, nueva, nueva)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.tipo").value("Bearer"))
                .andReturn().getResponse().getContentAsString();

        yo(JsonPath.read(r, "$.datos.accessToken"), 200);
        enviar("/api/auth/refresh", "{\"token\":\"%s\"}".formatted((String) JsonPath.read(r, "$.datos.refreshToken")))
                .andExpect(status().isOk());
        yo(compu[0], 401);
        enviar("/api/auth/refresh", "{\"token\":\"%s\"}".formatted(compu[1])).andExpect(status().isUnauthorized());
    }
}
