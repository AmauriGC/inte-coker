# FASE 30 · MySQL compartido en la instancia Apps

- Maestro: MAESTRO_proyecto.md
- Estado: En progreso
- Fecha: 07/12/2026
- Traza: rúbrica de despliegue, cláusula 4 ("un único puerto 3306 para MySQL")

## Objetivo

La instancia Apps va a tener 3 proyectos (front React y back Spring Boot) con ambientes de test y
prod. Con un MySQL por ambiente no alcanza la RAM (unos 4.5 GB contra 3.8 GB de la instancia) y
la rúbrica pide un solo 3306. Se deja un solo contenedor MySQL con una base por proyecto y
ambiente, y un usuario por proyecto que solo ve sus bases.

## Diseño

```
red db:  mysql-compartido (3306)  <──  gc-prod-back, gc-test-back, <otros>-back
red proxy: nginx  ──>  <proyecto>-<ambiente>-front  ──(red del proyecto)──>  su back
```

| Pieza | Dónde | Qué hace |
|---|---|---|
| `mysql-compartido` | `~/environment` (copia en `infra/proxy/docker-compose.yml`) | MySQL 8.4, buffer pool de 256M, publica el 3306, volumen `mysql-datos` |
| Red `db` | Docker, externa | Solo el MySQL y los backs. Los fronts no entran |
| `.env` de `~/environment` | Solo en la instancia (permisos 600) | `MYSQL_ROOT_PASSWORD` y una `BD_USUARIO_<PROYECTO>` por proyecto |
| `infra/proxy/mysql/01-usuarios.sh` | Montado en `docker-entrypoint-initdb.d` | Crea el usuario `<proyecto>` con `GRANT ALL` solo en `` `<proyecto>\_%` ``. Se puede volver a correr |
| `MYSQL_ROOT_HOST=localhost` | Compose del MySQL | root solo entra desde dentro del contenedor |

Cada back crea su base al arrancar (`createDatabaseIfNotExist=true`): `gc_prod` y `gc_test`.

## Cambios

- [x] `infra/proxy/docker-compose.yml`: servicio `mysql` (`mysql-compartido`) en la red `db`.
- [x] `infra/proxy/mysql/01-usuarios.sh` y `infra/proxy/.env.example`.
- [x] `docker-compose.yml`: `DB_USERNAME` sale del `.env` (en local sigue siendo `root`).
- [x] `docker-compose.proxy.yml` (solo EC2): el MySQL del proyecto no se levanta (`profiles`),
  el back no espera por él (`depends_on: !reset {}`), entra a la red `db` y usa
  `DB_HOST=mysql-compartido`.
- [x] `.env.example`: valores de EC2 para la base.
- [x] Instancia: red `db`, `.env` con contraseñas aleatorias y `mysql-compartido` arriba.
- [x] Datos copiados con `mysqldump`: `catalogo_muebles` de `gc-test` a `gc_test` y de `gc-prod`
  a `gc_prod` (21 tablas, mismas filas).
- [ ] Credenciales `gc-env-test` y `gc-env-prod` de Jenkins: `DB_NAME=gc_<ambiente>`,
  `DB_USERNAME=gc` y `DB_PASSWORD` igual a `BD_USUARIO_GC`.
- [ ] Desplegar test y luego prod; apagar `gc-test-mysql-1` y `gc-prod-mysql-1`.
- [ ] Security group: regla del 3306.

## Pruebas

- `mysql-compartido` healthy, unos 210 MB de RAM.
- El usuario `gc`, desde la red `db`: crea y borra `gc_prueba`; `CREATE DATABASE otro_proyecto`
  responde `Access denied`; `show databases` solo muestra las suyas.
- root desde otro contenedor: `Access denied` (solo entra por `localhost`).
- Conteo de filas por tabla igual entre origen y destino en test y prod.

## Sumar un proyecto

1. En `~/environment/.env`: `BD_USUARIO_<PROYECTO>=<contraseña>` (`openssl rand -hex 24`).
2. `docker compose up -d mysql` (recrea el contenedor con la variable; los datos se quedan).
3. `docker exec mysql-compartido /docker-entrypoint-initdb.d/01-usuarios.sh`.
4. En el `.env` del proyecto: `DB_HOST=mysql-compartido`, `DB_NAME=<proyecto>_<ambiente>`,
   `DB_USERNAME=<proyecto>`, la contraseña, y `createDatabaseIfNotExist=true` en la URL.
5. Su back entra a la red externa `db`; su compose de EC2 no levanta MySQL propio.
6. Limitar la JVM del back (`-Xmx256m`) para que quepan los 6 backs.

## Deshacer

Las credenciales tienen respaldo `.bak-2026-12-07` en la laptop, y los MySQL viejos y sus
volúmenes (`gc-prod_datos`, `gc-test_datos`) siguen intactos hasta cerrar la fase. Para regresar:
credencial anterior en Jenkins y desplegar un commit sin este cambio.
