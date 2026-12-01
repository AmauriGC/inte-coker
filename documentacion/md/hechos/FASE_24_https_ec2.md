# FASE 24 · HTTPS en EC2 con DuckDNS y Let's Encrypt

- Maestro: MAESTRO_proyecto.md
- Estado: Hecho
- Fecha: 01/12/2026
- Traza: HU-S08 (#103)

## Objetivo

Servir GC-Confort por HTTPS con un certificado válido. Sin HTTPS el navegador no registra el
service worker (no hay instalación ni caché sin conexión) y bloquea la cámara, el GPS, el AR
y Web Push fuera de `localhost` (`md/analisis/ANALISIS_https.md`).

Decisiones tomadas con el usuario (01/12/2026):

- Dominio gratuito de DuckDNS: `gc-conford.duckdns.org`, apuntando a la IP elástica
  `34.202.187.146` de la instancia `Apps`.
- Mismo esquema que la práctica de clase (`cocker https.yaml`): un nginx de proxy y un
  certbot en su propio compose (`~/environment` en la instancia), fuera del repositorio.
  La instancia se comparte con otros dos proyectos y ese proxy es la entrada de todos: cada
  proyecto agrega su subdominio y su par de bloques `server`.
- El compose de GC-Confort no cambia: el proxy reenvía a `host.docker.internal:8081`, el
  front de siempre.

## Cambios

- [x] DuckDNS: dominio `gc-conford.duckdns.org` con la IP elástica (al crearlo apuntaba a la
  IP de casa; se corrigió con "update ip").
- [x] Security group `apps-escuela-sg`: 80 (validación de Let's Encrypt y redirección) y 443.
- [x] `~/environment/docker-compose.yml` en la instancia:
  - `nginx:1.27-alpine` con 80 y 443, `extra_hosts: host.docker.internal:host-gateway` y una
    recarga cada 12 h (`nginx -s reload`) para tomar los certificados renovados.
  - `certbot/certbot` que corre `certbot renew --webroot` cada 12 h.
- [x] `~/environment/nginx/default.conf` en dos etapas:
  1. Solo HTTP con `/.well-known/acme-challenge/` para emitir el certificado
     (respaldo en `default.conf.etapa1`).
  2. Final: el 80 deja pasar el reto de Let's Encrypt y redirige lo demás a `https://`; el
     443 (`http2`, TLS 1.2 y 1.3) usa el certificado y reenvía a
     `http://host.docker.internal:8081` con `Host`, `X-Forwarded-For` y
     `X-Forwarded-Proto https`, y `client_max_body_size 60m` para los modelos 3D.
- [x] Certificado: `certbot certonly --webroot -d gc-conford.duckdns.org` (primero con
  `--dry-run`). Emisor Let's Encrypt, vence el 01/03/2027.
- [x] `PUBLIC_URL=https://gc-conford.duckdns.org` en la credencial `gc-env-main`: los
  enlaces de los correos apuntan al dominio. CORS no cambia porque página y API comparten
  origen.
- [x] Guía de Docker y Jenkins (sección 10) con el HTTPS.

## Pruebas

- `http://gc-conford.duckdns.org/muebles` responde 301 hacia `https://gc-conford.duckdns.org/muebles`.
- `https://gc-conford.duckdns.org` responde 200 por HTTP/2 con el certificado válido.
- Por HTTPS responden `/api/muebles`, `sw.js` y `manifest.webmanifest`: la PWA se puede
  instalar.
- `certbot renew --dry-run`: "all simulated renewals succeeded".
- Build de Jenkins tras actualizar la credencial: el back toma
  `FRONTEND_URL=https://gc-conford.duckdns.org`.

## Revisión de la instancia de Ergon (solo lectura)

Tiene el mismo compose de `~/environment` y el certificado de `crisgc.duckdns.org`, pero su
`default.conf` se quedó en la etapa 1 (sin bloque 443) y nginx no se recarga al renovar. En
GC-Confort se hizo completo; Ergon queda para corregirse aparte.

## Pendientes al cerrar

- Probar en Android e iPhone el AR (HU-I04) y, cuando se haga, Web Push (HU-C12): ya no los
  bloquea el HTTPS.
- Opcional: cerrar el 8081 en el security group, porque todo entra por el 443.
