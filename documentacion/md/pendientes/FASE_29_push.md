# FASE 29 · Notificaciones push

- Maestro: MAESTRO_proyecto.md
- Estado: Pendiente
- Fecha: 01/12/2026
- Traza: HU-C12 (#77, #166 a #170) · `md/analisis/ANALISIS_push.md`

## Objetivo

Que los avisos de la cuenta (pedidos, entregas, existencias) lleguen como notificación del
teléfono aunque la app esté cerrada.

## Cambios

- [ ] Infra: claves VAPID (`VAPID_PUBLICA`, `VAPID_PRIVADA`, `VAPID_ASUNTO`) en `.env`,
  `.env.example` y la credencial de Jenkins. Sin claves, push queda apagado y nada falla.
- [ ] Back: módulo `push/` con `SuscripcionPush`, `GET /api/push/clave`,
  `POST` y `DELETE /api/push/suscripcion`, y envío después del commit de cada `AvisoCorreo`.
  Las suscripciones que el servicio push da por vencidas (404 o 410) se borran.
- [ ] Front: service worker con `push`, `notificationclick` y `pushsubscriptionchange`.
- [ ] Front: interruptor "Avisos en este teléfono" en Cuenta. En iPhone sin instalar, la guía
  de instalación.
- [ ] Pruebas: guardar, mover de cuenta y borrar suscripciones.

## Pruebas

- `./mvnw verify`, `npm run lint` y `npm run build`.
- En el teléfono: activar avisos, cerrar la app y recibir el aviso de un pedido.
