# FASE 25 · Correos de cuenta en segundo plano

- Maestro: MAESTRO_proyecto.md
- Estado: Hecho
- Fecha: 01/12/2026 (PR #267)
- Traza: HU-S13 (#108, #251) · `md/analisis/ANALISIS_seguridad.md` #3

## Objetivo

Que registrarse, pedir la recuperación de contraseña o invitar a un transportista no espere
al servidor SMTP. Hoy esos tres correos se mandan dentro de la petición; los avisos de los
módulos ya se mandan después del commit y en otro hilo (`AvisosCorreoListener`).

## Cambios

- [x] Back: evento `CorreoCuenta` (verificación, recuperación e invitación) con el token ya
  generado. `AuthService` y `TransportistaService` lo publican en lugar de llamar a
  `CorreoService`.
- [x] Back: `CorreosCuentaListener` con `@Async` y `@TransactionalEventListener`: solo se
  manda si la operación se guardó.
- [x] Pruebas: los helpers que capturan el token del correo esperan con `timeout`.

## Pruebas

- `./mvnw verify`: 39 pruebas en verde. La nueva `elCorreoDeVerificacionSaleEnSegundoPlano`
  comprueba que `enviarVerificacion` corre en otro hilo que el de la petición.
- Los helpers `tokenDeVerificacion` y `tokenDeInvitacion` y la recuperación esperan el correo
  hasta 5 s (`timeout(5000)`), como ya hacían las pruebas de avisos.
- `CorreoCuenta` no deja aviso en la bandeja: solo `AvisoCorreo` lo hace.
