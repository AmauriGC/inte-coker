package com.gc.back.correo.dto;

/**
 * Correo de la cuenta (verificación, recuperación o invitación) que se publica como evento y
 * se envía después de confirmar la transacción y en otro hilo, para que la respuesta no espere
 * al servidor SMTP. A diferencia de {@link AvisoCorreo}, no deja aviso en la bandeja.
 *
 * @param token    token en claro del enlace; en base solo se guarda su hash
 * @param vendedor nombre del vendedor que invita (solo para INVITACION)
 */
public record CorreoCuenta(Tipo tipo, String email, String nombre, String token, String vendedor) {

    public enum Tipo { VERIFICACION, RECUPERACION, INVITACION }

    public static CorreoCuenta verificacion(String email, String nombre, String token) {
        return new CorreoCuenta(Tipo.VERIFICACION, email, nombre, token, null);
    }

    public static CorreoCuenta recuperacion(String email, String nombre, String token) {
        return new CorreoCuenta(Tipo.RECUPERACION, email, nombre, token, null);
    }

    public static CorreoCuenta invitacion(String email, String nombre, String vendedor, String token) {
        return new CorreoCuenta(Tipo.INVITACION, email, nombre, token, vendedor);
    }
}
