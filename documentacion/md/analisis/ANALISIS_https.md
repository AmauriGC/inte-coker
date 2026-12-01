# ANÁLISIS · dominio y HTTPS en EC2

- Estado: Resuelto el 01/12/2026 con la opción A (anotado el 20/11/2026)
- Relacionado: `FASE_24_https_ec2.md`, `FASE_23_despliegue_ec2.md`, `ANALISIS_push.md`, `infra/GUIA_DOCKER_JENKINS.md`

## Por qué hace falta

| # | Severidad | Qué pasa sin HTTPS |
|---|---|---|
| 1 | Alta | El navegador no registra el service worker fuera de `localhost`: no hay instalación, caché sin conexión ni Outbox |
| 2 | Alta | GPS (`navigator.geolocation`) y cámara (`getUserMedia`) están bloqueados en `http://<ip>` |
| 3 | Media | AR (WebXR, Scene Viewer) y Web Push también lo piden |

En `http://<ip-elastica>` la app abre y funciona en línea, pero como página web normal.

## Opciones

| Opción | Cómo | Nota |
|---|---|---|
| A. DuckDNS (gratis) | Subdominio `<nombre>.duckdns.org` apuntando a la IP elástica; certificado de Let's Encrypt con certbot en el host | Recomendada si no hay dominio propio |
| B. Dominio propio | Registro A al IP elástico; mismo certbot | Si el profesor o la escuela dan uno |
| C. Sin dominio | Solo `http`; la PWA y los sensores se prueban con un túnel (Tailscale Funnel, ngrok) o en `localhost` | Sirve para la demostración, no para producción |

## Propuesta (opciones A o B), sin agregar un cuarto contenedor

1. IP elástica en la instancia y registro DNS apuntando a ella.
2. En el security group: 80 y 443 abiertos (80 lo usa Let's Encrypt para validar).
3. En el host: `sudo certbot certonly --standalone -d <dominio>` con el front apagado (o
   `--webroot` con la carpeta del front) y renovación automática del timer de certbot.
4. En `docker-compose.yml`, servicio `front`: publicar `443:443` y montar
   `/etc/letsencrypt` de solo lectura.
5. En `front/nginx/default.conf.template`: `server` en 443 con `ssl_certificate` y
   `ssl_certificate_key`, y el de 80 solo redirige a `https://`.
6. `PUBLIC_URL=https://<dominio>` en la credencial `gc-env` de Jenkins.

## Resolución (01/12/2026)

Se eligió la opción A con `gc-conford.duckdns.org`, pero con un cambio respecto a la
propuesta: el certificado no se monta en el front. Como la instancia se comparte con otros
proyectos, se usó el esquema de la práctica de clase: un nginx de proxy y un certbot en su
propio compose (`~/environment`), que reciben 80 y 443 y reenvían a cada proyecto. El compose
de GC-Confort no cambió. Detalle y pruebas en `md/hechos/FASE_24_https_ec2.md`.

| # | Estado |
|---|---|
| 1 | Resuelto: el service worker se registra por HTTPS |
| 2 | Resuelto: la cámara y el GPS quedan permitidos en `https://gc-conford.duckdns.org` |
| 3 | Desbloqueado: falta probar el AR (HU-I04) y hacer Web Push (HU-C12, `ANALISIS_push.md`) |
