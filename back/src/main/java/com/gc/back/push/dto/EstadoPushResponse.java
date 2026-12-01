package com.gc.back.push.dto;

/** Si este navegador (su endpoint) ya recibe los avisos de la cuenta actual. */
public record EstadoPushResponse(boolean suscrito) {
}
