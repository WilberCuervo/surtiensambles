# Referencia cURL equivalente a la colección local

Cada línea representa una solicitud de la colección. Ejecute **una sola línea** según el flujo de los manuales 02 y 03, después de preparar sus variables. Los ejemplos no ejecutan automáticamente reintentos ni reutilización. Las solicitudes sensibles piden confirmación explícita; las de sesión descartable requieren tokens de una cuenta sintética distinta de la principal. Revise el sujeto, ID y entorno antes de mutar. El código de estado se muestra por separado y el body queda en una variable de memoria. No imprima el body de login, MFA o refresh. Los scripts Postman capturan los campos automáticamente; con cURL use las instrucciones de captura.

## PowerShell (Windows)

En `docs/operacion-local` inicialice el diccionario con **el archivo de entorno vacío versionado**, no con una exportación privada. Para introducir un secreto local use `Read-Private`, evitando escribir literales en el historial.

```powershell
$OutputEncoding = [Text.UTF8Encoding]::new($false)
$v = @{}
(Get-Content postman/surtiensambles-local.postman_environment.json -Raw | ConvertFrom-Json).values | ForEach-Object { $v[$_.key] = [string]$_.value }
function Read-Private($prompt) {
    $secure = Read-Host $prompt -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}
$v.email = Read-Host 'Email de la cuenta local (Mailpit)'
$v.password = Read-Private 'Contraseña local'
# v.testPassword, v.newPassword, v.otpCode y demás secretos se introducen cuando proceda.
function Confirm-LabAction {
    return ((Read-Host 'Confirme cuenta/rol/sesión de prueba con AUTORIZO_LOCAL_DESCARTABLE') -eq 'AUTORIZO_LOCAL_DESCARTABLE')
}
function Invoke-LocalApi {
    param([string]$Method,[string]$Path,[string]$Token='', $Body=$null,[hashtable]$Headers=@{})
    if($v.gatewayBaseUrl -notmatch '^http://(localhost|127\.0\.0\.1):8080$'){ throw 'Destino externo no autorizado por este manual' }
    $curlArgs = @('--silent','--show-error','--max-time','20','--request',$Method,'--header','Accept: application/json','--write-out','\n%{http_code}')
    if($Token){ $curlArgs += @('--header',"Authorization: Bearer $Token") }
    foreach($h in $Headers.Keys){ $curlArgs += @('--header',"$($h): $($Headers[$h])") }
    $curlArgs += @($v.gatewayBaseUrl + $Path)
    if($null -ne $Body){
        $curlArgs += @('--header','Content-Type: application/json','--data-binary','@-')
        $lines = @($Body | ConvertTo-Json -Compress | & curl.exe @curlArgs)
    } else { $lines = @(& curl.exe @curlArgs) }
    if($LASTEXITCODE -ne 0){ throw 'Error de transporte; si fue refresh, descarte las credenciales y autentique de nuevo' }
    $content = if($lines.Count -gt 1){ $lines[0..($lines.Count-2)] -join "`n" } else { '' }
    [pscustomobject]@{Status=[int]$lines[-1]; Body=$content}
}
```


### 00 — Infraestructura

```powershell
# Health público Gateway — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/actuator/health"; $r.Status
# Preflight CORS Angular — HTTP 200
$r = Invoke-LocalApi -Method OPTIONS -Path "/api/users/me" -Headers @{'Origin'='http://localhost:4200';'Access-Control-Request-Method'='GET';'Access-Control-Request-Headers'='Authorization'}; $r.Status
# Routing autenticación (login vacío) — HTTP 400
$r = Invoke-LocalApi -Method POST -Path "/api/auth/login" -Body @{}; $r.Status
```

### 02 — Registro

```powershell
# Registrar usuario (guardar userId de objetivo) — HTTP 201
$r = Invoke-LocalApi -Method POST -Path "/api/auth/register" -Body @{username=$v.username;email=$v.email;password=$v.password}; $r.Status
if($r.Status -eq 201){$v.userId=($r.Body|ConvertFrom-Json).id}
# Solicitar verificación por Mailpit — HTTP 202
$r = Invoke-LocalApi -Method POST -Path "/api/auth/email/verification" -Body @{email=$v.email}; $r.Status
# Confirmar token de verificación — HTTP 200
$r = Invoke-LocalApi -Method POST -Path "/api/auth/email/verification/confirm" -Body @{token=$v.verificationToken}; $r.Status
```

### 03 — Login

```powershell
# Login principal — HTTP 200
$r = Invoke-LocalApi -Method POST -Path "/api/auth/login" -Body @{username=$v.username;password=$v.password}; $r.Status
if($r.Status -eq 200){$b=$r.Body|ConvertFrom-Json; if($b.mfaRequired){$v.challengeId=$b.challengeId;$v.accessToken='';$v.refreshToken='';$v.sessionId=''}else{$v.accessToken=$b.token;$v.refreshToken=$b.refreshToken;$v.sessionId=$b.sessionId}}
# Login descartable (cuenta diferente) — HTTP 200
$r = Invoke-LocalApi -Method POST -Path "/api/auth/login" -Body @{username=$v.testUsername;password=$v.testPassword}; $r.Status
if($r.Status -eq 200){$b=$r.Body|ConvertFrom-Json; if($b.mfaRequired){$v.testChallengeId=$b.challengeId;$v.testAccessToken='';$v.testRefreshToken='';$v.testSessionId=''}else{$v.testAccessToken=$b.token;$v.testRefreshToken=$b.refreshToken;$v.testSessionId=$b.sessionId}}
```

### 04 — Perfil

```powershell
# Perfil propio — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/users/me" -Token $v.accessToken; $r.Status
if($r.Status -eq 200){$v.profileUserId=($r.Body|ConvertFrom-Json).id}
# Perfil alias auth — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/auth/profile" -Token $v.accessToken; $r.Status
# Perfil de cuenta descartable — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/users/me" -Token $v.testAccessToken; $r.Status
if($r.Status -eq 200){$v.testUserId=($r.Body|ConvertFrom-Json).id}
# Actualizar perfil descartable — HTTP 200
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method PUT -Path "/api/users/me" -Token $v.testAccessToken -Body @{username=$v.updateUsername;email=$v.updateEmail}; $r.Status }
# Cambiar contraseña descartable — HTTP 204
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method POST -Path "/api/auth/password/change" -Token $v.testAccessToken -Body @{currentPassword=$v.testPassword;newPassword=$v.newPassword}; $r.Status }
# Eliminar identidad descartable (lógico) — HTTP 204
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method DELETE -Path "/api/users/me" -Token $v.testAccessToken; $r.Status }
```

### 05 — Roles

```powershell
# Crear rol de prueba — HTTP 201
$r = Invoke-LocalApi -Method POST -Path "/api/roles" -Token $v.accessToken -Body @{code=$v.roleCode;nombre=$v.roleName;descripcion=$v.roleDescription}; $r.Status
if($r.Status -in 200,201){$v.roleId=($r.Body|ConvertFrom-Json).id}
# Listar roles — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/roles" -Token $v.accessToken; $r.Status
# Consultar rol por ID — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/roles/$($v.roleId)" -Token $v.accessToken; $r.Status
if($r.Status -in 200,201){$v.roleId=($r.Body|ConvertFrom-Json).id}
# Consultar rol por código — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/roles/code/$($v.roleCode)" -Token $v.accessToken; $r.Status
if($r.Status -in 200,201){$v.roleId=($r.Body|ConvertFrom-Json).id}
# Actualizar rol de prueba — HTTP 200
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method PUT -Path "/api/roles/$($v.roleId)" -Token $v.accessToken -Body @{nombre=$v.roleName;descripcion=$v.roleDescription;activo=$true}; $r.Status }
# Desactivar rol de prueba — HTTP 200
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method DELETE -Path "/api/roles/$($v.roleId)" -Token $v.accessToken; $r.Status }
```

### 06 — Permisos

```powershell
# Crear permiso administrativo (si no existe) — HTTP 201/409
$r = Invoke-LocalApi -Method POST -Path "/api/permissions" -Token $v.accessToken -Body @{code=$v.permissionCode;nombre=$v.permissionName;descripcion=$v.permissionDescription}; $r.Status
if($r.Status -in 200,201){$v.permissionId=($r.Body|ConvertFrom-Json).id}
# Listar permisos — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/permissions" -Token $v.accessToken; $r.Status
# Consultar permiso por ID — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/permissions/$($v.permissionId)" -Token $v.accessToken; $r.Status
if($r.Status -in 200,201){$v.permissionId=($r.Body|ConvertFrom-Json).id}
# Consultar permiso por código — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/permissions/code/$($v.permissionCode)" -Token $v.accessToken; $r.Status
if($r.Status -in 200,201){$v.permissionId=($r.Body|ConvertFrom-Json).id}
# Actualizar permiso (solo base aislada) — HTTP 200
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method PUT -Path "/api/permissions/$($v.permissionId)" -Token $v.accessToken -Body @{nombre=$v.permissionName;descripcion=$v.permissionDescription;activo=$true}; $r.Status }
# Desactivar permiso (solo base aislada adicional) — HTTP 200
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method DELETE -Path "/api/permissions/$($v.permissionId)" -Token $v.accessToken; $r.Status }
```

### 07 — Asignaciones

```powershell
# Asociar permiso a rol — HTTP 204
$r = Invoke-LocalApi -Method PUT -Path "/api/roles/$($v.roleId)/permissions/$($v.permissionId)" -Token $v.accessToken; $r.Status
# Consultar permisos de rol — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/roles/$($v.roleId)/permissions" -Token $v.accessToken; $r.Status
# Asignar rol a usuario objetivo — HTTP 204
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method PUT -Path "/api/users/$($v.userId)/roles/$($v.roleId)" -Token $v.accessToken; $r.Status }
# Revocar rol a usuario objetivo — HTTP 204
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method DELETE -Path "/api/users/$($v.userId)/roles/$($v.roleId)" -Token $v.accessToken; $r.Status }
# Revocar permiso de rol — HTTP 204
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method DELETE -Path "/api/roles/$($v.roleId)/permissions/$($v.permissionId)" -Token $v.accessToken; $r.Status }
```

### 08 — Permisos efectivos

```powershell
# Consultar roles de usuario objetivo — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/users/$($v.userId)/roles" -Token $v.accessToken; $r.Status
# Consultar permisos efectivos de usuario objetivo — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/users/$($v.userId)/permissions" -Token $v.accessToken; $r.Status
# Cuenta sin permisos: roles denegados — HTTP 403
$r = Invoke-LocalApi -Method GET -Path "/api/roles" -Token $v.testAccessToken; $r.Status
```

### 09 — MFA

```powershell
# Verificar MFA principal — HTTP 200
$r = Invoke-LocalApi -Method POST -Path "/api/auth/mfa/verify" -Body @{challengeId=$v.challengeId;code=$v.otpCode}; $r.Status
if($r.Status -eq 200){$b=$r.Body|ConvertFrom-Json; if($b.mfaRequired){$v.challengeId=$b.challengeId;$v.accessToken='';$v.refreshToken='';$v.sessionId=''}else{$v.accessToken=$b.token;$v.refreshToken=$b.refreshToken;$v.sessionId=$b.sessionId}}
# Reenviar MFA principal — HTTP 202
$r = Invoke-LocalApi -Method POST -Path "/api/auth/mfa/resend" -Body @{challengeId=$v.challengeId}; $r.Status
# Verificar MFA descartable — HTTP 200
$r = Invoke-LocalApi -Method POST -Path "/api/auth/mfa/verify" -Body @{challengeId=$v.testChallengeId;code=$v.testOtpCode}; $r.Status
if($r.Status -eq 200){$b=$r.Body|ConvertFrom-Json; if($b.mfaRequired){$v.testChallengeId=$b.challengeId;$v.testAccessToken='';$v.testRefreshToken='';$v.testSessionId=''}else{$v.testAccessToken=$b.token;$v.testRefreshToken=$b.refreshToken;$v.testSessionId=$b.sessionId}}
# MFA incorrecto descartable — HTTP 401
$r = Invoke-LocalApi -Method POST -Path "/api/auth/mfa/verify" -Body @{challengeId=$v.testChallengeId;code=$v.invalidOtpCode}; $r.Status
# Reenviar MFA descartable — HTTP 202
$r = Invoke-LocalApi -Method POST -Path "/api/auth/mfa/resend" -Body @{challengeId=$v.testChallengeId}; $r.Status
```

### 10 — Refresh

```powershell
# Refresh principal (una vez) — HTTP 200
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method POST -Path "/api/auth/refresh" -Body @{refreshToken=$v.refreshToken}; $r.Status }
if($r.Status -eq 200){$b=$r.Body|ConvertFrom-Json; if($b.mfaRequired){$v.challengeId=$b.challengeId;$v.accessToken='';$v.refreshToken='';$v.sessionId=''}else{$v.accessToken=$b.token;$v.refreshToken=$b.refreshToken;$v.sessionId=$b.sessionId}}
# Antes de enviar, conserve el anterior exclusivamente para el negativo de reuse:
# Refresh descartable (guardar anterior para prueba aislada) — HTTP 200
$r=$null; if (Confirm-LabAction) { $v.previousTestRefreshToken=$v.testRefreshToken; $r = Invoke-LocalApi -Method POST -Path "/api/auth/refresh" -Body @{refreshToken=$v.testRefreshToken}; $r.Status }
if($r.Status -eq 200){$b=$r.Body|ConvertFrom-Json; if($b.mfaRequired){$v.testChallengeId=$b.challengeId;$v.testAccessToken='';$v.testRefreshToken='';$v.testSessionId=''}else{$v.testAccessToken=$b.token;$v.testRefreshToken=$b.refreshToken;$v.testSessionId=$b.sessionId}}
```

### 11 — Sesiones

```powershell
# Consultar sesiones propias — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/auth/sessions" -Token $v.accessToken; $r.Status
# Consultar sesiones descartables — HTTP 200
$r = Invoke-LocalApi -Method GET -Path "/api/auth/sessions" -Token $v.testAccessToken; $r.Status
# Revocar sólo sesión descartable — HTTP 204
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method DELETE -Path "/api/auth/sessions/$($v.testSessionId)" -Token $v.testAccessToken; $r.Status }
# Revocar todas las sesiones de cuenta descartable — HTTP 204
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method POST -Path "/api/auth/logout-all" -Token $v.testAccessToken; $r.Status }
```

### 12 — Logout

```powershell
# Logout principal manual — HTTP 204
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method POST -Path "/api/auth/logout" -Token $v.accessToken -Body @{refreshToken=$v.refreshToken}; $r.Status }
# Logout descartable — HTTP 204
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method POST -Path "/api/auth/logout" -Token $v.testAccessToken -Body @{refreshToken=$v.testRefreshToken}; $r.Status }
```

### 13 — Negativas

```powershell
# Perfil sin JWT — HTTP 401
$r = Invoke-LocalApi -Method GET -Path "/api/users/me"; $r.Status
# JWT inválido — HTTP 401
$r = Invoke-LocalApi -Method GET -Path "/api/users/me" -Token $v.invalidToken; $r.Status
# Login contraseña incorrecta (cuenta de prueba) — HTTP 401
$r = Invoke-LocalApi -Method POST -Path "/api/auth/login" -Body @{username=$v.testUsername;password=$v.wrongPassword}; $r.Status
# Refresh descartable ya revocado — HTTP 401
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method POST -Path "/api/auth/refresh" -Body @{refreshToken=$v.testRefreshToken}; $r.Status }
# Reutilizar refresh anterior DESCARTABLE — HTTP 401
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method POST -Path "/api/auth/refresh" -Body @{refreshToken=$v.previousTestRefreshToken}; $r.Status }
# Recuperación neutral (proveedor no operativo) — HTTP 200
$r = Invoke-LocalApi -Method POST -Path "/api/auth/password/recovery" -Body @{email=$v.email}; $r.Status
# Reset inválido (sin proveedor operativo) — HTTP 400
$r=$null; if (Confirm-LabAction) { $r = Invoke-LocalApi -Method POST -Path "/api/auth/password/reset" -Body @{token='invalid-reset-example';newPassword=$v.newPassword}; $r.Status }
```

Tras una operación rechazada o resultado de refresh incierto, vacíe el conjunto de variables de esa sesión y realice login nuevo. Al terminar, vacíe todas las variables sensibles o cierre la terminal.

## Bash WSL2

Instale `jq` en Ubuntu si no está disponible. Variables viven en la terminal actual. Inicialice:

```bash
gatewayBaseUrl=http://localhost:8080
username='wcuervo'
email=''
password=''
accessToken=''
refreshToken=''
sessionId=''
challengeId=''
otpCode=''
verificationToken=''
userId=''
profileUserId=''
roleId=''
roleCode='LOCAL_CONSULTA'
roleName='Consulta local'
roleDescription='Rol de pruebas de lectura'
permissionId=''
permissionCode='ROLE_READ'
permissionName='Lectura de roles'
permissionDescription='Permiso administrativo existente'
updateUsername=''
updateEmail=''
newPassword=''
resetToken=''
testUsername='demo.sinpermisos'
testPassword=''
testAccessToken=''
testRefreshToken=''
testSessionId=''
testChallengeId=''
testOtpCode=''
testUserId=''
previousTestRefreshToken=''
confirmAction=''
wrongPassword=''
invalidToken='invalid-example-token'
invalidOtpCode=''
probeSessionId=''
expectedRestrictedStatus='401'
read -r -p 'Email local: ' email
read -rs -p 'Contraseña local: ' password; printf '\n'
# read -rs -p 'Contraseña sintética: ' testPassword; printf '\n'
confirm_local() {
    local answer
    read -r -p 'Confirme cuenta/rol/sesión de prueba con AUTORIZO_LOCAL_DESCARTABLE: ' answer
    [[ "$answer" == AUTORIZO_LOCAL_DESCARTABLE ]]
}
local_request() {
    local method=$1 path=$2 token=$3 data=$4
    shift 4
    [[ "$gatewayBaseUrl" == http://localhost:8080 || "$gatewayBaseUrl" == http://127.0.0.1:8080 ]] || { echo 'Destino externo no autorizado' >&2; return 1; }
    local -a curl_args=(--silent --show-error --max-time 20 --request "$method" --header 'Accept: application/json' --write-out '\n%{http_code}')
    if [[ -n "$token" ]]; then curl_args+=(--header "Authorization: Bearer $token"); fi
    if [[ -n "$data" ]]; then
        printf '%s' "$data" | curl "${curl_args[@]}" "$@" --header 'Content-Type: application/json' --data-binary @- "$gatewayBaseUrl$path"
    else
        curl "${curl_args[@]}" "$@" "$gatewayBaseUrl$path"
    fi
}
show_status() { printf 'HTTP %s\n' "${1##*$'\n'}"; }
response_body() { printf '%s' "${1%$'\n'*}"; }
```

### 00 — Infraestructura

```bash
# Health público Gateway — HTTP 200
r=$(local_request GET "/actuator/health" '' '') && show_status "$r"
# Preflight CORS Angular — HTTP 200
r=$(local_request OPTIONS "/api/users/me" '' '' -H 'Origin: http://localhost:4200' -H 'Access-Control-Request-Method: GET' -H 'Access-Control-Request-Headers: Authorization') && show_status "$r"
# Routing autenticación (login vacío) — HTTP 400
r=$(local_request POST "/api/auth/login" '' "$(jq -n  '{}')") && show_status "$r"
```

### 02 — Registro

```bash
# Registrar usuario (guardar userId de objetivo) — HTTP 201
r=$(local_request POST "/api/auth/register" '' "$(jq -n --arg username "$username" --arg email "$email" --arg password "$password" '{username:$username,email:$email,password:$password}')") && show_status "$r"
[[ ${r##*$'\n'} == 201 ]] && userId=$(response_body "$r" | jq -r .id)
# Solicitar verificación por Mailpit — HTTP 202
r=$(local_request POST "/api/auth/email/verification" '' "$(jq -n --arg email "$email" '{email:$email}')") && show_status "$r"
# Confirmar token de verificación — HTTP 200
r=$(local_request POST "/api/auth/email/verification/confirm" '' "$(jq -n --arg token "$verificationToken" '{token:$token}')") && show_status "$r"
```

### 03 — Login

```bash
# Login principal — HTTP 200
r=$(local_request POST "/api/auth/login" '' "$(jq -n --arg username "$username" --arg password "$password" '{username:$username,password:$password}')") && show_status "$r"
if [[ ${r##*$'\n'} == 200 ]]; then b=$(response_body "$r"); if [[ $(jq -r .mfaRequired <<< "$b") == true ]]; then challengeId=$(jq -r .challengeId <<< "$b"); accessToken=; refreshToken=; sessionId=; else accessToken=$(jq -r .token <<< "$b"); refreshToken=$(jq -r .refreshToken <<< "$b"); sessionId=$(jq -r .sessionId <<< "$b"); fi; unset b; fi
# Login descartable (cuenta diferente) — HTTP 200
r=$(local_request POST "/api/auth/login" '' "$(jq -n --arg username "$testUsername" --arg password "$testPassword" '{username:$username,password:$password}')") && show_status "$r"
if [[ ${r##*$'\n'} == 200 ]]; then b=$(response_body "$r"); if [[ $(jq -r .mfaRequired <<< "$b") == true ]]; then testChallengeId=$(jq -r .challengeId <<< "$b"); testAccessToken=; testRefreshToken=; testSessionId=; else testAccessToken=$(jq -r .token <<< "$b"); testRefreshToken=$(jq -r .refreshToken <<< "$b"); testSessionId=$(jq -r .sessionId <<< "$b"); fi; unset b; fi
```

### 04 — Perfil

```bash
# Perfil propio — HTTP 200
r=$(local_request GET "/api/users/me" "$accessToken" '') && show_status "$r"
[[ ${r##*$'\n'} == 200 ]] && profileUserId=$(response_body "$r" | jq -r .id)
# Perfil alias auth — HTTP 200
r=$(local_request GET "/api/auth/profile" "$accessToken" '') && show_status "$r"
# Perfil de cuenta descartable — HTTP 200
r=$(local_request GET "/api/users/me" "$testAccessToken" '') && show_status "$r"
[[ ${r##*$'\n'} == 200 ]] && testUserId=$(response_body "$r" | jq -r .id)
# Actualizar perfil descartable — HTTP 200
r=; confirm_local && r=$(local_request PUT "/api/users/me" "$testAccessToken" "$(jq -n --arg username "$updateUsername" --arg email "$updateEmail" '{username:$username,email:$email}')") && show_status "$r"
# Cambiar contraseña descartable — HTTP 204
r=; confirm_local && r=$(local_request POST "/api/auth/password/change" "$testAccessToken" "$(jq -n --arg currentPassword "$testPassword" --arg newPassword "$newPassword" '{currentPassword:$currentPassword,newPassword:$newPassword}')") && show_status "$r"
# Eliminar identidad descartable (lógico) — HTTP 204
r=; confirm_local && r=$(local_request DELETE "/api/users/me" "$testAccessToken" '') && show_status "$r"
```

### 05 — Roles

```bash
# Crear rol de prueba — HTTP 201
r=$(local_request POST "/api/roles" "$accessToken" "$(jq -n --arg code "$roleCode" --arg nombre "$roleName" --arg descripcion "$roleDescription" '{code:$code,nombre:$nombre,descripcion:$descripcion}')") && show_status "$r"
[[ ${r##*$'\n'} == 200 || ${r##*$'\n'} == 201 ]] && roleId=$(response_body "$r" | jq -r .id)
# Listar roles — HTTP 200
r=$(local_request GET "/api/roles" "$accessToken" '') && show_status "$r"
# Consultar rol por ID — HTTP 200
r=$(local_request GET "/api/roles/${roleId}" "$accessToken" '') && show_status "$r"
[[ ${r##*$'\n'} == 200 || ${r##*$'\n'} == 201 ]] && roleId=$(response_body "$r" | jq -r .id)
# Consultar rol por código — HTTP 200
r=$(local_request GET "/api/roles/code/${roleCode}" "$accessToken" '') && show_status "$r"
[[ ${r##*$'\n'} == 200 || ${r##*$'\n'} == 201 ]] && roleId=$(response_body "$r" | jq -r .id)
# Actualizar rol de prueba — HTTP 200
r=; confirm_local && r=$(local_request PUT "/api/roles/${roleId}" "$accessToken" "$(jq -n --arg nombre "$roleName" --arg descripcion "$roleDescription" '{nombre:$nombre,descripcion:$descripcion,activo:true}')") && show_status "$r"
# Desactivar rol de prueba — HTTP 200
r=; confirm_local && r=$(local_request DELETE "/api/roles/${roleId}" "$accessToken" '') && show_status "$r"
```

### 06 — Permisos

```bash
# Crear permiso administrativo (si no existe) — HTTP 201/409
r=$(local_request POST "/api/permissions" "$accessToken" "$(jq -n --arg code "$permissionCode" --arg nombre "$permissionName" --arg descripcion "$permissionDescription" '{code:$code,nombre:$nombre,descripcion:$descripcion}')") && show_status "$r"
[[ ${r##*$'\n'} == 200 || ${r##*$'\n'} == 201 ]] && permissionId=$(response_body "$r" | jq -r .id)
# Listar permisos — HTTP 200
r=$(local_request GET "/api/permissions" "$accessToken" '') && show_status "$r"
# Consultar permiso por ID — HTTP 200
r=$(local_request GET "/api/permissions/${permissionId}" "$accessToken" '') && show_status "$r"
[[ ${r##*$'\n'} == 200 || ${r##*$'\n'} == 201 ]] && permissionId=$(response_body "$r" | jq -r .id)
# Consultar permiso por código — HTTP 200
r=$(local_request GET "/api/permissions/code/${permissionCode}" "$accessToken" '') && show_status "$r"
[[ ${r##*$'\n'} == 200 || ${r##*$'\n'} == 201 ]] && permissionId=$(response_body "$r" | jq -r .id)
# Actualizar permiso (solo base aislada) — HTTP 200
r=; confirm_local && r=$(local_request PUT "/api/permissions/${permissionId}" "$accessToken" "$(jq -n --arg nombre "$permissionName" --arg descripcion "$permissionDescription" '{nombre:$nombre,descripcion:$descripcion,activo:true}')") && show_status "$r"
# Desactivar permiso (solo base aislada adicional) — HTTP 200
r=; confirm_local && r=$(local_request DELETE "/api/permissions/${permissionId}" "$accessToken" '') && show_status "$r"
```

### 07 — Asignaciones

```bash
# Asociar permiso a rol — HTTP 204
r=$(local_request PUT "/api/roles/${roleId}/permissions/${permissionId}" "$accessToken" '') && show_status "$r"
# Consultar permisos de rol — HTTP 200
r=$(local_request GET "/api/roles/${roleId}/permissions" "$accessToken" '') && show_status "$r"
# Asignar rol a usuario objetivo — HTTP 204
r=; confirm_local && r=$(local_request PUT "/api/users/${userId}/roles/${roleId}" "$accessToken" '') && show_status "$r"
# Revocar rol a usuario objetivo — HTTP 204
r=; confirm_local && r=$(local_request DELETE "/api/users/${userId}/roles/${roleId}" "$accessToken" '') && show_status "$r"
# Revocar permiso de rol — HTTP 204
r=; confirm_local && r=$(local_request DELETE "/api/roles/${roleId}/permissions/${permissionId}" "$accessToken" '') && show_status "$r"
```

### 08 — Permisos efectivos

```bash
# Consultar roles de usuario objetivo — HTTP 200
r=$(local_request GET "/api/users/${userId}/roles" "$accessToken" '') && show_status "$r"
# Consultar permisos efectivos de usuario objetivo — HTTP 200
r=$(local_request GET "/api/users/${userId}/permissions" "$accessToken" '') && show_status "$r"
# Cuenta sin permisos: roles denegados — HTTP 403
r=$(local_request GET "/api/roles" "$testAccessToken" '') && show_status "$r"
```

### 09 — MFA

```bash
# Verificar MFA principal — HTTP 200
r=$(local_request POST "/api/auth/mfa/verify" '' "$(jq -n --arg challengeId "$challengeId" --arg code "$otpCode" '{challengeId:$challengeId,code:$code}')") && show_status "$r"
if [[ ${r##*$'\n'} == 200 ]]; then b=$(response_body "$r"); if [[ $(jq -r .mfaRequired <<< "$b") == true ]]; then challengeId=$(jq -r .challengeId <<< "$b"); accessToken=; refreshToken=; sessionId=; else accessToken=$(jq -r .token <<< "$b"); refreshToken=$(jq -r .refreshToken <<< "$b"); sessionId=$(jq -r .sessionId <<< "$b"); fi; unset b; fi
# Reenviar MFA principal — HTTP 202
r=$(local_request POST "/api/auth/mfa/resend" '' "$(jq -n --arg challengeId "$challengeId" '{challengeId:$challengeId}')") && show_status "$r"
# Verificar MFA descartable — HTTP 200
r=$(local_request POST "/api/auth/mfa/verify" '' "$(jq -n --arg challengeId "$testChallengeId" --arg code "$testOtpCode" '{challengeId:$challengeId,code:$code}')") && show_status "$r"
if [[ ${r##*$'\n'} == 200 ]]; then b=$(response_body "$r"); if [[ $(jq -r .mfaRequired <<< "$b") == true ]]; then testChallengeId=$(jq -r .challengeId <<< "$b"); testAccessToken=; testRefreshToken=; testSessionId=; else testAccessToken=$(jq -r .token <<< "$b"); testRefreshToken=$(jq -r .refreshToken <<< "$b"); testSessionId=$(jq -r .sessionId <<< "$b"); fi; unset b; fi
# MFA incorrecto descartable — HTTP 401
r=$(local_request POST "/api/auth/mfa/verify" '' "$(jq -n --arg challengeId "$testChallengeId" --arg code "$invalidOtpCode" '{challengeId:$challengeId,code:$code}')") && show_status "$r"
# Reenviar MFA descartable — HTTP 202
r=$(local_request POST "/api/auth/mfa/resend" '' "$(jq -n --arg challengeId "$testChallengeId" '{challengeId:$challengeId}')") && show_status "$r"
```

### 10 — Refresh

```bash
# Refresh principal (una vez) — HTTP 200
r=; confirm_local && r=$(local_request POST "/api/auth/refresh" '' "$(jq -n --arg refreshToken "$refreshToken" '{refreshToken:$refreshToken}')") && show_status "$r"
if [[ ${r##*$'\n'} == 200 ]]; then b=$(response_body "$r"); if [[ $(jq -r .mfaRequired <<< "$b") == true ]]; then challengeId=$(jq -r .challengeId <<< "$b"); accessToken=; refreshToken=; sessionId=; else accessToken=$(jq -r .token <<< "$b"); refreshToken=$(jq -r .refreshToken <<< "$b"); sessionId=$(jq -r .sessionId <<< "$b"); fi; unset b; fi
# Refresh descartable (guardar anterior para prueba aislada) — HTTP 200
r=; confirm_local && previousTestRefreshToken=$testRefreshToken && r=$(local_request POST "/api/auth/refresh" '' "$(jq -n --arg refreshToken "$testRefreshToken" '{refreshToken:$refreshToken}')") && show_status "$r"
if [[ ${r##*$'\n'} == 200 ]]; then b=$(response_body "$r"); if [[ $(jq -r .mfaRequired <<< "$b") == true ]]; then testChallengeId=$(jq -r .challengeId <<< "$b"); testAccessToken=; testRefreshToken=; testSessionId=; else testAccessToken=$(jq -r .token <<< "$b"); testRefreshToken=$(jq -r .refreshToken <<< "$b"); testSessionId=$(jq -r .sessionId <<< "$b"); fi; unset b; fi
```

### 11 — Sesiones

```bash
# Consultar sesiones propias — HTTP 200
r=$(local_request GET "/api/auth/sessions" "$accessToken" '') && show_status "$r"
# Consultar sesiones descartables — HTTP 200
r=$(local_request GET "/api/auth/sessions" "$testAccessToken" '') && show_status "$r"
# Revocar sólo sesión descartable — HTTP 204
r=; confirm_local && r=$(local_request DELETE "/api/auth/sessions/${testSessionId}" "$testAccessToken" '') && show_status "$r"
# Revocar todas las sesiones de cuenta descartable — HTTP 204
r=; confirm_local && r=$(local_request POST "/api/auth/logout-all" "$testAccessToken" '') && show_status "$r"
```

### 12 — Logout

```bash
# Logout principal manual — HTTP 204
r=; confirm_local && r=$(local_request POST "/api/auth/logout" "$accessToken" "$(jq -n --arg refreshToken "$refreshToken" '{refreshToken:$refreshToken}')") && show_status "$r"
# Logout descartable — HTTP 204
r=; confirm_local && r=$(local_request POST "/api/auth/logout" "$testAccessToken" "$(jq -n --arg refreshToken "$testRefreshToken" '{refreshToken:$refreshToken}')") && show_status "$r"
```

### 13 — Negativas

```bash
# Perfil sin JWT — HTTP 401
r=$(local_request GET "/api/users/me" '' '') && show_status "$r"
# JWT inválido — HTTP 401
r=$(local_request GET "/api/users/me" "$invalidToken" '') && show_status "$r"
# Login contraseña incorrecta (cuenta de prueba) — HTTP 401
r=$(local_request POST "/api/auth/login" '' "$(jq -n --arg username "$testUsername" --arg password "$wrongPassword" '{username:$username,password:$password}')") && show_status "$r"
# Refresh descartable ya revocado — HTTP 401
r=; confirm_local && r=$(local_request POST "/api/auth/refresh" '' "$(jq -n --arg refreshToken "$testRefreshToken" '{refreshToken:$refreshToken}')") && show_status "$r"
# Reutilizar refresh anterior DESCARTABLE — HTTP 401
r=; confirm_local && r=$(local_request POST "/api/auth/refresh" '' "$(jq -n --arg refreshToken "$previousTestRefreshToken" '{refreshToken:$refreshToken}')") && show_status "$r"
# Recuperación neutral (proveedor no operativo) — HTTP 200
r=$(local_request POST "/api/auth/password/recovery" '' "$(jq -n --arg email "$email" '{email:$email}')") && show_status "$r"
# Reset inválido (sin proveedor operativo) — HTTP 400
r=; confirm_local && r=$(local_request POST "/api/auth/password/reset" '' "$(jq -n --arg newPassword "$newPassword" '{token:"invalid-reset-example",newPassword:$newPassword}')") && show_status "$r"
```

Finalice limpiando la memoria de shell: `unset password testPassword newPassword accessToken refreshToken testAccessToken testRefreshToken previousTestRefreshToken verificationToken otpCode testOtpCode challengeId testChallengeId r b`. En PowerShell puede ejecutar `$v.Clear(); Remove-Variable r,b -ErrorAction SilentlyContinue` y cerrar la sesión. Si curl comunica timeout o error de transporte de refresh, deseche la sesión local y autentique de nuevo, sin reintentar el token anterior.
