# 成员5 m4 集成基线 FoundationSmoke 隔离复跑脚本（2026-12-17）
# 基线：origin/feature/m4-donation-integration @ e7d8248（detached worktree D:\deepseek\java_train_m4）
# 用途：在独立 QA 库 campus_loop_qa_20261217 上跑官方 FoundationSmoke，验证 D-06 并发审批死锁在 m4 是否仍复现。
# 纪律：不碰业务库 campus_loop 与 8080 实例；不向 m4 分支提交；root 空密码走 MYSQL_PWD，不落明文口令。
$ErrorActionPreference = 'Continue'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$env:JAVA_HOME = 'C:\deepseek workspace\环境\jdk\jdk-25.0.5.1+2'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

$mysql     = 'C:\deepseek workspace\env\mysql\mysql-8.4.13-winx64\bin\mysql.exe'
$m4        = 'D:\deepseek\java_train_m4'
$probeOut  = 'D:\deepseek\env\tmp\probe-classes-m4'
$cpFile    = 'D:\deepseek\env\tmp\m4-qa\cp.txt'
$db        = 'campus_loop_qa_20261217'
$storage   = "D:\deepseek\env\tmp\qa-storage-m4\$db"
$logdir    = 'D:\deepseek\env\tmp\m4-qa'
$probeLog  = "$logdir\m4-FoundationSmoke-20261217.log"
$deadlockLog = "$logdir\m4-FoundationSmoke-并发死锁现场-20261217.log"
$exitFile  = "$logdir\foundation-exit.txt"

$env:MYSQL_PWD = ''
$cp = (Get-Content -LiteralPath $cpFile -Raw).Trim()

# 每次清空 storage，避免 fileFlows 残留污染（昨天教训：upload/certificate/backup）
New-Item -ItemType Directory -Force -Path $storage | Out-Null
foreach ($sub in 'upload','certificate','backup') {
    $p = Join-Path $storage $sub
    if (Test-Path -LiteralPath $p) {
        Get-ChildItem -LiteralPath $p -Force -ErrorAction SilentlyContinue | Remove-Item -Recurse -Force -ErrorAction SilentlyContinue
    } else {
        New-Item -ItemType Directory -Force -Path $p | Out-Null
    }
}

$env:CAMPUS_QA_JDBC_URL = "jdbc:mysql://127.0.0.1:3306/${db}?characterEncoding=UTF-8&connectionCollation=utf8mb4_0900_ai_ci&connectionTimeZone=Asia/Shanghai"
$env:CAMPUS_QA_DB_USER = 'root'
$env:CAMPUS_QA_DB_PASSWORD = ''
$env:CAMPUS_QA_STORAGE = $storage
$env:CAMPUS_QA_PDF_FONT = 'C:\Windows\Fonts\NotoSansSC-VF.ttf'

Set-Location $m4
"===== FoundationSmoke on m4 e7d8248 / $db / $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss') =====" | Set-Content -LiteralPath $probeLog -Encoding UTF8
"[diag] JDBC URL = $env:CAMPUS_QA_JDBC_URL" | Add-Content -LiteralPath $probeLog -Encoding UTF8
"[diag] DB_USER = $env:CAMPUS_QA_DB_USER ; PASSWORD length = $($env:CAMPUS_QA_DB_PASSWORD.Length)" | Add-Content -LiteralPath $probeLog -Encoding UTF8
"[diag] storage = $storage" | Add-Content -LiteralPath $probeLog -Encoding UTF8

& java "-Djava.io.tmpdir=D:\deepseek\env\tmp\java-tmp" "-Dserver.servlet.context-parameters.suppressSmap=true" -cp "$probeOut;$m4\target\classes;$m4\target\campus-loop\WEB-INF\lib\*" FoundationSmoke 2>&1 |
    Tee-Object -FilePath $probeLog -Append
$code = $LASTEXITCODE
"exit=$code at $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')" | Set-Content -LiteralPath $exitFile -Encoding UTF8

# 退出后立即抓 InnoDB 状态（死锁段仅在新死锁时覆盖，探针退出后无新事务，可保留最近一次现场）
"SHOW ENGINE INNODB STATUS\G" | & $mysql -u root --raw --default-character-set=utf8mb4 2>&1 |
    ForEach-Object { $_ -replace '\\n', "`n" } | Set-Content -LiteralPath $deadlockLog -Encoding UTF8

"===== FoundationSmoke exit=$code ; probeLog=$probeLog ; deadlockLog=$deadlockLog ====="

