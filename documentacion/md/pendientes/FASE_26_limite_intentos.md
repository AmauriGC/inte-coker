# FASE 26 · Límite de intentos al entrar

- Maestro: MAESTRO_proyecto.md
- Estado: Pendiente
- Fecha: 01/12/2026
- Traza: HU-S11 (#106, #247, #248) · `md/analisis/ANALISIS_seguridad.md` #1

## Objetivo

Frenar a quien prueba contraseñas sin límite en `POST /api/auth/login`.

## Cambios

- [ ] Back: contador de fallos por correo y por IP en memoria. Con 5 fallos seguidos se
  bloquea 15 minutos (valores en `app.login.*`). Un login correcto limpia el contador del
  correo.
- [ ] Back: respuesta 429 con mensaje en español y el tiempo que falta.
- [ ] Back: la IP sale de `X-Forwarded-For` solo cuando la petición llega por los proxys
  (nginx del front y del servidor).
- [ ] Front: "Entrar" muestra el mensaje del bloqueo.
- [ ] Pruebas: el sexto intento responde 429, otro correo no queda bloqueado y un login
  correcto reinicia el contador.

## Pruebas

- `./mvnw verify`, `npm run lint` y `npm run build`.
