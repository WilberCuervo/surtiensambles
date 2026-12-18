$script:MsAuthBaseUrl = if ($env:MSAUTH_BASE_URL) { $env:MSAUTH_BASE_URL } else { 'http://localhost:8081' }

function Invoke-MsAuthLabRequest {
    param(
        [Parameter(Mandatory=$true)][string]$Method,
        [Parameter(Mandatory=$true)][string]$Path,
        [string]$JsonBody,
        [string]$Token
    )
    $curlArgs = @('--silent', '--show-error', '--include', '--request', $Method,
        '--header', 'Accept: application/json')
    if ($JsonBody) {
        $curlArgs += @('--header', 'Content-Type: application/json', '--data-raw', $JsonBody)
    }
    if ($Token) { $curlArgs += @('--header', "Authorization: Bearer $Token") }
    $curlArgs += "$script:MsAuthBaseUrl$Path"
    & curl.exe @curlArgs
}

function Register-LabUser {
    if (-not $env:MSAUTH_TEST_USERNAME -or -not $env:MSAUTH_TEST_EMAIL -or -not $env:MSAUTH_TEST_PASSWORD) {
        throw 'Set MSAUTH_TEST_USERNAME, MSAUTH_TEST_EMAIL and MSAUTH_TEST_PASSWORD for a disposable local identity.'
    }
    $body = @{ username=$env:MSAUTH_TEST_USERNAME; email=$env:MSAUTH_TEST_EMAIL; password=$env:MSAUTH_TEST_PASSWORD } | ConvertTo-Json -Compress
    Invoke-MsAuthLabRequest -Method POST -Path '/api/auth/register' -JsonBody $body
}

function Login-LabUser {
    if (-not $env:MSAUTH_TEST_USERNAME -or -not $env:MSAUTH_TEST_PASSWORD) { throw 'Set the local test username and password.' }
    $body = @{ username=$env:MSAUTH_TEST_USERNAME; password=$env:MSAUTH_TEST_PASSWORD } | ConvertTo-Json -Compress
    Invoke-MsAuthLabRequest -Method POST -Path '/api/auth/login' -JsonBody $body
}

function Get-LabProfile {
    if (-not $env:MSAUTH_ACCESS_TOKEN) { throw 'Set MSAUTH_ACCESS_TOKEN from a local login response; do not save it in this file.' }
    Invoke-MsAuthLabRequest -Method GET -Path '/api/auth/profile' -Token $env:MSAUTH_ACCESS_TOKEN
}

function Refresh-LabSession {
    if (-not $env:MSAUTH_REFRESH_TOKEN) { throw 'Set MSAUTH_REFRESH_TOKEN from a local login response.' }
    $body = @{ refreshToken=$env:MSAUTH_REFRESH_TOKEN } | ConvertTo-Json -Compress
    Invoke-MsAuthLabRequest -Method POST -Path '/api/auth/refresh' -JsonBody $body
}

function Get-LabRoles {
    if (-not $env:MSAUTH_ACCESS_TOKEN) { throw 'Set MSAUTH_ACCESS_TOKEN.' }
    Invoke-MsAuthLabRequest -Method GET -Path '/api/roles' -Token $env:MSAUTH_ACCESS_TOKEN
}

function Get-LabHealth {
    if (-not $env:MSAUTH_ACCESS_TOKEN) { throw 'Actuator is protected by SecurityConfig; set a valid local MSAUTH_ACCESS_TOKEN.' }
    Invoke-MsAuthLabRequest -Method GET -Path '/actuator/health' -Token $env:MSAUTH_ACCESS_TOKEN
}

function Request-LabRecovery {
    if (-not $env:MSAUTH_TEST_EMAIL) { throw 'Set MSAUTH_TEST_EMAIL.' }
    $body = @{ email=$env:MSAUTH_TEST_EMAIL } | ConvertTo-Json -Compress
    Invoke-MsAuthLabRequest -Method POST -Path '/api/auth/password/recovery' -JsonBody $body
}
