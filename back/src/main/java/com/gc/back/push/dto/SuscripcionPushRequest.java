package com.gc.back.push.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Suscripción que entrega {@code pushManager.subscribe()} en el navegador.
 * Las claves vienen en Base64 URL sin relleno.
 */
public record SuscripcionPushRequest(
        @NotBlank(message = "Falta la dirección de la suscripción")
        @Size(max = 500, message = "La dirección de la suscripción es demasiado larga")
        @Pattern(regexp = "https://\\S+", message = "La dirección de la suscripción debe ser https")
        String endpoint,

        @NotBlank(message = "Falta la clave de la suscripción")
        @Pattern(regexp = "[A-Za-z0-9_-]{80,100}={0,2}", message = "La clave de la suscripción no es válida")
        String p256dh,

        @NotBlank(message = "Falta el secreto de la suscripción")
        @Pattern(regexp = "[A-Za-z0-9_-]{16,30}={0,2}", message = "El secreto de la suscripción no es válido")
        String auth,

        @Size(max = 150, message = "El nombre del navegador es demasiado largo")
        String agente
) {
}
