# FASE 25 · Correos de cuenta en segundo plano

- Maestro: MAESTRO_proyecto.md
- Estado: En progreso
- Fecha: 01/12/2026
- Traza: HU-S13 (#108, #251) · `md/analisis/ANALISIS_seguridad.md` #3

## Objetivo

Que registrarse, pedir la recuperación de contraseña o invitar a un transportista no espere
al servidor SMTP. Hoy esos tres correos se mandan dentro de la petición; los avisos de los
módulos ya se mandan después del commit y en otro hilo (`AvisosCorreoListener`).

## Cambios

- [ ] Back: evento `CorreoCuenta` (verificación, recuperación e invitación) con el token ya
  generado. `AuthService` y `TransportistaService` lo publican en lugar de llamar a
  `CorreoService`.
- [ ] Back: `CorreosCuentaListener` con `@Async` y `@TransactionalEventListener`: solo se
  manda si la operación se guardó.
- [ ] Pruebas: los helpers que capturan el token del correo esperan con `timeout`.

## Pruebas

- `./mvnw verify` en verde.
- En local con correo apagado: el enlace sale en el log después de responder.
- En producción: el registro responde sin esperar a Gmail.
