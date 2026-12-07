#!/bin/sh
# Crea un usuario de MySQL por proyecto con permiso solo sobre sus bases.
# Lee del .env de ~/environment las variables BD_USUARIO_<PROYECTO>=<contraseña>:
#   BD_USUARIO_GC=...  ->  usuario "gc" con todos los permisos en gc_prod, gc_test (gc_*)
# MySQL lo corre solo en el primer arranque (volumen vacío). Para sumar un proyecto después:
#   1. Agregar BD_USUARIO_<PROYECTO> al .env.
#   2. docker compose up -d mysql   (recrea el contenedor con la variable nueva; los datos se quedan)
#   3. docker exec mysql-compartido /docker-entrypoint-initdb.d/01-usuarios.sh
# Se puede correr las veces que sea: no duplica usuarios y actualiza la contraseña.
set -eu

export MYSQL_PWD="$MYSQL_ROOT_PASSWORD"

env | grep '^BD_USUARIO_' | while IFS='=' read -r variable clave; do
    usuario=$(echo "${variable#BD_USUARIO_}" | tr 'A-Z' 'a-z')
    mysql -uroot <<SQL
CREATE USER IF NOT EXISTS '${usuario}'@'%' IDENTIFIED BY '${clave}';
ALTER USER '${usuario}'@'%' IDENTIFIED BY '${clave}';
GRANT ALL PRIVILEGES ON \`${usuario}\\_%\`.* TO '${usuario}'@'%';
SQL
    echo "Usuario ${usuario}: acceso solo a las bases ${usuario}_*"
done
