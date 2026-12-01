package com.gc.back.auth.exception;

import com.gc.back.common.exception.ApiException;
import org.springframework.http.HttpStatus;

/** 429: demasiados intentos fallidos de entrar; hay que esperar a que pase el bloqueo. */
public class DemasiadosIntentosException extends ApiException {

    public DemasiadosIntentosException(String mensaje) {
        super(HttpStatus.TOO_MANY_REQUESTS, mensaje);
    }
}
