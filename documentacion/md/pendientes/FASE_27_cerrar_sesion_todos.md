# FASE 27 · Cerrar sesión en todos los dispositivos

- Maestro: MAESTRO_proyecto.md
- Estado: Pendiente
- Fecha: 01/12/2026
- Traza: HU-S12 (#107, #249, #250) · `md/analisis/ANALISIS_seguridad.md` #2

## Objetivo

Poder revocar las sesiones abiertas (por ejemplo, un teléfono perdido). Hoy el refresh token
es un JWT sin registro y vale 7 días.

## Cambios

- [ ] Back: versión de sesión por usuario (`sesionVersion`). El refresh token la lleva; si no
  coincide, `/api/auth/refresh` responde 401.
- [ ] Back: `POST /api/cuenta/cerrar-sesiones` sube la versión. Cambiar la contraseña también.
- [ ] Front: botón "Cerrar sesión en todos los dispositivos" en Perfil y seguridad, con
  confirmación.
- [ ] Pruebas: después de cerrar sesiones, el refresh anterior ya no sirve y uno nuevo sí.

## Pruebas

- `./mvnw verify`, `npm run lint` y `npm run build`.
