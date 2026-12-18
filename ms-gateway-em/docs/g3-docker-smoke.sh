#!/usr/bin/env bash
# Execute from WSL after packaging ms-auth and ms-gateway. All test resources are disposable.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
test -f "$root/ms-auth/target/ms-auth-0.0.1-SNAPSHOT.jar"
test -f "$root/ms-gateway-em/target/ms-gateway-0.0.1-SNAPSHOT.jar"
project="gateway-g3-smoke-$$"
network="$project-net"
postgres="$project-postgres"
auth="$project-auth"
keys=$(mktemp -d)
export GATEWAY_AUTH_NETWORK="$network"
export GATEWAY_PORT=0
export MS_AUTH_BASE_URL=http://ms-auth:8081
export GATEWAY_ALLOWED_ORIGINS=http://localhost:4200
export GATEWAY_CONNECT_TIMEOUT_MS=2000 GATEWAY_RESPONSE_TIMEOUT=10s JAVA_OPTS=
compose=(docker compose --env-file /dev/null -p "$project" -f "$root/ms-gateway-em/compose.yaml")

cleanup() {
    "${compose[@]}" down >/dev/null 2>&1 || true
    docker rm -fv "$auth" "$postgres" >/dev/null 2>&1 || true
    docker network rm "$network" >/dev/null 2>&1 || true
    rm -f "$keys/key.pem"
    rmdir "$keys"
}
trap cleanup EXIT

openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$keys/key.pem" 2>/dev/null
export JWT_PRIVATE_KEY_BASE64=$(openssl pkcs8 -topk8 -nocrypt -in "$keys/key.pem" -outform DER | base64 -w0)
export JWT_PUBLIC_KEY_BASE64=$(openssl pkey -in "$keys/key.pem" -pubout -outform DER | base64 -w0)
export JWT_ISSUER=g3-smoke JWT_AUDIENCE=g3-smoke JWT_ALGORITHM=RS256 JWT_ACCESS_TTL_SECONDS=300
export DB_HOST=postgres DB_PORT=5432 DB_NAME=g3_smoke DB_USER=g3_smoke
export DB_PASSWORD=$(openssl rand -hex 24)
export POSTGRES_DB="$DB_NAME" POSTGRES_USER="$DB_USER" POSTGRES_PASSWORD="$DB_PASSWORD"
export SESSION_ABSOLUTE_TTL_DAYS=30 SESSION_REFRESH_TOKEN_TTL_DAYS=7

docker network create "$network" >/dev/null
docker run -d --name "$postgres" --network "$network" --network-alias postgres \
    -e POSTGRES_DB -e POSTGRES_USER -e POSTGRES_PASSWORD postgres:17 >/dev/null
for attempt in {1..30}; do
    if docker exec "$postgres" pg_isready -U "$DB_USER" -d "$DB_NAME" >/dev/null 2>&1; then break; fi
    sleep 2
done
docker exec "$postgres" pg_isready -U "$DB_USER" -d "$DB_NAME" >/dev/null

docker run -d --name "$auth" --network "$network" --network-alias ms-auth \
    -e SPRING_PROFILES_ACTIVE=docker -e DB_HOST -e DB_PORT -e DB_NAME -e DB_USER -e DB_PASSWORD \
    -e JWT_PRIVATE_KEY_BASE64 -e JWT_PUBLIC_KEY_BASE64 -e JWT_ISSUER -e JWT_AUDIENCE \
    -e JWT_ALGORITHM -e JWT_ACCESS_TTL_SECONDS -e SESSION_ABSOLUTE_TTL_DAYS -e SESSION_REFRESH_TOKEN_TTL_DAYS \
    -e MAIL_ENABLED=false -e MFA_ENABLED=false \
    -v "$root/ms-auth/target/ms-auth-0.0.1-SNAPSHOT.jar:/app.jar:ro" \
    eclipse-temurin:21-jre java -jar /app.jar >/dev/null
unset JWT_PRIVATE_KEY_BASE64 DB_PASSWORD POSTGRES_PASSWORD

"${compose[@]}" config --quiet
"${compose[@]}" up --build --wait --wait-timeout 90
port=$("${compose[@]}" port ms-gateway 8080 | head -n1 | awk -F: '{print $NF}')
base="http://127.0.0.1:$port"
for attempt in {1..30}; do
    status=$(curl -sS --max-time 12 -o /dev/null -w '%{http_code}' -H 'Content-Type: application/json' \
        -H 'Origin: http://localhost:4200' -d '{}' "$base/api/auth/login" || true)
    if [[ "$status" == 400 ]]; then break; fi
    sleep 2
done
[[ "$status" == 400 ]]
echo 'Gateway -> ms-auth login inválido: HTTP 400'
[[ $(curl -fsS "$base/actuator/health") == '{"status":"UP"}' ]]
echo 'Gateway Actuator: UP; healthcheck Docker: healthy'
[[ $(curl -sS -o /dev/null -w '%{http_code}' "$base/api/users/me") == 401 ]]
echo 'Perfil sin JWT: HTTP 401'
curl -fsS -D - -o /dev/null -X OPTIONS -H 'Origin: http://localhost:4200' \
    -H 'Access-Control-Request-Method: GET' -H 'Access-Control-Request-Headers: Authorization' \
    "$base/api/users/me" | grep -i '^Access-Control-Allow-Origin: http://localhost:4200'
echo 'G3 Docker smoke: OK'
