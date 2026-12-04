[CmdletBinding()]
param([switch]$BackendOnly)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
$qaPrivate = Join-Path $env:LOCALAPPDATA 'AndroidChatQA\runtime'
$port = [IO.File]::ReadAllText((Join-Path $qaPrivate 'postgres_port')).Trim()
if ($port -notin @('25484','55484')) { throw 'QA database port is not allowlisted.' }
$savedUrl = $env:QA_DB_URL
$savedPassword = $env:QA_DB_PASSWORD
try {
    $env:QA_DB_URL = "jdbc:postgresql://127.0.0.1:${port}/android_chat_qa"
    $env:QA_DB_PASSWORD = [IO.File]::ReadAllText((Join-Path $qaPrivate 'postgres_password')).Trim()
    Push-Location (Join-Path $repoRoot 'backend')
    try {
        & .\gradlew.bat test integrationTest installDist --no-daemon --no-configuration-cache
        if ($LASTEXITCODE -ne 0) { throw 'Backend verification failed.' }
    } finally { Pop-Location }
} finally {
    $env:QA_DB_URL = $savedUrl
    $env:QA_DB_PASSWORD = $savedPassword
}
if (-not $BackendOnly) {
    Push-Location (Join-Path $repoRoot 'android-app')
    try {
        & .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --no-daemon --no-configuration-cache '-PAUTH_API_BASE_URL=http://127.0.0.1:18080' '-Djava.net.preferIPv4Stack=true'
        if ($LASTEXITCODE -ne 0) { throw 'Android verification failed.' }
    } finally { Pop-Location }
}
