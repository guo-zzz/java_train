[CmdletBinding()]
param(
    [string]$StateDirectory = (Join-Path $env:LOCALAPPDATA "CampusLoopPublicTunnel")
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$pidFile = Join-Path $StateDirectory "tunnel.pid"
$urlFile = Join-Path $StateDirectory "public-url.txt"

if (-not (Test-Path -LiteralPath $pidFile)) {
    Write-Host "No saved tunnel PID was found in $StateDirectory."
    exit 0
}

$tunnelPid = [int](Get-Content -LiteralPath $pidFile -Raw).Trim()
$tunnel = Get-Process -Id $tunnelPid -ErrorAction SilentlyContinue
if ($tunnel -and $tunnel.ProcessName -eq "ssh") {
    Stop-Process -Id $tunnelPid -Force
    Write-Host "Stopped public tunnel process $tunnelPid."
}
else {
    Write-Host "Tunnel process $tunnelPid is not running."
}

Remove-Item -LiteralPath $pidFile, $urlFile -Force -ErrorAction SilentlyContinue
