[CmdletBinding()]
param()

$ErrorActionPreference = "Continue"
$runtimeRoot = "D:\dsh\_ui_runtime\public"
$managed = Join-Path $runtimeRoot "managed"
if (Test-Path -LiteralPath $managed) {
    # Tell the live start-demo status window that this shutdown is intentional.
    Set-Content -LiteralPath (Join-Path $managed "stop.requested") -Value (Get-Date).ToString("o") -Encoding ascii
}

function Stop-SavedProcess([string]$Name, [string[]]$AllowedNames) {
    $file = Join-Path $managed ($Name + ".pid")
    if (-not (Test-Path -LiteralPath $file)) { return }
    $savedPid = 0
    [void][int]::TryParse((Get-Content -LiteralPath $file -Raw).Trim(), [ref]$savedPid)
    if ($savedPid -le 0) { return }
    $process = Get-Process -Id $savedPid -ErrorAction SilentlyContinue
    if ($process -and ($AllowedNames -contains $process.ProcessName)) {
        Stop-Process -Id $savedPid -Force -ErrorAction SilentlyContinue
        Write-Host "Stopped $Name (PID $savedPid)."
    }
    Remove-Item -LiteralPath $file -Force -ErrorAction SilentlyContinue
}

# Stop the tunnel watchdog first, then its SSH child.
Stop-SavedProcess -Name "watchdog" -AllowedNames @("powershell", "pwsh")
Stop-SavedProcess -Name "tunnel" -AllowedNames @("ssh")

# Stop only the application process recorded by this launcher.
Stop-SavedProcess -Name "app" -AllowedNames @("java", "javaw")

# MySQL has its own authenticated local shutdown protocol.
$mysqlAdmin = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqladmin.exe"
if (Test-Path -LiteralPath $mysqlAdmin) {
    & $mysqlAdmin --protocol=TCP --host=127.0.0.1 --port=3307 --user=root shutdown 2>$null | Out-Null
    if ($LASTEXITCODE -eq 0) { Write-Host "Stopped MySQL on 127.0.0.1:3307." }
}
Remove-Item -LiteralPath (Join-Path $managed "mysql.pid") -Force -ErrorAction SilentlyContinue
Write-Host "Public demo stop requested."
