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

## Cambios

- [ ] Jenkinsfile
  - Pruebas del back en un contenedor JDK y un MySQL desechable, en una red propia del
    build (ya no depende de la red `gc-ci` ni de Java instalado en el agente).
  - Lint y build del front en un contenedor Node.
  - El código entra a los contenedores con `docker cp` (no con montajes): funciona igual
    con Jenkins instalado en el host y con Jenkins en un contenedor.
  - Despliegue con las cuatro etapas de la práctica: parar servicios, eliminar imágenes,
    construir sin caché y levantar; al final una prueba de humo dentro del front.
  - Funciona como multibranch (develop, test, main) y como pipeline simple (sin rama:
    se trata como `main`).
- [ ] docker-compose.yml
  - El puerto del back solo escucha en `127.0.0.1` (Swagger desde la propia máquina); desde
    fuera todo entra por nginx.
  - `PUBLIC_URL` para los enlaces de los correos en EC2.
- [ ] `.env.example` con `PUBLIC_URL`.
- [ ] Guía de EC2 en `infra/GUIA_DOCKER_JENKINS.md`.

## Pruebas

- `docker compose config` con un `.env` de ejemplo.
- Primer despliegue en la EC2 con el job de Jenkins y la prueba de humo en verde.

## Pendientes al cerrar

- Dominio y HTTPS (`md/analisis/ANALISIS_https.md`): sin HTTPS no se registra el service
  worker ni funcionan la cámara y el GPS fuera de `localhost`.
