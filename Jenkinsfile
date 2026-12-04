// Pipeline de GC-Confort. Sirve igual en el Jenkins de EC2 (instalado con apt) y en el
// Jenkins local en contenedor (jenkins/). El agente solo necesita Docker con el plugin
// compose: las pruebas corren dentro de contenedores y el código entra con docker cp
// (no con montajes, que fallan cuando Jenkins vive en otro contenedor).
//
// develop: pruebas del back con un MySQL desechable + lint y build del front (sin desplegar).
// test:    lo mismo y despliegue con las etapas de la práctica gcca-pmng:
//          parar servicios, eliminar imágenes, construir sin caché, levantar y prueba de humo.
// prod:    solo despliegue: es el mismo código que ya pasó las pruebas en test, y así la
//          instancia no carga con otro MySQL, Maven y Node en producción.
// main solo guarda la subida inicial y ya no se despliega. Cualquier otra rama, o una rama
// que no se pueda saber, hace fallar el build.
//
// En EC2 existe la red Docker "proxy" del nginx de ~/environment: ahí el despliegue suma
// docker-compose.proxy.yml, que quita los puertos del host y deja el front en esa red con el
// alias gc-<rama>-front. Sin esa red (Jenkins local) los puertos se publican como siempre.
//
// La rama sale de BRANCH_NAME (job multibranch, como el Jenkins local) o de GIT_BRANCH
// (job de Pipeline "from SCM", como en EC2: llega como "origin/test").
//
// Credenciales requeridas (Secret file), una por ambiente: "gc-env-test" y "gc-env-prod".

pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '10'))
        timeout(time: 60, unit: 'MINUTES')
    }

    stages {
        stage('Preparar') {
            steps {
                script {
                    def rama = (env.BRANCH_NAME ?: env.GIT_BRANCH ?: '').replaceFirst('^origin/', '')
                    if (!(rama in ['develop', 'test', 'prod'])) {
                        error("Rama no soportada: '${rama}'. El pipeline solo corre en develop, test y prod.")
                    }
                    env.RAMA = rama
                    env.CORRER_PRUEBAS = rama == 'prod' ? 'false' : 'true'
                    // Nombre de la red y los contenedores de pruebas de este build.
                    env.CI_ID = "gc-ci-${rama}-${env.BUILD_NUMBER}"
                    echo "Rama ${env.RAMA}; pruebas: ${env.CORRER_PRUEBAS}"
                }
            }
        }

        stage('Back: pruebas') {
            when {
                expression { env.CORRER_PRUEBAS == 'true' }
            }
            steps {
                sh '''
                    docker network create "$CI_ID"
                    docker run -d --name "$CI_ID-mysql" --network "$CI_ID" --network-alias mysql \
                        -e MYSQL_ROOT_PASSWORD=ci mysql:8.4
                    # Contenedor con el JDK; el repositorio de Maven queda en un volumen entre builds.
                    docker run -d --name "$CI_ID-back" --network "$CI_ID" -w /app \
                        -e DB_HOST=mysql -e DB_PORT=3306 -e DB_USERNAME=root -e DB_PASSWORD=ci \
                        -e DB_NAME_TEST=catalogo_muebles_test \
                        -v gc-ci-maven:/root/.m2 \
                        eclipse-temurin:21-jdk-jammy tail -f /dev/null
                    tar -C back --exclude=./target --exclude=./uploads -cf - . | docker cp - "$CI_ID-back:/app"

                    # Por TCP: el servidor temporal del primer arranque de MySQL no escucha en red.
                    for i in $(seq 1 60); do
                        docker exec "$CI_ID-mysql" mysqladmin ping -h 127.0.0.1 -uroot -pci --silent && break
                        sleep 2
                    done

                    docker exec "$CI_ID-back" sh -c 'chmod +x mvnw && ./mvnw -B -ntp verify'
                '''
            }
            post {
                always {
                    sh '''
                        rm -rf back/target/surefire-reports && mkdir -p back/target
                        docker cp "$CI_ID-back:/app/target/surefire-reports" back/target/ || true
                    '''
                    junit allowEmptyResults: true, testResults: 'back/target/surefire-reports/*.xml'
                }
            }
        }

        stage('Front: lint y build') {
            when {
                expression { env.CORRER_PRUEBAS == 'true' }
            }
            steps {
                sh '''
                    docker run -d --name "$CI_ID-front" -w /app -v gc-ci-npm:/root/.npm \
                        node:24-alpine tail -f /dev/null
                    tar -C front --exclude=./node_modules --exclude=./dist -cf - . | docker cp - "$CI_ID-front:/app"
                    docker exec "$CI_ID-front" sh -c 'npm ci --no-audit --no-fund && npm run lint && npm run build'
                '''
            }
        }

        stage('Desplegar') {
            when {
                expression { env.RAMA == 'test' || env.RAMA == 'prod' }
            }
            environment {
                // El .env del ambiente (Secret file). Las variables de abajo le ganan al archivo.
                ENV_FILE = credentials("gc-env-${env.RAMA}")
                PROYECTO = "gc-${env.RAMA}"
                TAG = "${env.RAMA}"
                // Puertos del host solo para el Jenkins local (prod 8081/8082, test 8180/8181; el
                // back siempre en 127.0.0.1). En EC2 no se publican: entra el nginx por la red proxy.
                FRONT_PORT = "${env.RAMA == 'prod' ? '8081' : '8180'}"
                BACK_PORT = "${env.RAMA == 'prod' ? '8082' : '8181'}"
            }
            stages {
                stage('Elegir red') {
                    steps {
                        script {
                            // docker compose lee COMPOSE_FILE en todas las etapas que siguen.
                            def hayProxy = sh(script: 'docker network inspect proxy > /dev/null 2>&1', returnStatus: true) == 0
                            env.COMPOSE_FILE = hayProxy ? 'docker-compose.yml:docker-compose.proxy.yml' : 'docker-compose.yml'
                            echo hayProxy ? "Red proxy: sin puertos en el host, alias ${env.PROYECTO}-front" : 'Sin red proxy: se publican los puertos'
                        }
                    }
                }

                stage('Parar servicios') {
                    steps {
                        echo 'Deteniendo contenedores (los volúmenes de base y archivos se quedan)'
                        sh 'docker compose -p "$PROYECTO" --env-file "$ENV_FILE" down || true'
                    }
                }

                stage('Eliminar imágenes') {
                    steps {
                        echo 'Eliminando imágenes anteriores del proyecto (mysql no se toca)'
                        sh '''
                            IMAGENES=$(docker compose -p "$PROYECTO" --env-file "$ENV_FILE" config --images | grep '^gc-confort/' | sort -u)
                            for IMAGEN in $IMAGENES; do
                                echo "Eliminando imagen $IMAGEN"
                                docker rmi "$IMAGEN" || true
                            done
                            # En EC2 el disco es chico: fuera capas sueltas y caché de construcción.
                            docker image prune -f
                            docker builder prune -f
                        '''
                    }
                }

                stage('Construir imágenes') {
                    steps {
                        echo 'Construyendo imágenes nuevas'
                        sh 'docker compose -p "$PROYECTO" --env-file "$ENV_FILE" build --no-cache'
                    }
                }

                stage('Levantar servicios') {
                    steps {
                        echo 'Levantando contenedores y esperando a que estén sanos'
                        sh 'docker compose -p "$PROYECTO" --env-file "$ENV_FILE" up -d --force-recreate --wait --wait-timeout 300'
                    }
                }

                stage('Prueba de humo') {
                    steps {
                        // Desde dentro del front: el catálogo responde a través de nginx y el back.
                        sh 'docker compose -p "$PROYECTO" --env-file "$ENV_FILE" exec -T front wget -qO- "http://127.0.0.1/api/muebles?size=1" > /dev/null'
                        echo "Desplegado ${env.RAMA} (${env.COMPOSE_FILE})"
                    }
                }
            }
        }
    }

    post {
        always {
            sh '''
                if [ -n "$CI_ID" ]; then
                    docker rm -f "$CI_ID-mysql" "$CI_ID-back" "$CI_ID-front" > /dev/null 2>&1 || true
                    docker network rm "$CI_ID" > /dev/null 2>&1 || true
                fi
            '''
        }
        success { echo "Pipeline en verde (${env.RAMA} #${env.BUILD_NUMBER})" }
        failure { echo "Pipeline en rojo: revisa la etapa marcada (${env.RAMA} #${env.BUILD_NUMBER})" }
    }
}
