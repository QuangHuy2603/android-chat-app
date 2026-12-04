# Windows PowerShell 5.1. Starts only the existing isolated QA environment.
[CmdletBinding()]
param()
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$qaRoot = Split-Path -Parent $PSScriptRoot
$qaContainer = 'android-chat-qa-postgres'
$qaContext = 'desktop-linux'
$qaHealthUrl = 'http://127.0.0.1:18080/health'
$qaPrivate = Join-Path $env:LOCALAPPDATA 'AndroidChatQA\runtime'
$qaSecret = Join-Path $qaPrivate 'postgres_password'
$qaLegacySecret = Join-Path $env:LOCALAPPDATA 'Temp\android-chat-qa-postgres\postgres_password'
$qaPortFile = Join-Path $qaPrivate 'postgres_port'
$qaDbPort = if (Test-Path -LiteralPath $qaPortFile) { [IO.File]::ReadAllText($qaPortFile).Trim() } else { '55484' }
if ($qaDbPort -notin @('25484','55484')) { throw 'QA database port is not allowlisted.' }
$qaMedia = Join-Path $qaPrivate 'media'
$qaLegacyMedia = Join-Path $env:LOCALAPPDATA 'Temp\android-chat-qa-postgres\media'
if (-not (Test-Path -LiteralPath $qaMedia) -and (Test-Path -LiteralPath $qaLegacyMedia)) { $qaMedia = $qaLegacyMedia }
$qaAvatars = Join-Path $qaPrivate 'avatars'

function Get-QaHealth {
    try { Invoke-RestMethod -Uri $qaHealthUrl -TimeoutSec 3 } catch { return $null }
}
function Test-QaDocker {
    try {
        $null = & $script:qaDocker --context $qaContext version --format '{{.Server.Version}}' 2>&1
        return ($LASTEXITCODE -eq 0)
    } catch { return $false }
}
$qaDockerCommand = Get-Command docker.exe -ErrorAction SilentlyContinue
if ($null -eq $qaDockerCommand) { throw 'Khong tim thay docker.exe. Hay mo/cai Docker Desktop.' }
$script:qaDocker = $qaDockerCommand.Source
Write-Host '[1/4] Kiem tra Docker Desktop...'
if (-not (Test-QaDocker)) {
    $desktop = @((Join-Path $env:ProgramFiles 'Docker\Docker\Docker Desktop.exe'), (Join-Path $env:LOCALAPPDATA 'Programs\DockerDesktop\Docker Desktop.exe')) | Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
    if ($desktop) { Start-Process -FilePath $desktop -WindowStyle Hidden }
    $deadline = (Get-Date).AddSeconds(90)
    while (-not (Test-QaDocker)) {
        if ((Get-Date) -gt $deadline) { throw 'Chua truy cap duoc Docker context desktop-linux. Mo Docker Desktop, cho Engine san sang va thu lai; khong thay context/port he thong.' }
        Start-Sleep -Seconds 2
    }
}

Write-Host "[2/4] Kiem tra PostgreSQL QA $qaDbPort..."
$bindingJson = & $qaDocker --context $qaContext container inspect $qaContainer --format '{{json .HostConfig.PortBindings}}' 2>&1
if ($LASTEXITCODE -ne 0) { throw 'Khong co container android-chat-qa-postgres. Script khong tu tao DB/volume moi.' }
$binding = ($bindingJson | ConvertFrom-Json).'5432/tcp'
if (@($binding).Count -ne 1 -or $binding[0].HostIp -ne '127.0.0.1' -or $binding[0].HostPort -ne $qaDbPort) { throw 'Container QA khong map dung cong QA duoc cau hinh. Dung de tranh nham DB.' }
$mounts = & $qaDocker --context $qaContext container inspect $qaContainer --format '{{json .Mounts}}' | ConvertFrom-Json
if (@($mounts | Where-Object { $_.Type -eq 'volume' -and $_.Name -eq 'android_chat_qa_pgdata' -and $_.Destination -eq '/var/lib/postgresql/data' }).Count -ne 1) { throw 'Persistent volume QA khong dung. Khong tu sua/xoa volume.' }
$running = & $qaDocker --context $qaContext container inspect $qaContainer --format '{{.State.Running}}'
if ($running -ne 'true') {
    $null = & $qaDocker --context $qaContext start $qaContainer
    if ($LASTEXITCODE -ne 0) { throw 'Khong start duoc container QA hien co.' }
}
$deadline = (Get-Date).AddSeconds(40)
do {
    $null = & $qaDocker --context $qaContext exec $qaContainer pg_isready -U postgres -d android_chat_qa 2>&1
    if ($LASTEXITCODE -eq 0) { break }
    if ((Get-Date) -gt $deadline) { throw 'PostgreSQL QA chua san sang.' }
    Start-Sleep -Seconds 1
} while ($true)

$schemaReady = & $qaDocker --context $qaContext exec $qaContainer psql -X -A -t -U postgres -d android_chat_qa -c "SELECT to_regclass('public.forwarded_media_grants') IS NOT NULL AND to_regclass('public.call_participants') IS NOT NULL;"
if ($LASTEXITCODE -ne 0 -or $schemaReady.Trim() -ne 't') { throw 'QA schema requires preparation. Run scripts/Prepare-StableQa.ps1 after verifying the QA database.' }

Write-Host '[3/4] Khoi dong Backend QA 18080...'
$listeners = @(Get-NetTCPConnection -LocalPort 18080 -State Listen -ErrorAction SilentlyContinue)
$health = Get-QaHealth
if ($listeners.Count -gt 0) {
    $ownerIds = @($listeners | Select-Object -ExpandProperty OwningProcess -Unique)
    $qaConnections = @(Get-NetTCPConnection -ErrorAction SilentlyContinue | Where-Object { $_.OwningProcess -in $ownerIds -and $_.RemotePort -eq [int]$qaDbPort -and $_.State -eq 'Established' })
    if ($null -eq $health -or $health.service -ne 'android-chat-backend' -or $health.status -ne 'UP' -or $health.database -ne 'UP' -or $qaConnections.Count -eq 0) {
        throw 'Cong 18080 dang duoc dung nhung chua xac minh la Backend QA/database da cau hinh. Script khong kill process hay doi port.'
    }
    Write-Host 'Backend QA da chay; giu nguyen process hien tai.'
} else {
    if (-not (Test-Path -LiteralPath $qaSecret)) {
        if (-not (Test-Path -LiteralPath $qaLegacySecret)) { throw 'Thieu file mat khau QA private. Khong tao password/DB moi; can khoi phuc cau hinh QA.' }
        if (-not (Test-Path -LiteralPath $qaPrivate)) { $null = New-Item -ItemType Directory -Path $qaPrivate -Force }
        $sid = [Security.Principal.WindowsIdentity]::GetCurrent().User
        $null = & icacls.exe $qaPrivate /inheritance:r /grant:r ("*" + $sid.Value + ":(OI)(CI)F")
        if ($LASTEXITCODE -ne 0) { throw 'Could not restrict QA private-directory permissions.' }
        [IO.File]::Copy($qaLegacySecret, $qaSecret, $false)
    }
    $qaJar = Join-Path $qaRoot 'backend\build\install\android-chat-backend\lib\android-chat-backend-0.1.0-SNAPSHOT.jar'
    if (-not (Test-Path -LiteralPath $qaJar)) { throw 'Chua co Backend build. Chay .\gradlew.bat installDist tu thu muc backend, sau do mo START_QA.cmd lai.' }
    $java = Join-Path $env:ProgramFiles 'Java\jdk-21.0.12.1\bin\java.exe'
    if (-not (Test-Path -LiteralPath $java)) {
        $javaCommand = Get-Command java.exe -ErrorAction SilentlyContinue
        if ($null -eq $javaCommand) { throw 'Khong tim thay Java 21. Hay cau hinh JDK cho project.' }
        $java = $javaCommand.Source
    }
    $qaLogDir = Join-Path $qaPrivate 'logs'
    $null = New-Item -ItemType Directory -Path $qaLogDir -Force
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $outLog = Join-Path $qaLogDir "$stamp-backend.log"
    $errLog = Join-Path $qaLogDir "$stamp-backend-error.log"
    $firebasePrivate = Join-Path $qaPrivate 'firebase-admin.json'
    if (-not (Test-Path -LiteralPath $firebasePrivate) -and -not $env:FIREBASE_CREDENTIALS_PATH -and -not $env:GOOGLE_APPLICATION_CREDENTIALS) { Write-Host 'FCM NOT CONFIGURED - push gate remains pending.' -ForegroundColor Yellow }
    $vars = @{
        APP_ENV = 'dev'; PORT = '18080'; DB_URL = "jdbc:postgresql://127.0.0.1:${qaDbPort}/android_chat_qa"
        DB_USER = 'postgres'; DB_PASSWORD = [IO.File]::ReadAllText($qaSecret).Trim()
        MEDIA_DEV_ENABLED = 'true'; MEDIA_STORAGE_DIR = $qaMedia; AVATAR_STORAGE_DIR = $qaAvatars; PHONE_VERIFICATION_DEV_ENABLED = 'true'
        FIREBASE_CREDENTIALS_PATH = $(if (Test-Path -LiteralPath $firebasePrivate) { $firebasePrivate } else { $env:FIREBASE_CREDENTIALS_PATH });
        JWT_SECRET = $null; JWT_ISSUER = 'android-chat-backend'; JWT_AUDIENCE = 'android-chat-clients'
    }
    $saved = @{}
    try {
        foreach ($key in $vars.Keys) {
            $saved[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
            [Environment]::SetEnvironmentVariable($key, $vars[$key], 'Process')
        }
        $classPath = Join-Path $qaRoot 'backend\build\install\android-chat-backend\lib\*'
        $process = Start-Process -FilePath $java -ArgumentList @('-cp', ('"' + $classPath + '"'), 'vn.edu.hcmute.androidchat.backend.ApplicationKt') -WorkingDirectory (Join-Path $qaRoot 'backend') -WindowStyle Hidden -RedirectStandardOutput $outLog -RedirectStandardError $errLog -PassThru
        Write-Host "Backend QA PID: $($process.Id)"
    } finally {
        foreach ($key in $saved.Keys) { [Environment]::SetEnvironmentVariable($key, $saved[$key], 'Process') }
        $vars.Clear()
    }
    $deadline = (Get-Date).AddSeconds(45)
    do {
        $health = Get-QaHealth
        if ($null -ne $health -and $health.status -eq 'UP' -and $health.database -eq 'UP') { break }
        if ($process.HasExited -or (Get-Date) -gt $deadline) { throw "Backend QA chua UP. Xem log tai $qaLogDir (khong gui credentials)." }
        Start-Sleep -Seconds 1
    } while ($true)
}

Write-Host '[4/4] Thiet lap ket noi USB cho dien thoai...'
$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
if (-not (Test-Path -LiteralPath $adb)) { Write-Host 'Backend da UP. Chua tim thay ADB; kiem tra Android SDK.'; return }
$previousErrorPreference = $ErrorActionPreference
try {
    $ErrorActionPreference = 'Continue'
    $lines = @(& $adb devices 2>$null)
    $adbCode = $LASTEXITCODE
} finally { $ErrorActionPreference = $previousErrorPreference }
if ($adbCode -ne 0) { throw 'ADB chua truy cap duoc dien thoai. Kiem tra Android SDK/USB.' }
$ready = 0
foreach ($line in $lines) {
    if ($line -match '^(\S+)\s+device\s*$') {
        $serial = $Matches[1]
        $null = & $adb -s $serial reverse tcp:18080 tcp:18080
        if ($LASTEXITCODE -ne 0) { throw "Khong tao duoc ADB reverse cho $serial. Cam lai cap USB va thu lai." }
        $ready++
        Write-Host "USB san sang: $serial"
    } elseif ($line -match '^(\S+)\s+(unauthorized|offline)') {
        Write-Host "Dien thoai $($Matches[1]): $($Matches[2]). Tu mo khoa/chap nhan USB debugging, roi chay lai file nay."
    }
}
Write-Host ''
Write-Host 'BACKEND UP / DATABASE UP' -ForegroundColor Green
if ($ready -gt 0) { Write-Host 'READY - Mo Android Chat tren dien thoai. Khong can cai lai app hoac tao lai tai khoan.' -ForegroundColor Green }
else { Write-Host 'Chua co dien thoai USB san sang. Cam cap du lieu, mo khoa, cho phep USB debugging va chay lai.' }
Write-Host "Health: $qaHealthUrl"
