# 成员5 5.2 QA 实例健康检查：UP(code=0) 与断库 DEPENDENCY_DOWN(code=3002/DOWN)
# 隔离原则：仅监听 127.0.0.1:8098/8099；UP 连独立 QA 库 campus_loop_qa_20261216；
#           DOWN 连无监听的 127.0.0.1:3307 模拟断库（不停 3306、不碰 8080/campus_loop）。
# 进程：Start-Process 起 java 并记录 PID，验证后仅 Stop-Process 该 PID。
$ErrorActionPreference = 'Continue'
$env:JAVA_HOME = 'C:\deepseek workspace\环境\jdk\jdk-25.0.5.1+2'
$java = "$env:JAVA_HOME\bin\java.exe"
$mysql = 'C:\deepseek workspace\env\mysql\mysql-8.4.13-winx64\bin\mysql.exe'
$repo  = 'D:\deepseek\java_train_git'
$db    = 'campus_loop_qa_20261216'
$storage = "D:\deepseek\env\tmp\qa-storage\$db"
$font  = 'C:\Windows\Fonts\NotoSansSC-VF.ttf'
$cp    = "D:\deepseek\env\tmp\probe-classes;$repo\target\classes;$repo\target\campus-loop\WEB-INF\lib\*"
$evd   = "$repo\docs\04-实现\证据"
$log   = "$evd\5.2-QA健康检查-UP与断库3002-20261216.log"
$tmp   = 'D:\deepseek\env\tmp\health-qa'
New-Item -ItemType Directory -Force -Path $tmp,$evd | Out-Null
$env:MYSQL_PWD = ''
$OutputEncoding = [System.Text.UTF8Encoding]::new()
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new()
Set-Location $repo
Start-Transcript -Path $log -Force | Out-Null
$script:fail = 0

# 与 FoundationSmoke 一致的 departure scope 校验值（仅启动参数，cron 全关）
$scope = (& $mysql --host=127.0.0.1 --port=3306 --user=root --batch --skip-column-names $db -e "SELECT accept_scope FROM club WHERE id=1;" 2>$null | Out-String).Trim()
$sha = [BitConverter]::ToString([System.Security.Cryptography.SHA256]::Create().ComputeHash([System.Text.Encoding]::UTF8.GetBytes($scope))).Replace('-','').ToLower()
$signingKey = [Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))

function Build-Args([int]$port,[string]$url){
  $a = @(
    "`"-Djava.io.tmpdir=D:\deepseek\env\tmp\java-tmp`"",
    "`"-cp`"", "`"$cp`"",
    "edu.csu.campusloop.CampusLoopApplication",
    "`"--spring.profiles.active=test`"",
    "`"--server.address=127.0.0.1`"",
    "`"--server.port=$port`"",
    "`"--spring.datasource.url=$url`"",
    "`"--spring.datasource.username=root`"",
    "`"--spring.datasource.password=`"",
    "`"--spring.data.redis.port=1`"",
    "`"--spring.data.redis.connect-timeout=200ms`"",
    "`"--campus-loop.storage.upload=$storage\upload`"",
    "`"--campus-loop.storage.certificate=$storage\certificate`"",
    "`"--campus-loop.storage.backup=$storage\backup`"",
    "`"--campus-loop.storage.signing-key=$signingKey`"",
    "`"--campus-loop.storage.pdf-font=$font`"",
    "`"--campus-loop.jobs.enabled=true`"",
    "`"--campus-loop.jobs.notify-cron=-`"",
    "`"--campus-loop.jobs.certificate-cron=-`"",
    "`"--campus-loop.jobs.order-cron=-`"",
    "`"--campus-loop.jobs.demand-cron=-`"",
    "`"--campus-loop.jobs.departure-cron=-`"",
    "`"--campus-loop.jobs.stats-cron=-`"",
    "`"--campus-loop.jobs.idempotency-cron=-`"",
    "`"--campus-loop.jobs.departure-scopes[1].scope-sha256=$sha`"",
    "`"--campus-loop.jobs.departure-scopes[1].category-ids=11`""
  )
  return ($a -join ' ')
}
function Start-Qa([int]$port,[string]$url,[string]$tag){
  $argString = Build-Args $port $url
  $out = "$tmp\$tag.out.log"; $err = "$tmp\$tag.err.log"
  $p = Start-Process -FilePath $java -ArgumentList $argString -PassThru -WindowStyle Hidden -RedirectStandardOutput $out -RedirectStandardError $err
  Write-Host "[$tag] started pid=$($p.Id) listen=127.0.0.1:$port"
  Write-Host "[$tag] url=$url"
  return @{ p=$p; out=$out; err=$err; port=$port; tag=$tag }
}
function Wait-Health($ctx,[int]$expectCode,[int]$timeoutSec=85){
  $p=$ctx.p; $port=$ctx.port; $deadline=(Get-Date).AddSeconds($timeoutSec); $last='no-response'
  while((Get-Date) -lt $deadline){
    if($p.HasExited){ return "PROCESS_EXITED exit=$($p.ExitCode) last=$last" }
    try{
      $r = Invoke-WebRequest -Uri "http://127.0.0.1:$port/api/health" -UseBasicParsing -TimeoutSec 4
      $last = "HTTP $($r.StatusCode) body=$($r.Content)"
      if($r.Content -match ('"code":'+$expectCode+'\b')){ return $last }
    }catch{ $last = "ERR $($_.Exception.Message)" }
    Start-Sleep -Seconds 2
  }
  return "TIMEOUT last=$last"
}
function Stop-Qa($ctx){
  $p=$ctx.p
  if($p -and -not $p.HasExited){ Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue; Start-Sleep -Seconds 2 }
  $alive = $null -ne (Get-Process -Id $p.Id -ErrorAction SilentlyContinue)
  $listen = Get-NetTCPConnection -LocalPort $ctx.port -State Listen -ErrorAction SilentlyContinue
  Write-Host "[$($ctx.tag)] stop pid=$($p.Id) stillAlive=$alive port$($ctx.port)-listening=$([bool]$listen)"
}
function Show-StartupTail($ctx){
  Write-Host "--- [$($ctx.tag)] startup key lines (stdout/stderr) ---"
  foreach($f in @($ctx.out,$ctx.err)){
    if(Test-Path $f){
      Select-String -LiteralPath $f -Pattern 'Started CampusLoopApplication|Tomcat started|Tomcat initialized|APPLICATION FAILED|BeanCreationException|CommunicationsException|Connection refused|ERROR' -ErrorAction SilentlyContinue |
        Select-Object -First 12 | ForEach-Object { Write-Host ("  " + $_.Line.Trim()) }
    }
  }
}

Write-Host "== QA health check UP + dependency-down (3002) =="
Write-Host "time=$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')"
$p3307 = Get-NetTCPConnection -LocalPort 3307 -State Listen -ErrorAction SilentlyContinue
Write-Host "precheck 3307 listening (expect empty): $([bool]$p3307)"
foreach($port in 8098,8099){ $busy = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue; if($busy){ Write-Host "WARN port $port already in use"; $script:fail++ } }

# 1) UP instance -> QA db on 3306
$upUrl = "jdbc:mysql://127.0.0.1:3306/$db`?characterEncoding=UTF-8&connectionCollation=utf8mb4_0900_ai_ci&connectionTimeZone=Asia/Shanghai"
$up = Start-Qa 8099 $upUrl 'up'
$resUp = Wait-Health $up 0
Write-Host "[UP] /api/health -> $resUp"
if($resUp -match '"code":0\b' -and $resUp -match '"status":"UP"'){ Write-Host '[PASS] UP instance returns code=0 status=UP' } else { Write-Host '[FAIL] UP instance did not return code=0/UP'; $script:fail++ }
Show-StartupTail $up
Stop-Qa $up

Start-Sleep -Seconds 3

# 2) DOWN instance -> nothing listening on 3307
$downUrl = "jdbc:mysql://127.0.0.1:3307/$db`?characterEncoding=UTF-8&connectionCollation=utf8mb4_0900_ai_ci&connectionTimeZone=Asia/Shanghai"
$down = Start-Qa 8098 $downUrl 'down'
$resDown = Wait-Health $down 3002
Write-Host "[DOWN] /api/health -> $resDown"
if($resDown -match '"code":3002\b' -and $resDown -match '"status":"DOWN"'){ Write-Host '[PASS] dependency-down instance returns code=3002 status=DOWN' } else { Write-Host '[FAIL] DOWN instance did not return code=3002/DOWN'; $script:fail++ }
Show-StartupTail $down
Stop-Qa $down

Write-Host "`n== SUMMARY fail=$script:fail =="
Write-Host "note: HTTP status stays 200 by design (HealthController returns Result); body code distinguishes UP(0)/DOWN(3002)."
Copy-Item -LiteralPath $PSCommandPath -Destination "$evd\5.2-QA健康检查-UP与断库脚本-20261216.ps1" -Force
Stop-Transcript | Out-Null
exit $script:fail
