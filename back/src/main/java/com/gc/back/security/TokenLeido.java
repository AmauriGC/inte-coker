package com.gc.back.security;

/**
 * Lo que trae un JWT válido: el correo y la versión de sesión con que se emitió.
 * Si la versión ya no coincide con la del usuario, el token quedó revocado.
 */
public record TokenLeido(String email, int versionSesion) {
}
