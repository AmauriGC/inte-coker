package com.gc.back.correo.service;

import com.gc.back.correo.dto.CorreoCuenta;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Envía los {@link CorreoCuenta} solo si la operación se guardó (después del commit) y en
 * segundo plano: registrarse, pedir la recuperación o invitar no esperan a Gmail.
 */
@Component
@RequiredArgsConstructor
public class CorreosCuentaListener {

    private final CorreoService correoService;

    @Async
    @TransactionalEventListener
    public void alConfirmar(CorreoCuenta correo) {
        switch (correo.tipo()) {
            case VERIFICACION -> correoService.enviarVerificacion(correo.email(), correo.nombre(), correo.token());
            case RECUPERACION -> correoService.enviarRecuperacion(correo.email(), correo.nombre(), correo.token());
            case INVITACION -> correoService.enviarInvitacion(correo.email(), correo.nombre(), correo.vendedor(), correo.token());
        }
    }
}
