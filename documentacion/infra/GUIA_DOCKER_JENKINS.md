# Guía de Docker, docker-compose y Jenkins

> Apuntes para explicar y demostrar la infraestructura de GC-Confort (por ejemplo, ante
> el profesor) y para hacer cambios puntuales sin romper nada. El detalle de cómo se
> construyó está en `md/hechos/FASE_08_docker.md` y `md/hechos/FASE_09_jenkins.md`.

## 1. La idea en una frase

Docker empaqueta cada parte (MySQL, back, front) en un contenedor; docker-compose las
levanta juntas con un comando; Jenkins vigila GitHub y, cuando algo llega a `test` o
`main`, prueba el proyecto y lo vuelve a levantar solo.

```
GitHub (develop / test / main)
   │  Jenkins revisa cada 2 minutos
   ▼
Jenkins (contenedor local o apt en EC2)
   │  pruebas back (JDK + MySQL desechable, en contenedores) ──► lint + build front (contenedor Node)
   │                                            (si la rama es test o main)
   ▼
parar ──► eliminar imágenes ──► construir sin caché ──► levantar ──► prueba de humo
   │
   ├─ mysql  (volumen datos)
   ├─ back   (Spring Boot, volumen archivos)
   └─ front  (nginx: sirve la PWA y reenvía /api y /uploads al back)
```

## 2. Archivos y para qué sirve cada uno

| Archivo | Qué es | Puntos para explicar |
|---|---|---|
| `back/Dockerfile` | Imagen del back | Multietapa: etapa 1 compila con el JDK, etapa 2 corre con el JRE (imagen más chica). El `pom.xml` se copia antes que el código para cachear dependencias. Usuario sin privilegios. `HEALTHCHECK` a `/actuator/health/readiness` |
| `front/Dockerfile` | Imagen del front | Multietapa: Node compila (`npm ci`, `npm run build`), nginx sirve el `dist`. `VITE_API_URL=/api` (relativa) |
| `front/nginx/default.conf.template` | Configuración de nginx | Respaldo SPA a `index.html`; `/api` y `/uploads` van al back; `sw.js` sin caché; `/assets` con caché de un año |
| `back/.dockerignore`, `front/.dockerignore` | Lo que no entra a la imagen | `target`, `node_modules`, `dist`, `.env` |
| `docker-compose.yml` | Los tres servicios juntos | `depends_on` con `condition: service_healthy`; volúmenes con nombre; variables del `.env` |
| `jenkins/Dockerfile` | Imagen de Jenkins | Jenkins LTS + Node + cliente de Docker + plugins |
| `jenkins/plugins.txt` | Plugins | JCasC, Job DSL, Pipeline, Git, credenciales, JUnit |
| `jenkins/jenkins.yaml` | Configuración como código (JCasC) | Usuario admin, credenciales `gc-env-test` y `gc-env-main` (las dos con el `.env` de la raíz) y el job multibranch |
| `jenkins/docker-compose.yml` | Levanta Jenkins local | Monta el socket de Docker y el `.env` |
| `Jenkinsfile` | El pipeline | Pruebas back y lint/build front en contenedores (el agente solo necesita Docker); despliegue con las etapas de la práctica `gcca-pmng`: parar, eliminar imágenes, construir sin caché, levantar y prueba de humo |

## 3. Comandos de Docker y compose

Todos desde la raíz del repositorio y con Docker Desktop encendido.

| Para | Comando |
|---|---|
| Levantar todo (y reconstruir si cambió el código) | `docker compose up -d --build` |
| Ver estado y salud | `docker compose ps` |
| Ver logs en vivo de un servicio | `docker compose logs -f back` |
| Reconstruir solo un servicio | `docker compose up -d --build front` |
| Reiniciar un servicio | `docker compose restart back` |
| Entrar a un contenedor | `docker compose exec back sh` |
| Abrir MySQL de Docker | `docker compose exec mysql mysql -uroot -p` (pide `DB_PASSWORD`) |
| Apagar (los datos se quedan) | `docker compose down` |
| Apagar y borrar base y archivos | `docker compose down -v` |
| Ver la configuración final con variables | `docker compose config` |
| Ver imágenes y su tamaño | `docker images gc-confort/*` |
| Ver volúmenes | `docker volume ls` |
| Uso de CPU y memoria | `docker stats` |

Direcciones: front `http://localhost:8088`, back `http://localhost:8089/swagger-ui.html`,
health `http://localhost:8089/actuator/health`. El puerto del back solo escucha en `127.0.0.1`:
desde otra máquina (o desde fuera de la EC2) todo entra por el front.

## 4. Comandos de Jenkins

| Para | Comando o lugar |
|---|---|
| Levantar Jenkins | `docker compose -f jenkins/docker-compose.yml --env-file .env up -d --build` |
| Apagar Jenkins (el historial se queda) | `docker compose -f jenkins/docker-compose.yml --env-file .env down` |
| Logs de Jenkins | `docker logs -f gc-jenkins-jenkins-1` |
| Entrar | `http://localhost:8090`, usuario y contraseña `JENKINS_ADMIN_*` del `.env` |
| Lanzar un build sin esperar | En el job `GC-Confort`: "Scan Multibranch Pipeline Now", o en la rama: "Build Now" |
| Ver pruebas | En el build: "Test Result" (reportes JUnit del back) |
| Ver etapas | Vista "Stage View" del job de la rama |

## 5. Flujo de despliegue (cuándo se levanta solo)

| Llega un cambio a | Jenkins hace | Resultado |
|---|---|---|
| `develop` (PR fusionado) | Pruebas del back y lint/build del front | Solo verifica; no despliega |
| `test` (PR `develop → test`) | Lo mismo y despliega `gc-test` | `http://localhost:8180` |
| `main` (PR `test → main`) | Solo despliega `gc-main` (las pruebas ya pasaron en `test`) | `http://localhost:8081` (en EC2, `http://<ip-elastica>:8081`) |

Condiciones: Jenkins tiene que estar encendido. Si estaba apagado, al encenderlo escanea,
ve los commits nuevos y construye. Si una etapa falla, no se despliega nada y el ambiente
anterior sigue arriba.

Cada ambiente es un proyecto de compose distinto (`-p gc-test`, `-p gc-main`): tiene su
propia base y sus propios archivos, y no choca con el compose local (8088).

## 6. Preguntas probables y respuesta corta

| Pregunta | Respuesta |
|---|---|
| ¿Por qué multietapa? | La imagen final solo lleva lo necesario para correr (JRE o nginx), no el JDK, Maven ni Node: es más chica y más segura |
| ¿Por qué se copia el `pom.xml` primero? | Docker cachea por capa; si solo cambia el código, no vuelve a bajar dependencias |
| ¿Cómo se comunican los contenedores? | Por la red que crea compose; cada servicio se llama por su nombre (`mysql`, `back`) |
| ¿Dónde quedan los datos? | En volúmenes con nombre (`datos`, `archivos`); sobreviven a `down`, se borran con `down -v` |
| ¿Cómo sabe compose que el back está listo? | `healthcheck` en cada servicio y `depends_on: condition: service_healthy` |
| ¿Dónde están los secretos? | En el `.env` (no se sube). compose lo lee para las variables; Jenkins lo guarda como credencial de archivo |
| ¿Por qué nginx reenvía `/api`? | Página y API quedan en el mismo origen: sin CORS y funciona desde cualquier IP |
| ¿Por qué las pruebas no corren en el `docker build`? | Necesitan MySQL real; corren en Jenkins, en un contenedor JDK con un MySQL desechable en una red propia del build |
| ¿Por qué `docker cp` y no un volumen con el código? | Si Jenkins corre en un contenedor, la ruta del workspace no existe en el host y el montaje sale vacío; `docker cp` funciona en los dos casos |
| ¿Qué es JCasC? | Configuration as Code: Jenkins se configura desde `jenkins.yaml`, sin clics; se puede borrar y recrear igual |
| ¿Qué es multibranch? | Un job que encuentra las ramas con `Jenkinsfile` y crea un pipeline por rama |
| ¿Por qué no webhook? | Jenkins está en la laptop y GitHub no puede llamarlo; el escaneo cada 2 minutos hace el mismo trabajo. Con un túnel público se puede agregar |
| ¿Cómo despliega Jenkins si está en un contenedor? | Usa el Docker de la laptop por el socket montado (`/var/run/docker.sock`); los ambientes son contenedores hermanos |

## 7. Cambios que pueden pedir y cómo hacerlos

| Petición | Qué tocar |
|---|---|
| Cambiar el puerto del front o del back | `FRONT_PORT` / `BACK_PORT` en el `.env` y `docker compose up -d` |
| Cambiar los puertos de test o main | `Jenkinsfile`, etapa "Desplegar", bloque `environment` |
| Publicar el puerto de MySQL de Docker | En `docker-compose.yml`, servicio `mysql`: `ports: ["3307:3306"]` (3307 para no chocar con el MySQL local) |
| Agregar una variable al back | `.env` y `.env.example`, `application.properties` con `${VAR:default}` y `docker-compose.yml` en `back.environment` |
| Limitar memoria o CPU | En el servicio de compose: `deploy: resources: limits: { memory: 512M, cpus: "1.0" }` |
| Agregar un servicio (por ejemplo phpMyAdmin o Adminer) | Nuevo servicio en `docker-compose.yml` con `image: adminer`, `ports: ["8087:8080"]` y `depends_on: [mysql]` |
| Subir las imágenes a Docker Hub | `docker login`, `docker tag gc-confort/back:local <usuario>/gc-back:1.0`, `docker push <usuario>/gc-back:1.0` |
| Agregar una etapa al pipeline | Nuevo `stage('Nombre') { steps { sh '...' } }` en el `Jenkinsfile`; se sube por PR y Jenkins la toma solo |
| Correr etapas en paralelo | Envolver las dos etapas en `stage('Verificar') { parallel { stage('Back') {...} stage('Front') {...} } }` |
| Pedir aprobación antes de main | En "Desplegar": `input message: '¿Desplegar a producción?'` cuando `env.RAMA == 'main'` |
| Construir también las ramas `feat/*` | `jenkins/jenkins.yaml`: `includes('develop test main feat/*')` y reiniciar Jenkins |
| Cambiar la frecuencia de revisión | `jenkins/jenkins.yaml`: `periodicFolderTrigger { interval('5m') }` |
| Webhook en vez de escaneo | Exponer Jenkins con un túnel (Tailscale Funnel, ngrok), webhook en GitHub a `<url>/github-webhook/` y plugin `github` |
| Etiquetar la versión al liberar | Después del PR a `main`: `git tag v0.1.0` y `git push origin v0.1.0` |

## 8. Guion corto para una demostración

1. Mostrar `docker-compose.yml` y los dos `Dockerfile` (multietapa).
2. `docker compose up -d --build` y `docker compose ps` hasta ver los tres `healthy`.
3. Abrir `http://localhost:8088`: catálogo, un mueble en 3D. Abrir Swagger en 8089.
4. `docker compose logs back` para mostrar el arranque y la semilla.
5. Levantar Jenkins y entrar a `http://localhost:8090`; mostrar el job `GC-Confort`, el
   `Jenkinsfile` y el `jenkins.yaml` (configuración como código).
6. Hacer un cambio pequeño (por ejemplo un texto), PR a `develop` y luego `develop → test`.
7. Esperar el escaneo (o "Scan Multibranch Pipeline Now"): ver las etapas en verde, las
   pruebas en "Test Result" y el despliegue en `http://localhost:8180`.

## 9. Problemas conocidos y su arreglo

| Síntoma | Causa | Arreglo |
|---|---|---|
| `failed to connect to the docker API` | Docker Desktop apagado | Abrir Docker Desktop y esperar a que diga "running" |
| Front `unhealthy` con `Connection refused` | `localhost` en Alpine es IPv6 y nginx escucha IPv4 | Ya resuelto: el healthcheck usa `127.0.0.1` |
| Jenkins: `GnuTLS recv error (-110)` al bajar de GitHub | git con HTTP/2 y red inestable | Ya resuelto: la imagen usa `http.version HTTP/1.1` |
| Maven: `Connection refused` a Maven Central | Red inestable | Volver a lanzar el build; lo ya bajado queda en caché |
| Puerto ocupado al levantar | Otro programa usa 8088, 8089 u 8090 | Cambiar el puerto en el `.env` o cerrar el otro programa (`netstat -ano | findstr :8088`) |
| El back no ve los modelos en Docker | Los archivos viven en el volumen `archivos`, no en `back/uploads` | Es lo esperado; la semilla los vuelve a cargar en una base nueva |
| `HEAD` a un `.glb` da 401 | El back solo permite `GET` en `/uploads` | Es lo esperado; el navegador usa `GET` |

## 10. Despliegue en EC2

Mismo esquema que la práctica `gcca-pmng`: Jenkins instalado con apt en la instancia, el
`.env` como credencial de archivo y el `Jenkinsfile` del repositorio. Quedan tres
contenedores: `mysql`, `back` y `front`. El estado está en `md/hechos/FASE_23_despliegue_ec2.md`.

Despliegue actual: instancia `Apps` (`c7i-flex.large`), IP elástica `34.202.187.146`, job `GC`
y front en `https://gc-conford.duckdns.org` (también `http://34.202.187.146:8081`).

### Instancia

| Punto | Valor | Por qué |
|---|---|---|
| Tipo | 4 GB o más (8 GB si se comparte con otros proyectos), más 2 GB de swap | Jenkins (~600 MB), la construcción de imágenes y cada proyecto desplegado (~670 MB GC-Confort) no caben en 1 GB |
| Disco | 25 GB o más | Imágenes de JDK, Node, MySQL y nginx, más volúmenes; 8 GB se llena |
| IP | Elástica | Para que no cambie al reiniciar y para el dominio de después |
| Security group | 22, 8080 (Jenkins y webhook de GitHub), 8081 (front de GC-Confort), 80 y 443 (proxy HTTPS) | El back (8082) y MySQL (3306) no se abren: el back solo escucha en `127.0.0.1` y MySQL no se publica |

### Preparar la instancia (Ubuntu)

```bash
# Docker y el plugin compose (repositorio oficial de Docker)
sudo apt update && sudo apt install -y ca-certificates curl
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" | sudo tee /etc/apt/sources.list.d/docker.list
sudo apt update && sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin

# Jenkins (repositorio oficial) con Java 21
sudo apt install -y fontconfig openjdk-21-jre
sudo wget -O /etc/apt/keyrings/jenkins-keyring.asc https://pkg.jenkins.io/debian-stable/jenkins.io-2023.key
echo "deb [signed-by=/etc/apt/keyrings/jenkins-keyring.asc] https://pkg.jenkins.io/debian-stable binary/" | sudo tee /etc/apt/sources.list.d/jenkins.list
sudo apt update && sudo apt install -y jenkins

# Jenkins usa Docker sin sudo
sudo usermod -aG docker jenkins && sudo systemctl restart jenkins
```

Si la clave de Jenkins cambia, tomar la vigente de `https://pkg.jenkins.io/debian-stable/`.

### Configurar Jenkins

1. Entrar a `http://<ip-elastica>:8080` (contraseña inicial en
   `/var/lib/jenkins/secrets/initialAdminPassword`) e instalar los plugins sugeridos
   (traen Pipeline, Git, Credentials Binding, JUnit y Timestamper, que usa el pipeline).
2. Credencial: Manage Jenkins → Credentials → Global → Add → **Secret file**, ID `gc-env-main`,
   con el `.env` de producción. Solo necesita `DB_PASSWORD`, `DB_NAME`, `JWT_SECRET`,
   `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `VENDEDOR_DEMO_EMAIL`, `VENDEDOR_DEMO_PASSWORD`, las
   `MAIL_*`, `SEMILLA_CATALOGO` y `PUBLIC_URL=http://<ip-elastica>:8081`. Los secretos son
   nuevos, no los de la laptop, y sin `$` (compose lo interpreta). `FRONT_PORT`, `BACK_PORT`
   y `TAG` los pone el pipeline. Opcionales: `JAVA_OPTS`, `MYSQL_BUFFER_POOL`.
3. Job: New Item → **Pipeline** (en la instancia se llama `GC`) → "Pipeline script from SCM" → Git
   `https://github.com/AmauriGC/inte-coker.git`, rama `*/main`, Script Path `Jenkinsfile`.
   El pipeline saca la rama de `GIT_BRANCH` (`origin/main`); si no es `develop`, `test` o
   `main`, falla. En "Build Triggers" marcar "GitHub hook trigger for GITScm polling".
4. Webhook en GitHub: Settings → Webhooks → Add → `http://<ip-elastica>:8080/github-webhook/`
   (la `/` final es obligatoria), `application/json`, solo el evento push. Va directo a la
   EC2, sin túnel: el 8080 está abierto en el security group. Con `gh`:
   `gh api repos/AmauriGC/inte-coker/hooks -X POST -f name=web -f 'events[]=push' -f config[url]=http://<ip-elastica>:8080/github-webhook/ -f config[content_type]=json`.
   En Recent Deliveries el ping debe responder 200.
5. "Build Now" una vez a mano (antes de eso el webhook no dispara el job). Etapas
   esperadas: preparar, parar servicios, eliminar imágenes, construir imágenes, levantar
   servicios y prueba de humo. Las pruebas del back y el front se saltan en `main`.

En EC2 solo se despliega `main`: la instancia se comparte con otros proyectos (puertos 8083
a 8086). El ambiente `test` queda para el Jenkins local; si algún día se agrega en EC2, es
otro job con `*/test` y la credencial `gc-env-test` (puertos 8180 y 8181).

### Memoria

| Contenedor | Uso medido | Ajuste |
|---|---|---|
| back | ~385 MB | `JAVA_OPTS` (por defecto `-Xms128m -Xmx384m -XX:+UseSerialGC`) |
| mysql | ~265 MB | `MYSQL_BUFFER_POOL` (128M) y `MYSQL_PERFORMANCE_SCHEMA` (OFF) |
| front | ~25 MB | — |

Con varios proyectos en la instancia conviene un swap de 2 GB (`/swapfile` en `/etc/fstab`)
y desplegar de uno en uno: la construcción de imágenes (Maven y Node) sube el consumo.

### Comandos en la instancia

| Para | Comando |
|---|---|
| Ver los tres contenedores y su salud | `docker compose -p gc-main ps` |
| Puertos ocupados | `sudo ss -tlnp` |
| Logs del back | `docker compose -p gc-main logs -f back` |
| Memoria y CPU | `docker stats` y `free -h` |
| Espacio en disco | `df -h` y `docker system df` |
| Liberar espacio | `docker system prune -f` (no borra volúmenes) |

### HTTPS (fase 24)

Dominio `gc-conford.duckdns.org` (DuckDNS → IP elástica) con certificado de Let's Encrypt. Un
nginx de proxy y un certbot viven en `~/environment` de la instancia, fuera de este
repositorio, porque sirven a todos los proyectos de la instancia:

```
Internet :443 ──> nginx (~/environment) ──> host.docker.internal:8081 ──> front de GC-Confort
Internet :80  ──> nginx: reto de Let's Encrypt; lo demás redirige a https://
```

| Para | Comando (en `~/environment`) |
|---|---|
| Ver proxy y certbot | `docker compose ps` |
| Probar la configuración | `docker compose exec nginx nginx -t` |
| Aplicar cambios de `default.conf` | `docker compose exec nginx nginx -s reload` |
| Simular la renovación | `docker compose run --rm --entrypoint certbot certbot renew --dry-run` |
| Certificado para otro subdominio | `docker compose run --rm --entrypoint certbot certbot certonly --webroot --webroot-path /var/www/certbot --email <correo> --agree-tos --no-eff-email -d <sub>.duckdns.org` |

El certificado se renueva solo (certbot cada 12 h) y nginx se recarga cada 12 h para tomarlo.
Si cambia el dominio, `PUBLIC_URL` en la credencial `gc-env-main` y un build. Detalle en
`md/hechos/FASE_24_https_ec2.md`.
