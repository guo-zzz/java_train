[CmdletBinding()]
param(
    [int]$Port = 18080,
    [switch]$NoBrowser
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$codeDir = Get-ChildItem -LiteralPath $projectRoot -Directory |
    Where-Object { Test-Path -LiteralPath (Join-Path $_.FullName "campus-loop.war") } |
    Select-Object -First 1
if (-not $codeDir) { throw "Cannot find the campus-loop WAR directory under $projectRoot." }
$warPath = Join-Path $codeDir.FullName "campus-loop.war"

$runtimeRoot = "D:\dsh\_ui_runtime\public"
$storage = Join-Path $runtimeRoot "storage"
$managed = Join-Path $runtimeRoot "managed"
$mysqlData = "D:\dsh\_m4_runtime\mysql-data"
$mysqlBase = "C:\Program Files\MySQL\MySQL Server 8.0"
$mysqlExe = Join-Path $mysqlBase "bin\mysqld.exe"
$mysqlAdmin = Join-Path $mysqlBase "bin\mysqladmin.exe"
$javaExe = "D:\Develop\Java\jdk-25\bin\java.exe"
$signingKeyFile = "D:\dsh\_m4_runtime\signing-key.txt"
$fontFile = "D:\dsh\_m4_runtime\font-live.ttf"
$watchdog = Join-Path $managed "run-tunnel-loop.ps1"
$urlFile = Join-Path $managed "public-url.txt"
$urlTxt = Join-Path $runtimeRoot "public-endpoint.txt"
$appOut = Join-Path $runtimeRoot "demo-app.stdout.log"
$appErr = Join-Path $runtimeRoot "demo-app.stderr.log"
$mysqlLog = "D:\dsh\_m4_runtime\mysql-server.log"

foreach ($directory in @($runtimeRoot, $storage, $managed, (Join-Path $storage "upload"), (Join-Path $storage "certificate"), (Join-Path $storage "backup"))) {
    New-Item -ItemType Directory -Force -Path $directory | Out-Null
}
$stopFlag = Join-Path $managed "stop.requested"
Remove-Item -LiteralPath $stopFlag -Force -ErrorAction SilentlyContinue

function Test-Port([int]$TargetPort) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $pending = $client.BeginConnect("127.0.0.1", $TargetPort, $null, $null)
        if (-not $pending.AsyncWaitHandle.WaitOne(700)) { return $false }
        $client.EndConnect($pending)
        return $true
    }
    catch { return $false }
    finally { $client.Close() }
}

function Test-AppHealth {
    try {
        $health = Invoke-RestMethod -Uri "http://127.0.0.1:$Port/api/health" -TimeoutSec 3
        return ($health.code -eq 0 -and $health.data.status -eq "UP")
    }
    catch { return $false }
}

function Invoke-CheckedStart {
    param([string]$FilePath, [string[]]$Arguments, [string]$WorkingDirectory = "", [string]$StdOut = "", [string]$StdErr = "")
    $params = @{ FilePath = $FilePath; ArgumentList = $Arguments; PassThru = $true; WindowStyle = "Hidden" }
    if ($WorkingDirectory) { $params.WorkingDirectory = $WorkingDirectory }
    if ($StdOut) { $params.RedirectStandardOutput = $StdOut }
    if ($StdErr) { $params.RedirectStandardError = $StdErr }
    return (Start-Process @params)
}

Write-Host "[1/3] Checking MySQL on 127.0.0.1:3307 ..."
if (-not (Test-Port 3307)) {
    if (-not (Test-Path -LiteralPath $mysqlExe)) { throw "MySQL server executable not found: $mysqlExe" }
    $mysqlArgs = @(
        "--no-defaults",
        "--basedir=`"$mysqlBase`"",
        "--datadir=`"$mysqlData`"",
        "--port=3307",
        "--bind-address=127.0.0.1",
        "--mysqlx=0",
        "--skip-log-bin",
        "--character-set-server=utf8mb4",
        "--collation-server=utf8mb4_0900_ai_ci",
        "--log-error=`"$mysqlLog`""
    )
    $mysqlProcess = Invoke-CheckedStart -FilePath $mysqlExe -Arguments $mysqlArgs -WorkingDirectory $mysqlBase
    Set-Content -LiteralPath (Join-Path $managed "mysql.pid") -Value $mysqlProcess.Id -Encoding ascii
    $ready = $false
    for ($i = 0; $i -lt 50; $i++) {
        Start-Sleep -Milliseconds 500
        if (Test-Port 3307) { $ready = $true; break }
    }
    if (-not $ready) { throw "MySQL did not become ready. Check $mysqlLog" }
} else {
    Write-Host "      MySQL is already running."
}

Write-Host "[2/3] Checking campus-loop on http://127.0.0.1:$Port ..."
if (-not (Test-AppHealth)) {
    if (-not (Test-Path -LiteralPath $javaExe)) { throw "Java runtime not found: $javaExe" }
    $env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $javaExe)
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $env:SPRING_DATASOURCE_URL = "jdbc:mysql://127.0.0.1:3307/campus_loop?characterEncoding=UTF-8&connectionCollation=utf8mb4_0900_ai_ci&connectionTimeZone=Asia/Shanghai"
    $env:SPRING_DATASOURCE_USERNAME = "m4app"
    $env:SPRING_DATASOURCE_PASSWORD = "M4-App-Pass-2026"
    $env:CAMPUS_LOOP_JOBS_ENABLED = "false"
    $env:SPRING_DATA_REDIS_PORT = "1"
    $env:CAMPUS_LOOP_FILE_SIGNING_KEY = (Get-Content -Raw -Encoding ASCII $signingKeyFile).Trim()
    if (Test-Path -LiteralPath $fontFile) { $env:CAMPUS_LOOP_PDF_FONT = $fontFile.Replace("\", "/") }
    $javaArgs = @(
        "-jar", "`"$warPath`"",
        "--spring.profiles.active=dev",
        "--server.port=$Port",
        "--server.forward-headers-strategy=native",
        "--spring.datasource.hikari.maximum-pool-size=12",
        "--campus-loop.storage.upload=$($storage.Replace('\','/'))/upload",
        "--campus-loop.storage.certificate=$($storage.Replace('\','/'))/certificate",
        "--campus-loop.storage.backup=$($storage.Replace('\','/'))/backup"
    )
    $appProcess = Invoke-CheckedStart -FilePath $javaExe -Arguments $javaArgs -WorkingDirectory $codeDir.FullName -StdOut $appOut -StdErr $appErr
    Set-Content -LiteralPath (Join-Path $managed "app.pid") -Value $appProcess.Id -Encoding ascii
    Write-Host "      Waiting for Spring Boot startup ..."
    $healthy = $false
    for ($i = 0; $i -lt 120; $i++) {
        Start-Sleep -Milliseconds 500
        if ($appProcess.HasExited) { throw "campus-loop exited during startup (code $($appProcess.ExitCode)). See $appOut and $appErr" }
        if (Test-AppHealth) { $healthy = $true; break }
    }
    if (-not $healthy) { throw "campus-loop did not become healthy within 60 seconds. See $appOut and $appErr" }
} else {
    Write-Host "      The application is already running."
}

Write-Host "[3/3] Starting the public HTTPS tunnel watchdog ..."
$publicUrl = ""
if (Test-Path -LiteralPath $urlFile) { $publicUrl = (Get-Content -LiteralPath $urlFile -Raw).Trim() }
$tunnelOk = $false
if ($publicUrl -match '^https://[a-z0-9]+[.]srv[.]us/?$') {
    try {
        $probe = Invoke-WebRequest -Uri ($publicUrl.TrimEnd("/") + "/api/health") -TimeoutSec 8 -UseBasicParsing
        $tunnelOk = ($probe.StatusCode -eq 200 -and $probe.Content -match '"status":"UP"')
    } catch { $tunnelOk = $false }
}
if (-not $tunnelOk) {
    if (-not (Test-Path -LiteralPath $watchdog)) { throw "Tunnel watchdog not found: $watchdog" }
    $watchdogProcess = Start-Process -FilePath "powershell.exe" -ArgumentList @("-NoLogo", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $watchdog) -PassThru -WindowStyle Hidden
    Set-Content -LiteralPath (Join-Path $managed "watchdog.pid") -Value $watchdogProcess.Id -Encoding ascii
    Write-Host "      Waiting for srv.us to assign a public address ..."
    $assigned = $false
    for ($i = 0; $i -lt 70; $i++) {
        Start-Sleep -Milliseconds 700
        if (-not (Test-Path -LiteralPath $urlFile)) { continue }
        $publicUrl = (Get-Content -LiteralPath $urlFile -Raw).Trim()
        if ($publicUrl -notmatch '^https://[a-z0-9]+[.]srv[.]us/?$') { continue }
        try {
            $probe = Invoke-WebRequest -Uri ($publicUrl.TrimEnd("/") + "/api/health") -TimeoutSec 4 -UseBasicParsing
            if ($probe.StatusCode -eq 200 -and $probe.Content -match '"status":"UP"') { $assigned = $true; break }
        } catch { }
    }
    if (-not $assigned) { throw "The tunnel did not become publicly reachable. Check $managed\tunnel-history.log" }
}
$publicUrl = (Get-Content -LiteralPath $urlFile -Raw).Trim()
Set-Content -LiteralPath $urlTxt -Value $publicUrl -Encoding utf8

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host "Campus Loop public demo is RUNNING" -ForegroundColor Green
Write-Host "Public URL: $publicUrl" -ForegroundColor Yellow
Write-Host "Local URL : http://127.0.0.1:$Port" -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green
Write-Host "Keep this window open. The tunnel watchdog reconnects automatically."
Write-Host "Run public-stop.cmd or press Ctrl+C here to stop the demo."
Write-Host ""

if (-not $NoBrowser) { try { Start-Process $publicUrl } catch { } }

$plannedStop = $false
try {
    while ($true) {
        Start-Sleep -Seconds 2
        if (Test-Path -LiteralPath $stopFlag) {
            $plannedStop = $true
            Write-Host ""
            Write-Host "Stop requested by stop-demo. Shutting down the demo status window ..."
            break
        }
        if (-not (Test-Port 3307)) { throw "MySQL stopped unexpectedly. Check $mysqlLog" }
        if (-not (Test-AppHealth)) { throw "campus-loop stopped responding on port $Port. Check $appOut and $appErr" }
    }
}
finally {
    Write-Host ""
    if ($plannedStop) {
        Write-Host "Public demo stopped cleanly."
    } else {
        Write-Host "The start window was closed. Local app/database processes may still be running; use stop-demo.cmd to stop them."
    }
}
