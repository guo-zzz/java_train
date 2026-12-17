# 成员5 5.2 FoundationSmoke 一键复跑脚本（本机 QA 隔离环境）
# 用途：在【正常用户 PowerShell 终端】或【计划任务】中运行，规避 Doubao 工具宿主
#       派生 java 子进程在 C:\Users\...\Temp 建 tomcat 目录被 AccessDenied、
#       D 盘 Jasper rename 失败的进程树限制。
# 特性：每次先 DROP/CREATE 干净 QA 库 campus_loop_qa_20261216（不碰业务库 campus_loop），
#       再用默认 java.io.tmpdir（与已验证正常的 8080 实例一致）跑官方 FoundationSmoke，
#       全程日志落到 docs/04-实现/证据/。
# 用法（在项目目录或任意目录）：
#   powershell -NoProfile -ExecutionPolicy Bypass -File D:\deepseek\env\tmp\run-foundation-qa.ps1
$ErrorActionPreference = 'Continue'
$env:JAVA_HOME = 'C:\deepseek workspace\环境\jdk\jdk-25.0.5.1+2'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$mysql   = 'C:\deepseek workspace\env\mysql\mysql-8.4.13-winx64\bin\mysql.exe'
$db      = 'campus_loop_qa_20261216'
$sqldir  = "D:\deepseek\env\tmp\qa-sql\$db"
$repo    = 'D:\deepseek\java_train_git'
$evd     = "$repo\docs\04-实现\证据"
$probeLog   = "$evd\5.2-FoundationSmoke-20261216.log"
$rebuildLog = "$evd\5.2-QA库重建与幂等导入-20261216.log"
$env:MYSQL_PWD = ''
$OutputEncoding = [System.Text.UTF8Encoding]::new()
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new()
New-Item -ItemType Directory -Force -Path $evd | Out-Null
Start-Transcript -Path 'D:\deepseek\env\tmp\task-run.log' -Force | Out-Null
Set-Location $repo

Write-Host "== [1/2] rebuild isolated QA database: $db =="
Add-Content -Path $rebuildLog -Value "`n===== run-foundation-qa.ps1 rebuild $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss') =====" -Encoding UTF8
"DROP DATABASE IF EXISTS ``$db``; CREATE DATABASE ``$db`` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;" | & $mysql -u root 2>&1 | Tee-Object -FilePath $rebuildLog -Append
Get-Content -Raw -Encoding UTF8 "$sqldir\schema.sql" | & $mysql -u root --default-character-set=utf8mb4 $db 2>&1 | Tee-Object -FilePath $rebuildLog -Append
Get-Content -Raw -Encoding UTF8 "$sqldir\data.sql"   | & $mysql -u root --default-character-set=utf8mb4 $db 2>&1 | Tee-Object -FilePath $rebuildLog -Append
"SELECT COUNT(*) AS users FROM user; SELECT COUNT(*) AS tpl FROM item_template; SELECT COUNT(*) AS clubs FROM club;" | & $mysql -u root --default-character-set=utf8mb4 -t $db 2>&1 | Tee-Object -FilePath $rebuildLog -Append

Write-Host "== clean QA storage (avoid cross-run file residue) =="
$storage = "D:\deepseek\env\tmp\qa-storage\$db"
New-Item -ItemType Directory -Force -Path $storage | Out-Null
foreach ($sub in 'upload','certificate','backup') {
    $p = Join-Path $storage $sub
    if (Test-Path -LiteralPath $p) {
        Get-ChildItem -LiteralPath $p -Force -ErrorAction SilentlyContinue | Remove-Item -Recurse -Force -ErrorAction SilentlyContinue
    } else {
        New-Item -ItemType Directory -Force -Path $p | Out-Null
    }
}
Write-Host "storage cleaned: $storage"

Write-Host "== [2/2] run FoundationSmoke (D java.io.tmpdir + web.xml suppressSmap) =="
$env:CAMPUS_QA_JDBC_URL = "jdbc:mysql://127.0.0.1:3306/${db}?characterEncoding=UTF-8&connectionCollation=utf8mb4_0900_ai_ci&connectionTimeZone=Asia/Shanghai"
$env:CAMPUS_QA_DB_USER = 'root'
$env:CAMPUS_QA_DB_PASSWORD = ''
Write-Host ("[diag] JDBC URL = " + $env:CAMPUS_QA_JDBC_URL)
Write-Host ("[diag] DB_USER = " + $env:CAMPUS_QA_DB_USER + " ; PASSWORD length = " + $env:CAMPUS_QA_DB_PASSWORD.Length)
$env:CAMPUS_QA_STORAGE = "D:\deepseek\env\tmp\qa-storage\$db"
$env:CAMPUS_QA_PDF_FONT = 'C:\Windows\Fonts\NotoSansSC-VF.ttf'
& java "-Djava.io.tmpdir=D:\deepseek\env\tmp\java-tmp" -cp "D:\deepseek\env\tmp\probe-classes;target/classes;target/campus-loop/WEB-INF/lib/*" FoundationSmoke 2>&1 | Tee-Object -FilePath $probeLog
$code = $LASTEXITCODE
Write-Host "== FoundationSmoke exit=$code ; log=$probeLog =="
Stop-Transcript | Out-Null
exit $code
