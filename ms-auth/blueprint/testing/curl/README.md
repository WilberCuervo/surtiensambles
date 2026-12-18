# Solicitudes cURL

`ms-auth-local.ps1` y `ms-auth-local.sh` preparan funciones para repetir las solicitudes básicas sin disparar una batería automáticamente. Cada función ejecuta una petición cuando la invocas. Establece variables localmente; los archivos no contienen claves ni passwords reales. Bash requiere `jq` para escapar correctamente JSON. Para el inventario completo usa la colección Postman.

El API exige configuración JWT y PostgreSQL local. El registro requiere email único. Las cuentas quedan `PENDING_VERIFICATION`, así que login requiere un canal de verificación funcional o la habilitación DBA limitada descrita en `../MANUAL_PRUEBAS_LOCALES.md` sobre DB descartable. No publiques la salida de login.

PowerShell:

```powershell
. .\ms-auth-local.ps1
$env:MSAUTH_TEST_USERNAME = 'lab-user-001'
$env:MSAUTH_TEST_EMAIL = 'lab-user-001@example.test'
$secure = Read-Host 'Password ficticio del laboratorio' -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try { $env:MSAUTH_TEST_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr); Remove-Variable secure }
Register-LabUser
Login-LabUser
Get-LabProfile
```

Bash:

```bash
source ./ms-auth-local.sh
export MSAUTH_TEST_USERNAME='lab-user-001'
export MSAUTH_TEST_EMAIL='lab-user-001@example.test'
read -rsp 'Password ficticio del laboratorio: ' MSAUTH_TEST_PASSWORD; export MSAUTH_TEST_PASSWORD; echo
register_lab_user
login_lab_user
get_lab_profile
```

Las funciones de login muestran el cuerpo HTTP que incluye tokens. Evita grabar la consola o compartir su salida. Captura solo status y campos no sensibles.
