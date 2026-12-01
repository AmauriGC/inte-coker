# FASE 29 · Notificaciones push

- Maestro: MAESTRO_proyecto.md
- Estado: En progreso (falta la credencial de Jenkins y la prueba en el teléfono)
- Fecha: 01/12/2026 (PR #279)
- Traza: HU-C12 (#77, #166 a #170) · `md/analisis/ANALISIS_push.md`

## Objetivo

Que los avisos de la cuenta (pedidos, entregas, existencias) lleguen como notificación del
teléfono aunque la app esté cerrada.

## Decisiones

- Cifrado propio en lugar de `nl.martijndwars:web-push`: esa librería arrastra BouncyCastle y
  un cliente HTTP viejo, y lleva años sin mantenimiento. RFC 8291 (aes128gcm) y RFC 8292
  (VAPID) caben en `CifradoPush` con el JDK (ECDH P-256, HKDF con HMAC-SHA256, AES-GCM) y jjwt
  (ES256), que ya estaba. Se comprueba con el vector oficial del RFC 8291.
- Sin claves VAPID el módulo queda apagado: `GET /api/push/clave` responde `activo: false`, el
  front oculta el interruptor y no se guarda ni se envía nada.
- Al cerrar sesión el navegador cancela su suscripción sin llamar al back (ya no hay sesión);
  el siguiente envío recibe 410 y la suscripción se borra sola.

## Cambios

- [x] Infra: `VAPID_PUBLICA`, `VAPID_PRIVADA` y `VAPID_ASUNTO` en `.env.example`, en el
  compose y en `app.push.*`. Claves de producción generadas en `env-main.env` (fuera del
  repositorio); las de pruebas van en `src/test/resources/application.properties`.
- [ ] Infra: subir el `env-main.env` nuevo a la credencial `gc-env-main` de Jenkins y
  desplegar (lo hace el usuario).
- [x] Back: módulo `push/`.
  - `SuscripcionPush` (tabla `suscripciones_push`: endpoint único, p256dh, auth, agente,
    usada_en; se borra con el usuario).
  - `GET /api/push/clave` (pública), `POST /api/push/suscripcion` (guarda o pasa a la cuenta
    actual), `POST /api/push/suscripcion/estado` y `DELETE /api/push/suscripcion` (solo la
    propia).
  - `PushService.alConfirmar` escucha cada `AvisoCorreo` con `@Async` y
    `@TransactionalEventListener`. Carga útil `{titulo, texto, ruta, tipo}`, `TTL` de 24 h y
    `Urgency` alta para pedidos y entregas. Con 404 o 410 la suscripción se borra.
  - `ClientePush` hace el POST con `java.net.http`; en las pruebas es un `@MockitoBean`.
- [x] Front: `sw.js` con `push` (notificación con icono y `tag` por ruta),
  `notificationclick` (enfoca la app y navega a la ruta, o abre una ventana) y
  `pushsubscriptionchange` (se vuelve a suscribir; la app la manda al back al abrirse).
- [x] Front: `notificaciones/push.js` y la fila "Avisos en este teléfono" en Cuenta. El
  permiso se pide solo con el toque; si está bloqueado explica cómo reactivarlo; en iPhone sin
  instalar lleva a la guía de instalación. `SesionProvider` sincroniza la suscripción al
  entrar y la olvida al salir o al expirar la sesión.
- [ ] Prueba en el teléfono con la app instalada.

## Pruebas

- `./mvnw verify`: 56 pruebas en verde.
  - `CifradoPushTest`: el cifrado coincide byte a byte con el apéndice A del RFC 8291; lo
    cifrado se descifra como lo haría el navegador; el JWT VAPID se verifica con la clave
    pública y lleva `aud` como texto.
  - `PushTest`: clave pública sin sesión, validación de la suscripción, mover de cuenta,
    borrar solo la propia y un aviso real (cambiar la contraseña) que llega cifrado al
    servicio simulado; con 410 la suscripción se borra.
- `npm run lint` y `npm run build` en verde.

## Para terminar

1. Jenkins: Administrar Jenkins, Credentials, `gc-env-main`, Update, subir
   `/home/cris/Escritorio/10A/coker/env-main.env` (ya trae las claves VAPID) y lanzar un build
   de `main`.
2. `https://gc-conford.duckdns.org/api/push/clave` debe responder `activo: true`.
3. En el teléfono (Android con Chrome, o iPhone con la app en inicio): Cuenta, encender
   "Avisos en este teléfono", aceptar el permiso, cerrar la app y provocar un aviso (por
   ejemplo, cambiar la contraseña o que el vendedor cambie el estado de un pedido).
