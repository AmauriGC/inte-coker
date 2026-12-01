package com.gc.back.push.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Para borrar la suscripción de este navegador. */
public record EndpointPushRequest(
        @NotBlank(message = "Falta la dirección de la suscripción")
        @Size(max = 500, message = "La dirección de la suscripción es demasiado larga")
        String endpoint
) {
}
