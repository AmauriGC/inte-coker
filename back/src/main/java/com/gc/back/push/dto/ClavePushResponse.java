package com.gc.back.push.dto;

/**
 * Clave pública VAPID para {@code pushManager.subscribe()}.
 *
 * @param activo false si el servidor no tiene claves VAPID: el front oculta el interruptor
 */
public record ClavePushResponse(String clave, boolean activo) {
}
