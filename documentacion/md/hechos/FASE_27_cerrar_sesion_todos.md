# FASE 27 · Cerrar sesión en todos los dispositivos

- Maestro: MAESTRO_proyecto.md
- Estado: Hecho
- Fecha: 01/12/2026 (PR #273)
- Traza: HU-S12 (#107, #249, #250) · `md/analisis/ANALISIS_seguridad.md` #2

## Objetivo

Poder revocar las sesiones abiertas (por ejemplo, un teléfono perdido). Hoy el refresh token
es un JWT sin registro y vale 7 días.

## Cambios

- [x] Back: columna `usuarios.sesion_version` (default 0, la agrega `ddl-auto=update`). El
  access y el refresh token la llevan en el claim `sv` (`TokenLeido`). Si no coincide, el
  filtro JWT responde 401 "Tu sesión se cerró, vuelve a entrar" y `/api/auth/refresh` también.
  Como el filtro ya carga al usuario en cada petición, la revocación es inmediata y sin
  consultas extra. Los tokens anteriores al cambio no traen `sv` y cuentan como 0.
- [x] Back: `POST /api/cuenta/cerrar-sesiones` sube la versión (cierra también la sesión
  actual). Cambiar la contraseña (en Cuenta, por recuperación o al activar) también la sube;
  `PUT /api/cuenta/password` devuelve un par nuevo de tokens para que este dispositivo siga
  dentro.
- [x] Front: botón "Cerrar sesión en todos los dispositivos" en Perfil y seguridad, con
  confirmación; al terminar sale y lleva a Entrar. `renovarSesion` en `SesionProvider`
  guarda los tokens nuevos al cambiar la contraseña.
- [x] Pruebas: después de cerrar sesiones, el refresh anterior ya no sirve y uno nuevo sí.

## Pruebas

- `./mvnw verify`: 49 pruebas en verde. `SesionesTest`: con dos dispositivos, cerrar sesiones
  invalida access y refresh de los dos y un login nuevo sí sirve; cambiar la contraseña deja
  vivo el par nuevo y revoca el del otro dispositivo.
- `npm run lint` y `npm run build` en verde.
- De paso se corrigió una carrera en la prueba de correo en segundo plano (fase 25): ahora
  espera con un `CountDownLatch`.
