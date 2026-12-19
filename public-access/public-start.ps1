[CmdletBinding()]
param(
    [int]$Port = 18080,
    [string]$TunnelHost = "srv.us",
    [string]$StateDirectory = (Join-Path $env:LOCALAPPDATA "CampusLoopPublicTunnel")
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$localUrl = "http://127.0.0.1:$Port"
function Test-LocalApp {
    try {
        $health = Invoke-RestMethod -Uri "$localUrl/api/health" -TimeoutSec 3
        return ($health.code -eq 0 -and $health.data.status -eq "UP")
    }
    catch {
        return $false
    }
}

if (-not (Test-LocalApp)) {
    throw "No healthy campus-loop app at $localUrl. Start the WAR or source build first, then run this script again."
}

$ssh = (Get-Command ssh.exe -ErrorAction SilentlyContinue).Source
if (-not $ssh) {
    throw "OpenSSH client was not found. Enable the Windows optional feature 'OpenSSH Client' first."
}

New-Item -ItemType Directory -Force -Path $StateDirectory | Out-Null
$StateDirectory = (Resolve-Path -LiteralPath $StateDirectory).Path
$keyPath = Join-Path $StateDirectory "id_ed25519"
$knownHosts = Join-Path $StateDirectory "known_hosts"
$pidFile = Join-Path $StateDirectory "tunnel.pid"
$urlFile = Join-Path $StateDirectory "public-url.txt"
$stdoutFile = Join-Path $StateDirectory "tunnel.stdout.log"
$stderrFile = Join-Path $StateDirectory "tunnel.stderr.log"

if (Test-Path -LiteralPath $pidFile) {
    $oldPid = [int](Get-Content -LiteralPath $pidFile -Raw).Trim()
    $oldProcess = Get-Process -Id $oldPid -ErrorAction SilentlyContinue
    if ($oldProcess -and $oldProcess.ProcessName -eq "ssh") {
        if (Test-Path -LiteralPath $urlFile) {
            $existingUrl = (Get-Content -LiteralPath $urlFile -Raw).Trim()
            Write-Host "A tunnel is already running (PID $oldPid)."
            Write-Host "Public URL: $existingUrl"
            Write-Host "Run public-stop.cmd first if you need a new address."
            exit 0
        }
    }
}

if (-not (Test-Path -LiteralPath $keyPath)) {
    $sshKeygen = (Get-Command ssh-keygen.exe -ErrorAction Stop).Source
    & $sshKeygen -t ed25519 -f $keyPath -N '""' -q -C "campus-loop-public-demo" | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw "Could not generate the dedicated tunnel key."
    }
}

Remove-Item -LiteralPath $stdoutFile, $stderrFile, $urlFile -Force -ErrorAction SilentlyContinue
$sshArguments = @(
    "-T",
    "-i", $keyPath,
    "-o", "IdentitiesOnly=yes",
    "-o", "BatchMode=yes",
    "-o", "StrictHostKeyChecking=accept-new",
    "-o", "UserKnownHostsFile=$knownHosts",
    "-o", "ServerAliveInterval=30",
    "-o", "ServerAliveCountMax=3",
    "-o", "ExitOnForwardFailure=yes",
    "-o", "ConnectTimeout=15",
    "-R", "80:127.0.0.1:$Port",
    $TunnelHost
)

$tunnel = Start-Process -FilePath $ssh -ArgumentList $sshArguments -PassThru -WindowStyle Hidden `
    -RedirectStandardOutput $stdoutFile -RedirectStandardError $stderrFile
Set-Content -LiteralPath $pidFile -Value $tunnel.Id -Encoding ascii

$publicUrl = $null
for ($attempt = 0; $attempt -lt 70; $attempt++) {
    Start-Sleep -Milliseconds 500
    if ($tunnel.HasExited) {
        $details = if (Test-Path -LiteralPath $stderrFile) { (Get-Content -LiteralPath $stderrFile -Raw) } else { "" }
        throw "The tunnel process exited before assigning an address. $details"
    }
    foreach ($logFile in @($stdoutFile, $stderrFile)) {
        if (Test-Path -LiteralPath $logFile) {
            $text = [string](Get-Content -LiteralPath $logFile -Raw -ErrorAction SilentlyContinue)
            $match = [regex]::Match($text, "https://[a-z0-9]+[.]srv[.]us/?")
            if ($match.Success) {
                $publicUrl = $match.Value
                break
            }
        }
    }
    if ($publicUrl) { break }
}

if (-not $publicUrl) {
    if (-not $tunnel.HasExited) { Stop-Process -Id $tunnel.Id -Force -ErrorAction SilentlyContinue }
    Remove-Item -LiteralPath $pidFile -Force -ErrorAction SilentlyContinue
    throw "No public URL was assigned within 35 seconds. See $stderrFile for details."
}

Set-Content -LiteralPath $urlFile -Value $publicUrl -Encoding ascii
Write-Host ""
Write-Host "Public HTTPS URL: $publicUrl" -ForegroundColor Green
Write-Host "Tunnel PID: $($tunnel.Id)"
Write-Host "State and logs: $StateDirectory"
Write-Host "Keep this Windows session and the local campus-loop process running."
