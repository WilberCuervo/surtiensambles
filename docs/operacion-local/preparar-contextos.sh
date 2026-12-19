#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
build="$root/.local-backup/operacion-local-build"
# Renovar los archivos de contexto conocidos sin copiar .env, .secrets ni node_modules.
mkdir -p "$build/ms-auth/target" "$build/ms-gateway/target" "$build/angular"
cp "$root/ms-auth/Dockerfile" "$build/ms-auth/Dockerfile"
cp "$root/ms-auth/target/ms-auth-0.0.1-SNAPSHOT.jar" "$build/ms-auth/target/"
cp "$root/ms-gateway-em/Dockerfile" "$build/ms-gateway/Dockerfile"
cp "$root/ms-gateway-em/target/ms-gateway-0.0.1-SNAPSHOT.jar" "$build/ms-gateway/target/"
for component in ms-auth ms-gateway; do
  printf '**\n!Dockerfile\n!target/\n!target/*.jar\n' > "$build/$component/.dockerignore"
done
# Extraer solo los archivos versionados requeridos del frontend para evitar secretos locales.
git -C "$root" archive HEAD front-embargos/Dockerfile front-embargos/nginx.conf \
  front-embargos/package.json front-embargos/package-lock.json front-embargos/angular.json \
  front-embargos/tsconfig.json front-embargos/tsconfig.app.json front-embargos/src front-embargos/public \
  | tar -x --strip-components=1 -C "$build/angular"
printf '**\n!Dockerfile\n!nginx.conf\n!package.json\n!package-lock.json\n!angular.json\n!tsconfig.json\n!tsconfig.app.json\n!src/\n!src/**\n!public/\n!public/**\n' > "$build/angular/.dockerignore"
echo 'Contextos de imagen disponibles en .local-backup/operacion-local-build.'
