# FASE 23 · Despliegue en EC2 con Jenkins

- Maestro: MAESTRO_proyecto.md
- Estado: En progreso
- Fecha: 20/11/2026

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

- [ ] Jenkinsfile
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
- [ ] Memoria: `JAVA_OPTS` con heap fijo (`-Xmx384m`) y MySQL con buffer pool de 128M y
  `performance_schema` apagado, ajustables desde el `.env`. Medido en local: back ~385 MB,
  mysql ~265 MB, front ~25 MB.
- [ ] `VENDEDOR_DEMO_EMAIL` y `VENDEDOR_DEMO_PASSWORD` llegan al back desde el compose.
- [ ] `jenkins/jenkins.yaml` (local) con las dos credenciales.
- [ ] docker-compose.yml
  - El puerto del back solo escucha en `127.0.0.1` (Swagger desde la propia máquina); desde
    fuera todo entra por nginx.
  - `PUBLIC_URL` para los enlaces de los correos en EC2.
- [ ] `.env.example` con `PUBLIC_URL`.
- [ ] Guía de EC2 en `infra/GUIA_DOCKER_JENKINS.md`.

## Pruebas

- `docker compose config` con un `.env` de ejemplo.
- `docker compose up --wait` en local: los tres contenedores sanos y `/api/muebles` responde por nginx.
- Primer despliegue en la EC2 con el job de Jenkins y la prueba de humo en verde.

## Pendientes al cerrar

- Dominio y HTTPS (`md/analisis/ANALISIS_https.md`): sin HTTPS no se registra el service
  worker ni funcionan la cámara y el GPS fuera de `localhost`.
