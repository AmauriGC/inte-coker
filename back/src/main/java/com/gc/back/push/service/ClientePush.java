package com.gc.back.push.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/** Hace el POST al servicio push del navegador (FCM, Mozilla, Apple). En pruebas se simula. */
@Slf4j
@Component
public class ClientePush {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    /** Devuelve el código HTTP, o 0 si no hubo respuesta. */
    public int enviar(String endpoint, Map<String, String> cabeceras, byte[] cuerpo) {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofByteArray(cuerpo));
        cabeceras.forEach(peticion::header);
        try {
            HttpResponse<String> respuesta = http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
            if (respuesta.statusCode() >= 400) {
                log.warn("El servicio push respondió {}: {}", respuesta.statusCode(),
                        respuesta.body().length() > 200 ? respuesta.body().substring(0, 200) : respuesta.body());
            }
            return respuesta.statusCode();
        } catch (IOException ex) {
            log.warn("No se pudo contactar al servicio push: {}", ex.getMessage());
            return 0;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return 0;
        }
    }
}
