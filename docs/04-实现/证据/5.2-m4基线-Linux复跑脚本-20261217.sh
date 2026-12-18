#!/usr/bin/env bash
# 成员5 m4 集成基线 FoundationSmoke Linux 隔离复跑脚本（2026-12-17，云主机 vm/Ubuntu22.04）
# 基线：origin/feature/m4-donation-integration @ e7d8248（干净 clone，不携带 Windows 本地 QA 适配）
# 用途：在独立 QA 库 campus_loop_qa_20261217 上跑官方 FoundationSmoke：
#   1) 定性 R-09（Linux unlink 语义下 fileFlows:307 staging 删除是否正常）；
#   2) 若越过 fileFlows，进入 concurrentApprovals 观察 D-06 死锁。
# 纪律：不碰任何业务库；不改 m4 业务码、不向 m4 提交；QA 库独立；root 仅本机 socket/ TCP。
set -u
export JAVA_HOME=/home/user/qa/tools/jdk-25.0.5.1+2
export PATH="$JAVA_HOME/bin:/home/user/qa/tools/apache-maven-3.10.3/bin:$PATH"
export MAVEN_OPTS="-Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts -Djavax.net.ssl.trustStoreType=JKS -Djavax.net.ssl.trustStorePassword=changeit"

M4=/home/user/qa/java_train_m4_linux
PROBE=/home/user/qa/probe-classes
CP=$(cat /home/user/qa/cp-runtime.txt)
DB=campus_loop_qa_20261217
STORAGE=/home/user/qa/storage/$DB
LOGDIR=/home/user/qa/logs
export CAMPUS_QA_DB_USER="${CAMPUS_QA_DB_USER:-qa}"
export CAMPUS_QA_DB_PASSWORD="${CAMPUS_QA_DB_PASSWORD:-[QA_PASSWORD_REDACTED]}"
mkdir -p "$LOGDIR" "$STORAGE"/upload "$STORAGE"/certificate "$STORAGE"/backup
# 每次运行前重建 QA 库并重新导入 schema/data（探针会插入 qa_alice/qa_bob 并建触发器，异常退出会残留；Windows 同纪律）
echo "[reset] DROP/CREATE $DB and re-import schema/data ..."
sudo mysql -uroot -e "DROP DATABASE IF EXISTS \`$DB\`; CREATE DATABASE \`$DB\` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci; GRANT ALL PRIVILEGES ON \`$DB\`.* TO 'qa'@'127.0.0.1'; GRANT ALL PRIVILEGES ON \`$DB\`.* TO 'qa'@'localhost'; FLUSH PRIVILEGES;"
mysql -h127.0.0.1 -uqa -p"$CAMPUS_QA_DB_PASSWORD" --default-character-set=utf8mb4 "$DB" < /home/user/qa/db/schema_qa.sql 2>/home/user/qa/db/import-schema.err
mysql -h127.0.0.1 -uqa -p"$CAMPUS_QA_DB_PASSWORD" --default-character-set=utf8mb4 "$DB" < /home/user/qa/db/data_qa.sql 2>/home/user/qa/db/import-data.err
echo "[reset] schema/data imported; tables=$(mysql -h127.0.0.1 -uqa -p"$CAMPUS_QA_DB_PASSWORD" -N -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$DB';" 2>/dev/null)"

# 每次清空 storage 内容但保留 upload/certificate/backup 三个目录本身（StorageDirectoryCheck 要求目录已存在）
for sub in upload certificate backup; do
  mkdir -p "$STORAGE/$sub"
  find "$STORAGE/$sub" -mindepth 1 -maxdepth 1 -exec rm -rf {} + 2>/dev/null || true
done

# 探针入口强制：库名 campus_loop_qa_[0-9a-f]+；JDBC 必须 127.0.0.1
export CAMPUS_QA_JDBC_URL="jdbc:mysql://127.0.0.1:3306/${DB}?characterEncoding=UTF-8&connectionCollation=utf8mb4_0900_ai_ci&connectionTimeZone=Asia/Shanghai"
export CAMPUS_QA_STORAGE="$STORAGE"
# 优先 Noto CJK 常规字体；若为 .ttc 则回退下载的 .ttf
if [ -f /home/user/qa/fonts/NotoSansSC-VF.ttf ]; then
  export CAMPUS_QA_PDF_FONT=/home/user/qa/fonts/NotoSansSC-VF.ttf
else
  export CAMPUS_QA_PDF_FONT=/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc
fi

RUN_TAG="${1:-run1}"
PROBE_LOG="$LOGDIR/m4-Linux-FoundationSmoke-${RUN_TAG}-20261217.log"
DEADLOCK_LOG="$LOGDIR/m4-Linux-InnoDB-${RUN_TAG}-20261217.log"
EXIT_FILE="$LOGDIR/foundation-exit-${RUN_TAG}.txt"

cd "$M4"
{
  echo "===== FoundationSmoke on m4 e7d8248 / $DB / $(date '+%Y-%m-%d %H:%M:%S') ====="
  echo "[diag] host=$(hostname) os=$(. /etc/os-release; echo $PRETTY_NAME) kernel=$(uname -r)"
  echo "[diag] java=$($JAVA_HOME/bin/java -version 2>&1 | head -1)"
  echo "[diag] JDBC URL = $CAMPUS_QA_JDBC_URL"
  echo "[diag] DB_USER = $CAMPUS_QA_DB_USER ; PASSWORD length = ${#CAMPUS_QA_DB_PASSWORD}"
  echo "[diag] storage = $STORAGE"
  echo "[diag] pdfFont = $CAMPUS_QA_PDF_FONT (exists=$([ -f "$CAMPUS_QA_PDF_FONT" ] && echo yes || echo no))"
  echo "[diag] storage before run:"; find "$STORAGE" -type f | sort
} | tee "$PROBE_LOG"

# 探针 classpath：探针类 + 主源 classes + Maven 依赖（Linux 用 : 分隔）
java -Djava.io.tmpdir=/home/user/qa/tmp -cp "$PROBE:$M4/target/classes:$CP" FoundationSmoke 2>&1 | tee -a "$PROBE_LOG"
CODE=${PIPESTATUS[0]}
echo "exit=$CODE at $(date '+%Y-%m-%d %H:%M:%S')" | tee "$EXIT_FILE"

# 退出后立即抓 InnoDB 状态（死锁段仅在新死锁时覆盖；探针退出后无新事务，保留最近一次现场）
mysql -h127.0.0.1 -u"$CAMPUS_QA_DB_USER" -p"$CAMPUS_QA_DB_PASSWORD" --raw --default-character-set=utf8mb4 -e "SHOW ENGINE INNODB STATUS\G" 2>/dev/null | sed 's/\\n/\n/g' > "$DEADLOCK_LOG" || true
echo "===== FoundationSmoke exit=$CODE ; probeLog=$PROBE_LOG ; deadlockLog=$DEADLOCK_LOG ====="
echo "===== storage after run (staging residual) ====="
find "$STORAGE" -type f | sort | tee -a "$PROBE_LOG"
exit $CODE
