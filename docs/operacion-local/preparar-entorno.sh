#!/usr/bin/env bash
set -euo pipefail
umask 077
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../.." && pwd)
cd "$here"
for path in .env.auth .env.gateway .env.postgres .secrets/private.pem .secrets/public.pem; do
  if [[ -e "$path" || -L "$path" ]]; then
    echo "Ya existe $path. Conserve las claves y la configuración; revise manualmente antes de continuar." >&2
    exit 1
  fi
done
mkdir -p .secrets
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out .secrets/private.pem 2>/dev/null
openssl pkey -in .secrets/private.pem -pubout -out .secrets/public.pem
export DB_PASSWORD=$(openssl rand -hex 24)
export OTP_PEPPER=$(openssl rand -hex 32)
export JWT_PRIVATE_KEY_BASE64=$(openssl pkcs8 -topk8 -nocrypt -in .secrets/private.pem -outform DER | base64 -w0)
export JWT_PUBLIC_KEY_BASE64=$(openssl pkey -in .secrets/private.pem -pubout -outform DER | base64 -w0)
python3 - "$root" <<'PY'
import os
import sys
from pathlib import Path

root = Path(sys.argv[1])
def template(path):
    return dict(line.split('=', 1) for line in path.read_text().splitlines()
                if line.strip() and not line.lstrip().startswith('#') and '=' in line)

def save(path, values):
    with Path(path).open('x', encoding='utf-8') as out:
        out.write(''.join(f'{k}={v}\n' for k, v in values.items()))

common = dict(JWT_ISSUER='surtiensambles-local', JWT_AUDIENCE='surtiensambles-erp-local',
              JWT_PUBLIC_KEY_BASE64=os.environ['JWT_PUBLIC_KEY_BASE64'])
auth = template(root / 'ms-auth/.env.example')
auth.update(common, DB_HOST='postgres', DB_PORT='5432', DB_NAME='surtiensambles_local',
            DB_USER='surti_local', DB_PASSWORD=os.environ['DB_PASSWORD'],
            JWT_ALGORITHM='RS256', JWT_ACCESS_TTL_SECONDS='300',
            JWT_PRIVATE_KEY_BASE64=os.environ['JWT_PRIVATE_KEY_BASE64'],
            SESSION_ABSOLUTE_TTL_DAYS='30', SESSION_REFRESH_TOKEN_TTL_DAYS='7',
            MAIL_ENABLED='true', MAIL_HOST='mailpit', MAIL_PORT='1025', MAIL_FROM='auth@example.test',
            MAIL_STARTTLS='false', MAIL_SMTP_AUTH='false', MFA_ENABLED='false',
            OTP_PEPPER=os.environ['OTP_PEPPER'], AUTH_MAX_FAILED_ATTEMPTS='5', AUTH_LOCK_DURATION_SECONDS='900')
gateway = template(root / 'ms-gateway-em/.env.example')
gateway.update(common, MS_AUTH_BASE_URL='http://ms-auth:8081', GATEWAY_AUTH_NETWORK='surti-local-net',
               GATEWAY_ALLOWED_ORIGINS='http://localhost:4200,http://127.0.0.1:4200')
save('.env.auth', auth)
save('.env.gateway', gateway)
save('.env.postgres', dict(POSTGRES_DB=auth['DB_NAME'], POSTGRES_USER=auth['DB_USER'],
                          POSTGRES_PASSWORD=auth['DB_PASSWORD']))
PY
unset DB_PASSWORD OTP_PEPPER JWT_PRIVATE_KEY_BASE64 JWT_PUBLIC_KEY_BASE64
echo 'Configuración local creada. Las credenciales no se muestran; conserve los archivos fuera de Git.'
