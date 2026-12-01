# FASE 26 · Límite de intentos al entrar

- Maestro: MAESTRO_proyecto.md
- Estado: Hecho
- Fecha: 01/12/2026 (PR #270)
- Traza: HU-S11 (#106, #247, #248) · `md/analisis/ANALISIS_seguridad.md` #1

## Objetivo

Frenar a quien prueba contraseñas sin límite en `POST /api/auth/login`.

## Cambios

- [x] Back: `LimiteIntentosService`, contador de fallos en memoria (una sola instancia del
  back). 5 fallos seguidos del mismo correo o 20 de la misma IP bloquean 15 minutos; la IP
  tiene un máximo más alto porque varias personas pueden salir por la misma (escuela, datos
  móviles). Un login correcto limpia el contador del correo. Los registros vencidos se borran
  cada 10 minutos. Valores en `app.login.*` (`LOGIN_MAX_INTENTOS`, `LOGIN_MAX_INTENTOS_IP`,
  `LOGIN_BLOQUEO_MINUTOS`, opcionales en `.env`).
- [x] Back: `DemasiadosIntentosException` (429): "Demasiados intentos. Espera N minutos o
  restablece tu contraseña". Durante el bloqueo no se revisa la contraseña.
- [x] Back: `common/util/IpCliente`. `X-Forwarded-For` solo cuenta si la petición viene de una
  IP interna (el nginx del front) y se lee de derecha a izquierda: la primera IP pública es
  la que agregó el proxy HTTPS. Lo que el cliente escriba a la izquierda no cambia su IP y
  los valores que no son IP se ignoran (sin consultas al DNS).
- [x] Front: "Entrar" muestra "Entrada pausada por seguridad" con el mensaje del back y el
  enlace "Restablecer mi contraseña".
- [x] Pruebas: el sexto intento responde 429, otro correo no queda bloqueado y un login
  correcto reinicia el contador.

## Pruebas

- `./mvnw verify`: 47 pruebas en verde. `LimiteIntentosTest` (sexto intento 429, el bloqueo
  sigue desde otra IP, otro correo entra; login correcto reinicia; 20 correos desde una IP la
  bloquean; la IP no se falsea con la cabecera) e `IpClienteTest`.
- `npm run lint` y `npm run build` en verde.
- Producción: con un correo inexistente, cinco 401 y el sexto 429.
