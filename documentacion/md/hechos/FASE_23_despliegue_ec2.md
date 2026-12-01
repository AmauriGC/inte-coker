# FASE 23 · Despliegue en EC2 con Jenkins

- Maestro: MAESTRO_proyecto.md
- Estado: Hecho
- Fecha: 20/11/2026 (cierre: 01/12/2026)
- Traza: HU-S14 (#256), HU-S09 (#104), HU-S10 (#105)

## Objetivo

Desplegar GC-Confort en una instancia EC2 con tres contenedores (mysql, back y front) y un
Jenkins instalado directo en la instancia (apt), con el mismo esquema de la práctica de
clase `gcca-pmng`: el `.env` como credencial de archivo y las etapas parar, eliminar
imágenes, construir y levantar.

Decisiones tomadas con el usuario (20/11/2026):

- Jenkins en EC2 instalado con apt (no en contenedor), con Docker y el plugin compose.
- Las pruebas del back y el lint/build del front se conservan, pero corren dentro de
  contenedores: el agente solo necesita Docker (sirve igual para el Jenkins local).
- El dominio y HTTPS se configuran después con el profesor: quedan anotados en
  `md/analisis/ANALISIS_https.md`.

Ajustes acordados (30/11/2026):

- Instancia nueva (no la de otro proyecto), compartida con otros dos proyectos: en EC2 solo
  se despliega `main` (producción). Front en el 8081 y back en el 8082 (solo `127.0.0.1`);
  los otros proyectos usan del 8083 al 8086.
- Las pruebas corren en `develop` y `test`; `main` solo despliega.
- Correo real con Gmail (`MAIL_ENABLED=true`) y contraseña nueva para el vendedor de ejemplo.

## Cambios

- [x] Jenkinsfile
  - Pruebas del back en un contenedor JDK y un MySQL desechable, en una red propia del
    build (ya no depende de la red `gc-ci` ni de Java instalado en el agente).
  - Lint y build del front en un contenedor Node.
  - El código entra a los contenedores con `docker cp` (no con montajes): funciona igual
    con Jenkins instalado en el host y con Jenkins en un contenedor.
  - Despliegue con las cuatro etapas de la práctica: parar servicios, eliminar imágenes,
    construir sin caché y levantar; al final una prueba de humo dentro del front.
  - Funciona como multibranch (`BRANCH_NAME`) y como pipeline simple (`GIT_BRANCH` sin
    `origin/`); si la rama no es `develop`, `test` o `main`, el build falla.
  - Una credencial por ambiente: `gc-env-test` y `gc-env-main`.
  - `main` no corre pruebas y publica en 8081 (front) y 8082 (back).
- [x] Memoria: `JAVA_OPTS` con heap fijo (`-Xmx384m`) y MySQL con buffer pool de 128M y
  `performance_schema` apagado, ajustables desde el `.env`. Medido en local: back ~385 MB,
  mysql ~265 MB, front ~25 MB.
- [x] `VENDEDOR_DEMO_EMAIL` y `VENDEDOR_DEMO_PASSWORD` llegan al back desde el compose.
- [x] `jenkins/jenkins.yaml` (local) con las dos credenciales.
- [x] docker-compose.yml
  - El puerto del back solo escucha en `127.0.0.1` (Swagger desde la propia máquina); desde
    fuera todo entra por nginx.
  - `PUBLIC_URL` para los enlaces de los correos en EC2.
- [x] `.env.example` con `PUBLIC_URL`.
- [x] Guía de EC2 en `infra/GUIA_DOCKER_JENKINS.md`.

## Pruebas

- `docker compose config` con un `.env` de ejemplo.
- `docker compose up --wait` en local: los tres contenedores sanos y `/api/muebles` responde por nginx.
- `./mvnw verify` (38 pruebas, 0 fallos) y `npm run lint` + `npm run build` antes del PR #253.
- Primer despliegue en la EC2 (build 2 del job `GC`, 01/12/2026): la etapa Preparar tomó
  `main` de `GIT_BRANCH`, saltó las pruebas, construyó y levantó los tres servicios sanos y
  la prueba de humo quedó en verde en ~1.5 minutos. El build 1 falló a propósito porque aún
  no existía la credencial `gc-env-main`.
- Desde fuera: `http://34.202.187.146:8081` responde (PWA y `/api/muebles`); el 8082 no
  responde (solo `127.0.0.1`). Memoria en la instancia: back ~349 MB, mysql ~266 MB,
  front ~5 MB.
- Webhook de GitHub hacia `http://34.202.187.146:8080/github-webhook/`: ping con 200 y el
  merge a `main` de este cierre disparó el job sin intervención.

## Instancia

| Punto | Valor |
|---|---|
| Nombre | `Apps` (`i-0a25c6cf3577c26d3`), compartida con otros dos proyectos |
| Tipo | `c7i-flex.large` (2 vCPU, 4 GB), Ubuntu 26.04 LTS, 30 GB gp3 |
| IP elástica | `34.202.187.146` |
| Security group | `apps-escuela-sg`: 22, 8080 (Jenkins y webhook) y 8081 (front) |
| Software | Swap de 2 GB, Docker 29 con compose, OpenJDK 21, Jenkins 2.580 (`-Xmx768m`) |
| Jenkins | Job `GC` (Pipeline from SCM, `*/main`, GitHub hook trigger) y credencial `gc-env-main` |

La cuenta es de AWS Academy (Learner Lab): la instancia se apaga al terminar la sesión del
laboratorio. Docker y Jenkins arrancan solos y los contenedores tienen
`restart: unless-stopped`; la IP elástica conserva la dirección.

## Pendientes al cerrar

- Dominio y HTTPS (`md/analisis/ANALISIS_https.md`): sin HTTPS no se registra el service
  worker ni funcionan la cámara y el GPS fuera de `localhost`. Dominio elegido:
  `gc-conford.duckdns.org` (apunta a `34.202.187.146`). Hecho en la fase 24
  (`FASE_24_https_ec2.md`).
