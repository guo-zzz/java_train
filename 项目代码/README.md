# 校园闲置互助流转平台工程说明

单 Maven 模块，当前版本 `1.1.1`，交付物为 `target/campus-loop.war`。根包 `edu.csu.campusloop`。健康检查通过 Controller、Service 和 MyBatis Mapper XML 对 `campus_loop` 执行 `SELECT 1`。首页提供物品检索、热门与推荐入口。

**V1.1.1 集成版**　[项目说明书](../3%20项目说明文档/docs/04-实现/04-01_校园闲置互助流转平台项目说明书_V1.1.1.md) · [接口索引](../3%20项目说明文档/docs/04-实现/04-04_业务模块与接口索引_V1.1.1.md) · [本轮验收](../3%20项目说明文档/docs/04-实现/04-07_集成验收记录_V1.1.1.md) · [发布说明](../3%20项目说明文档/docs/04-实现/04-08_版本发布说明_V1.1.1.md)

下方成员记录对应历史基线。正式初始化和部署请以新版说明书为准。

## 构建版本

[构建清单](BUILD-MANIFEST.md)列出直接依赖、Boot BOM 管理项、传递依赖的实际版本，以及打包和验证命令。

## 启动

交付包中已附可执行 WAR。从本目录运行预构建版本时，按说明书设置环境变量，执行 `java -jar campus-loop.war`。下方 `target/campus-loop.war` 是从源码重新构建后的路径。

### 本地演示（12 月 18 日修订）

在 IDEA 运行配置指定 `SPRING_PROFILES_ACTIVE=dev`，并设置下方数据库和存储环境变量。请使用独立演示库。开发环境默认启用调度，使用 `data.sql` 对应的两个社团接收策略。设置 `CAMPUS_LOOP_JOBS_ENABLED=false` 可显式暂停。正式部署继续使用外置的生产配置。

1. 演示库按顺序执行 `schema.sql`、`data.sql`，不初始化任何用户。在同一 MySQL 会话给 `@demo_bcrypt` 赋值为临时口令的 BCrypt 摘要，再执行 `SOURCE src/main/resources/sql/demo.sql`。已有用户时脚本跳过，请勿清空现有数据库。可在打包后运行 `java -cp "target/campus-loop/WEB-INF/lib/*" verification/DemoDigest.java` 交互生成摘要。
2. 学生使用 `demo_a`、`demo_b`、`demo_c`，管理员使用 `demo_admin`，社团使用 `demo_club`。学生 A 打开物品 204 可咨询其他学生或发起交易，自己的物品 201 可申请快捐。查看七天前的五笔历史样本时请选择覆盖该日的统计区间。
3. 通知默认每 30 秒投递。每日 00:10 汇总前两天，不会立即更新当天看板。接收范围与数据库不匹配时快捐仍会被拒绝，需核对社团编号、范围摘要和分类。凭证出具仍需配置签名密钥和中文字体。
4. 在全新演示库上可用 `node verification/IntegrationRepairSmoke.cjs` 复测。按 `verification/DemoSmoke.cjs` 设置 Playwright、浏览器路径、本机测试 URL 和临时口令。该脚本会改变演示数据。

### 启动步骤

1. 启动 MySQL 8.4 和 Redis 7.4。按下节初始化 `campus_loop`，为应用创建专用数据库账户并授权访问该库。
2. 在项目根目录用 PowerShell 设置环境变量。下例使用开发环境和本机默认依赖端口。

```powershell
$env:SPRING_PROFILES_ACTIVE = 'dev'
$env:DB_USER = Read-Host 'MySQL 应用账户'
$env:DB_PASSWORD = Read-Host 'MySQL 应用口令' -MaskInput
# Redis 启用认证时设置
# $env:REDIS_PASSWORD = Read-Host 'Redis 口令' -MaskInput

$env:CAMPUS_LOOP_STORAGE_ROOT = 'D:/campus-loop-data'
foreach ($directory in 'upload', 'certificate', 'backup') {
    New-Item -ItemType Directory -Path (Join-Path $env:CAMPUS_LOOP_STORAGE_ROOT $directory) -Force
}

mvn clean package
java -jar target/campus-loop.war
```

3. 访问 `http://127.0.0.1:8080/` 验证 JSP，访问 `/css/app.css` 验证静态资源，再访问 `/api/health` 验证数据库连接。用 `redis-cli PING` 独立检查 Redis，启用认证时通过 `REDISCLI_AUTH` 传入口令。

## 数据库初始化

在项目根目录用 MySQL 管理员依次执行两个脚本。两个脚本可以重跑，首次成功导入的字典、分类、课程、社团和模板由后续业务维护。

```powershell
$OutputEncoding = [Text.UTF8Encoding]::new($false)
Get-Content -Raw -Encoding UTF8 src/main/resources/sql/schema.sql,src/main/resources/sql/data.sql |
    mysql --default-character-set=utf8mb4 -u root -p
```

部署时用 Spring Security 的 `BCryptPasswordEncoder` 生成摘要。在受控目录准备单独的 SQL 配置文件，用下列会话变量传入摘要，再与 `data.sql` 一起送给同一个 MySQL 客户端连接。每个账号只在首次配置时创建。

| MySQL 会话变量 | 平台账号 | 使用环境 |
| --- | --- | --- |
| `@campus_loop_admin_bcrypt` | `admin` | 部署管理员账号时 |
| `@campus_loop_demo_student_bcrypt` | `demo_student` | 演示环境 |
| `@campus_loop_demo_club_bcrypt` | `demo_club`，归属绿色循环社 | 演示环境 |

部署配置文件使用 `SET @campus_loop_admin_bcrypt = '<部署生成的 BCrypt 摘要>';` 的形式。演示环境另行配置所需的演示账号摘要。

```powershell
Get-Content -Raw -Encoding UTF8 'D:/部署配置/account-seeds.sql',src/main/resources/sql/data.sql |
    mysql --default-character-set=utf8mb4 -u root -p
```

`campus_loop.schema_version` 记录成功执行的迁移，版本对应[构建清单](BUILD-MANIFEST.md#数据库迁移)。

## 外置配置

- `DB_HOST`、`DB_PORT`、`REDIS_HOST`、`REDIS_PORT` 默认分别为 `127.0.0.1`、`3306`、`127.0.0.1`、`6379`。应用账户和密码由环境传入。
- 上传、凭证、备份目录默认取 `CAMPUS_LOOP_STORAGE_ROOT` 下的 `upload`、`certificate`、`backup`，也可用 `CAMPUS_LOOP_UPLOAD_DIR`、`CAMPUS_LOOP_CERTIFICATE_DIR`、`CAMPUS_LOOP_BACKUP_DIR` 分别指定。启动前创建绝对路径并授权应用账号写入。应用通过创建和删除临时文件验证写入权限。
- 默认 profile 为 `prod`，输出控制台与滚动文件日志。可通过 `CAMPUS_LOOP_LOG_FILE` 指定文件。 `dev` 和 `test` 默认绑定本机回环地址并输出控制台日志，`test` 默认分配临时端口。
- 将 `config/application-prod.example.yml` 复制为项目运行目录下的 `config/application-prod.yml`，按实际环境调整路径。也可通过 `--spring.config.additional-location=file:/path/to/config/` 指向独立的配置目录。应用以运行账户权限读取配置并访问日志及受控目录。

## 公共接口与定时任务

普通 JSON 的业务结果位于单层 `Result` 中。首页与登录页下发会话令牌，所有写请求通过 `X-CSRF-Token` 请求头传入，登录后重新读取页面令牌。通知写接口、认证复核提交及订单核销按契约携带 `Idempotency-Key`。

### 注册和认证

登录页可发送校园邮箱验证码并注册学生账号。部署时通过 `SPRING_MAIL_HOST`、`SPRING_MAIL_PORT`、`SPRING_MAIL_USERNAME`、`SPRING_MAIL_PASSWORD` 及对应的 Spring Mail TLS 配置接入 SMTP。`CAMPUS_LOOP_MAIL_FROM` 默认使用 SMTP 用户名。`CAMPUS_LOOP_EMAIL_DOMAINS` 接收逗号分隔的完整邮箱域名，默认为 `csu.edu.cn`。[中南大学电子邮件系统帮助文档](https://mail.csu.edu.cn/coremail/help/index_zh_CN.jsp)

个人中心可查看认证状态和提交人工复核。复核提交保存本人姓名、学号和待复核状态。申请理由参与校验和幂等校验，现有用户表没有理由原文的存储字段。F12 停用账号的事务提交后调用 `SessionManager.invalidateUser(userId)`，立即销毁本实例中该账号的会话。受保护请求还会重新读取 MySQL 的账号状态和认证状态。

设为 HTTPS 部署时，将 `SESSION_COOKIE_SECURE` 设为 `true`。启用调度时将 `CAMPUS_LOOP_JOBS_ENABLED` 设为 `true`，支持按任务覆盖 `campus-loop.jobs.*-cron`，值 `-` 暂停该项。任务按上海时区运行，每轮扫描上限由 `CAMPUS_LOOP_JOB_BATCH_SIZE` 配置，默认 100，最大 500。统计任务每日重算前两天，也可按指定日期重新聚合。

直接快捐与离校到期转捐共用社团接收范围策略：由社团确认范围后，在外置配置的 `campus-loop.jobs.departure-scopes.<clubId>` 录入 `scope-sha256`（当前 `club.accept_scope` 文本的 UTF-8 SHA-256）和 `category-ids`（允许的分类 ID，允许根分类时包含其有效子分类）。`config/application-prod.example.yml` 已给出两个初始社团的示例值与范围说明。直接申请范围不符或缺少/过期配置返回 2025 且不占用物品；离校到期时仍符合其他条件的已授权物品会标为不符合自动转捐条件并提醒捐赠人。

离校清单支持逐件指定接收社团，`departure_item.club_id` 为空时回退到清单的 `club_id`。V001/V002 存量库需先执行 V003 迁移。快捐申请、审核、收货和撤销按契约携带 `Idempotency-Key`；审核通过只推进到待收货，实际收货入库后才分配凭证号并进入异步出证。

### 成员4交付：快捐、活动、统计与评价防刷

- **快捐（F05）**：`GET /pages/donation` 为学生、社团、管理员提供同一申请页，按角色呈现申请、审核、拒收、收货入库、撤销与凭证下载。申请必须为本人可流转物品且符合社团接收范围，写接口幂等；拒收/撤销只释放本申请对物品的条件占用。实际收货登记 `received_by/received_at/warehouse_ref/certificate_no/certificate_token_hash`，PDF 失败置重试态并按原凭证号重试；下载鉴权，公开验真只返回 `valid` 与 `certificateNo`。台账导出仅管理员或本社团，可直接用审计和数据库逐行核对。
- **换物集市与活动（F15）**：`GET /pages/modules/activity` 公开浏览活动列表/详情；管理员或所属社团可发布、编辑、结束；已认证学生报名并可关联本人一件在售无锁物品。API-058/059/060/061/081/082 全部可用；报名在事务内锁定活动行并用 `joined_count < quota` 条件更新裁决最后名额，`uk_activity_user` 兜底，重复报名 2015、满额 2014，Redis 不参与裁决。结束后 `participantCount` 为有效报名人数，`completeCount` 只统计关联物品经普通/寄售订单或三人组完成核销复核的真实成交，不把报名或仅捐赠入库算作成交。`campus-loop.jobs.activity-cron` 每小时自动结束已到期活动，可配置为 `-` 暂停。
- **统计看板（F11）**：`/pages/dashboard` 使用 `/api/admin/stats/overview`、`trend`、`funnel`、`export` 展示 10 项指标、发布/完成趋势、分类与模式占比、四阶段转化漏斗和异常数据空态。口径：求物响应率=有效响应需求数/有效发布需求数；首次响应时长为 `response_seconds_sum/responded_count` 的平均秒数；预约完成率=预约后完成数/有效预约数；核销率=已完成流转数/(已完成流转数+确认违约数)；分母为 0 全部返回 `null`。趋势的分类/模式返回发布计数，前端计算占比；漏斗为同创建日期 cohort 的普通订单“发起流转→确认接单→进入面交→完成核销”。日表按上海日期重算两次计数一致，统计任务使用 READ_COMMITTED 避免 `INSERT…SELECT` 共享锁阻塞业务写入。
- **市场价参考（E08）与异常排除（API-120）**：`GET /api/market/price?specKey=…&courseId=…&categoryId=…` 只采最近 180 天、同规格、已完成、正金额、未排除的寄售成交；少于 5 笔 `insufficient=true` 且价格/区间/时间全为 `null`，5 笔起返回均价、最低—最高区间、样本量与成交时间。结果按参数摘要缓存 10 分钟，Redis 不可用自动查 MySQL。`POST /api/admin/market/exclude` 由管理员标记异常单、记录理由与关键审计，同一事务按最新库值重算并返回；提交后失效所有可能包含该成交的缓存键。物品详情页展示同规格市场价参考。
- **逐件离校授权（E03）**：`/pages/modules/departure` 每件物品可独立勾选“授权到期转捐”并选择接收社团，同时兼容旧版 `itemIds[] + authorized + clubId` 单值请求与 V003 迁移前按清单回退的旧数据。关闭清单会脱敏记录原因，释放未生成申请的明细占用，到期后不再转捐；拒收通知捐赠人本人并提示另行处理。
- **评价与好评防刷（规则02）**：`POST /api/review/submit`（API-025）和 `GET /api/review/list`（API-026）补齐普通单/三人组履约评价。评价人、被评价方和三人组供给方均由服务端推导；`review` 与积分流水保存于同一事务，`credit:review:{reviewId}` 唯一。同一评价人→同一被评价人跨单统算，4—5 星距上次实际加分不足 168 小时仍保存但不加分，满 168 小时可再记 +3；未加分评价不产生流水、不重置窗口，反方向独立。好评提交时按用户 id 升序锁定参与双方 user 行后再插入评价与串行判窗，避免外键共享锁升级死锁。

普通请求幂等记录保存 24 小时。核销首次成功快照使用内部 `API-034:verified` 标识，按订单号和参与者复用，保留至订单归档。

### 上传与文件下载

物品发布和编辑分别使用 `POST /api/item/publish` 和 `POST /api/item/update`。multipart 的 `images` 表单字段可重复提交，编辑时通过 `keepImageIds` 指定保留的图片。保留图按提交顺序排列，后接新增图。单张上限 2 MB，合计 1—5 张，位置 0 用作封面。请求需要会话令牌和幂等键。

物品图片保存于 `upload/item/{yyyyMM}/`，头像复用校验和存储组件。将受控上传目录放在应用和静态资源目录之外，并禁用该目录中的执行权限。编辑替换和逻辑删除都会保留历史文件，孤立文件按归档策略处理。

凭证 PDF、核销二维码 PNG 和统计、日志、捐赠台账 XLSX 的客户端应先检查 `Content-Type`。文件生成成功后按对应媒体类型读取，收到 `application/json` 时按 `Result` 处理。

- 二维码及凭证验真使用部署提供的 `CAMPUS_LOOP_FILE_SIGNING_KEY`，值为至少 32 随机字节的 Base64 编码。同一部署的实例共用密钥，升级和重启时保留该值。
- 凭证生成读取 `CAMPUS_LOOP_PDF_FONT` 指向的可嵌入中文 TrueType 字体。启用调度后，凭证任务按 `campus-loop.jobs.certificate-cron` 处理已提交的入库记录，文件放在 `certificate/{yyyyMM}/`。
- Excel 生成结束后从 `backup/export/{yyyyMMdd}/` 返回文件。下载前校验管理员权限或接收社团归属。


### 验收探针

[FoundationSmoke.java](verification/FoundationSmoke.java) 使用内嵌 Tomcat 和真实 MySQL 验证公共流程。先用两份 SQL 初始化一份 `campus_loop_qa_<十六进制后缀>` 验收库，并准备带 `upload`、`certificate`、`backup` 子目录的临时目录。通过环境变量传入 `CAMPUS_QA_JDBC_URL`、`CAMPUS_QA_DB_USER`、`CAMPUS_QA_DB_PASSWORD` 、`CAMPUS_QA_STORAGE` 和指向中文字体的 `CAMPUS_QA_PDF_FONT`。验收账号需能创建和移除测试用触发器。探针会写入测试数据，验收结束后清理该临时库。

```powershell
$probeClasses = [IO.Directory]::CreateTempSubdirectory('campus-loop-probe-').FullName
$appClasses = 'target/classes;target/campus-loop/WEB-INF/lib/*'
javac -encoding UTF-8 -classpath $appClasses -d $probeClasses verification/FoundationSmoke.java
java --class-path "$probeClasses;$appClasses" FoundationSmoke
```

## API-003 健康检查

`GET /api/health` 公开访问，统一返回 HTTP 200 和 `Result{code,msg,data}`。

```json
{"code":0,"msg":"操作成功","data":{"status":"UP"}}
```

```json
{"code":3002,"msg":"依赖服务暂不可用，请稍后重试","data":{"status":"DOWN"}}
```

数据库不可用时按详细设计第十一章返回 `3002`。监控按 `code` 和 `data.status` 判断。Redis 单独检查。

工程骨架已通过内嵌 Tomcat 冒烟验证。外置容器兼容性待单独实测。

### JSP 浏览器验收

构建 WAR 后从首页进入物品广场、发布闲置、消息和个人中心。管理员通过个人中心菜单进入数据看板，社团账号通过同一菜单进入捐赠台账。Bootstrap 5.3.8 和 ECharts 6.0.0 随 WAR 提供，可离线加载。成员4交付的“闲置快捐”页面、校园活动页面、逐件离校清单、数据看板（总览/趋势/分类与模式占比/漏斗）、物品详情市场价参考已接通真实接口；求物、匿名会话、三人换物入口仍为原通用页面骨架（非成员4范围）。

[UiSmoke.cjs](verification/UiSmoke.cjs) 对打包后的 WAR 运行真实浏览器验收。使用新建的验收库执行 schema.sql 和 data.sql，再在同一 MySQL 连接设置部署生成的 `@qa_bcrypt` 并执行 [ui-fixtures.sql](verification/ui-fixtures.sql)。把 `src/main/resources/static/media/books.jpg` 复制到临时上传根的 `item/202612/123456789012345678901234567890ab.jpg`。

运行 `node verification/UiSmoke.cjs`，通过环境提供 `CAMPUS_UI_QA_URL`（含部署上下文路径）、`CAMPUS_UI_QA_PASSWORD`、`CAMPUS_UI_QA_OUTPUT`、`CAMPUS_UI_QA_BROWSER` 和 `CAMPUS_UI_QA_BROWSER_EXE`。Playwright 可以通过 `PLAYWRIGHT_MODULE` 指向本机安装目录。分别指向 Chrome 和 Edge 可复用同一验收库。脚本操作验收消息状态和生成临时 Excel。

[成员4完整验收记录](https://github.com/guo-zzz/java_train/blob/c904223712595861a57d45e828560436eed2e990/verification/m4-acceptance.log) · [成员4 JSP 冒烟](https://github.com/guo-zzz/java_train/blob/c904223712595861a57d45e828560436eed2e990/verification/m4-ui-smoke.log) · [验收脚本使用说明](https://github.com/guo-zzz/java_train/blob/c904223712595861a57d45e828560436eed2e990/docs/04-%E5%AE%9E%E7%8E%B0/04-07_%E6%88%90%E5%91%984%E8%81%94%E8%B0%83%E4%B8%8E%E4%BA%A4%E6%8E%A5%E8%AE%B0%E5%BD%95_V1.0.md) · [历史基线验收](https://github.com/guo-zzz/java_train/blob/c904223712595861a57d45e828560436eed2e990/verification/acceptance.log)

成员4验收脚本 [Member4Acceptance.py](verification/Member4Acceptance.py) 在隔离 MySQL 与可运行 WAR 上执行 **519 项断言全部通过**，覆盖 4.1—4.5、规则02和并发边界；[成员4 JSP 冒烟记录](https://github.com/guo-zzz/java_train/blob/c904223712595861a57d45e828560436eed2e990/verification/m4-ui-smoke.log)通过真实 HTTP 会话确认角色页面、静态脚本、样式与 ECharts 均 HTTP 200。环境、口径、未覆盖项与复跑方法见 [联调与交接记录](https://github.com/guo-zzz/java_train/blob/c904223712595861a57d45e828560436eed2e990/docs/04-%E5%AE%9E%E7%8E%B0/04-07_%E6%88%90%E5%91%984%E8%81%94%E8%B0%83%E4%B8%8E%E4%BA%A4%E6%8E%A5%E8%AE%B0%E5%BD%95_V1.0.md)。

## 技术参考

- [Spring Boot JSP 支持](https://docs.spring.io/spring-boot/4.1/reference/web/servlet.html#web.servlet.embedded-container.jsp-limitations)
- [MyBatis Spring Boot Starter 4.1.0 构建坐标](https://central.sonatype.com/artifact/org.mybatis.spring.boot/mybatis-spring-boot-starter/4.1.0)
