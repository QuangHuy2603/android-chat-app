[CmdletBinding()]
param([switch]$Initialize, [ValidateSet(25484,55484)][int]$DatabasePort = 25484)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
$qaName = 'android-chat-qa-postgres'
$qaVolume = 'android_chat_qa_pgdata'
$qaPrivate = Join-Path $env:LOCALAPPDATA 'AndroidChatQA\runtime'
$qaSecret = Join-Path $qaPrivate 'postgres_password'
$dockerExe = (Get-Command docker.exe -ErrorAction Stop).Source

function Invoke-QaSql([string]$Sql) {
    $result = $Sql | & $dockerExe --context desktop-linux exec -i $qaName psql -X -q -A -t -v ON_ERROR_STOP=1 -U postgres -d android_chat_qa
    if ($LASTEXITCODE -ne 0) { throw 'QA SQL failed. No subsequent migrations were applied.' }
    return $result
}

& $dockerExe --context desktop-linux version --format '{{.Server.Version}}' | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Docker Desktop is not ready.' }
$containerExists = @(& $dockerExe --context desktop-linux ps -a --filter "name=^/$qaName`$" --format '{{.Names}}') -contains $qaName
if (-not $containerExists) {
    if (-not $Initialize) { throw 'QA container is missing. Use -Initialize only to create the isolated local QA environment.' }
    $volumeExists = @(& $dockerExe --context desktop-linux volume ls --format '{{.Name}}') -contains $qaVolume
    if ($volumeExists -and -not (Test-Path -LiteralPath $qaSecret)) { throw 'Existing QA volume has no matching private configuration. Restore it before continuing.' }
    if (-not (Test-Path -LiteralPath $qaPrivate)) { $null = New-Item -ItemType Directory -Path $qaPrivate -Force }
    $sid = [Security.Principal.WindowsIdentity]::GetCurrent().User
    $null = & icacls.exe $qaPrivate /inheritance:r /grant:r ("*" + $sid.Value + ":(OI)(CI)F")
    if ($LASTEXITCODE -ne 0) { throw 'Could not restrict QA private-directory permissions.' }
    if (-not (Test-Path -LiteralPath $qaSecret)) {
        $randomBytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($randomBytes) } finally { $rng.Dispose() }
        [IO.File]::WriteAllText($qaSecret, [Convert]::ToBase64String($randomBytes), (New-Object Text.UTF8Encoding($false)))
        [Array]::Clear($randomBytes, 0, $randomBytes.Length)
    }
    $null = & $dockerExe --context desktop-linux run -d --name $qaName --label android-chat.qa=true `
        --publish "127.0.0.1:${DatabasePort}:5432" `
        --mount "type=volume,source=$qaVolume,target=/var/lib/postgresql/data" `
        --mount "type=bind,source=$qaSecret,target=/run/secrets/postgres_password,readonly" `
        --env POSTGRES_PASSWORD_FILE=/run/secrets/postgres_password --env POSTGRES_DB=android_chat_qa postgres:16-alpine
    if ($LASTEXITCODE -ne 0) { throw 'Could not create the isolated QA container.' }
}
$bindings = (& $dockerExe --context desktop-linux inspect $qaName --format '{{json .HostConfig.PortBindings}}' | ConvertFrom-Json).'5432/tcp'
if (@($bindings).Count -ne 1 -or $bindings[0].HostIp -ne '127.0.0.1' -or $bindings[0].HostPort -ne [string]$DatabasePort) { throw 'QA binding mismatch; no schema changes allowed.' }
$mounts = & $dockerExe --context desktop-linux inspect $qaName --format '{{json .Mounts}}' | ConvertFrom-Json
if (@($mounts | Where-Object { $_.Type -eq 'volume' -and $_.Name -eq $qaVolume -and $_.Destination -eq '/var/lib/postgresql/data' }).Count -ne 1) { throw 'QA volume mismatch; no schema changes allowed.' }
$null = & $dockerExe --context desktop-linux start $qaName
if ($LASTEXITCODE -ne 0) { throw 'Could not start QA container.' }
$deadline = (Get-Date).AddSeconds(45)
do {
    $null = & $dockerExe --context desktop-linux exec $qaName pg_isready -U postgres -d android_chat_qa 2>&1
    if ($LASTEXITCODE -eq 0) { break }
    if ((Get-Date) -gt $deadline) { throw 'QA PostgreSQL did not become ready.' }
    Start-Sleep -Seconds 1
} while ($true)
[IO.File]::WriteAllText((Join-Path $qaPrivate 'postgres_port'), [string]$DatabasePort)
$hasUsers = (Invoke-QaSql "SELECT to_regclass('public.users') IS NOT NULL;") -eq 't'
$hasLedger = (Invoke-QaSql "SELECT to_regclass('public.qa_schema_migrations') IS NOT NULL;") -eq 't'
if ($hasUsers -and -not $hasLedger) { throw 'Existing database has no migration ledger. Verify its schema before adopting migrations; nothing was replayed.' }
$null = Invoke-QaSql 'CREATE TABLE IF NOT EXISTS qa_schema_migrations (name TEXT PRIMARY KEY, sha256 TEXT NOT NULL, applied_at TIMESTAMPTZ NOT NULL DEFAULT NOW());'
foreach ($migration in (Get-ChildItem -LiteralPath (Join-Path $repoRoot 'backend\migrations') -Filter 'V*.sql' | Sort-Object Name)) {
    $hash = (Get-FileHash -LiteralPath $migration.FullName -Algorithm SHA256).Hash
    $name = $migration.Name
    $appliedHash = Invoke-QaSql "SELECT sha256 FROM qa_schema_migrations WHERE name='$name';"
    if ($appliedHash) {
        if ($appliedHash -ne $hash) { throw "Applied migration changed: $name" }
        continue
    }
    $sql = [IO.File]::ReadAllText($migration.FullName)
    $null = Invoke-QaSql ("BEGIN;`n" + $sql + "`nINSERT INTO qa_schema_migrations(name,sha256) VALUES('$name','$hash');`nCOMMIT;")
    Write-Host "Applied $name"
}
$mediaDir = Join-Path $qaPrivate 'media'
$avatarDir = Join-Path $qaPrivate 'avatars'
$null = New-Item -ItemType Directory -Path $mediaDir, $avatarDir -Force
Write-Host 'QA database schema is ready. Credentials remain outside the repository.'
