# 校园闲置互助流转平台构建清单

设计基线为 Java 25、Spring Boot 4.1.1、MySQL 8.4、Redis 7.4。单 Maven 模块，交付版本 `1.1.1`，产物为 `target/campus-loop.war`，主验收使用内嵌 Tomcat。版本依据为详细设计第二章和第十一章。成员4补丁不新增第三方依赖；`pom.xml` 的版本由基线 `0.1.0-SNAPSHOT` 发布为 `1.1.0`。

## 直接依赖

`spring-boot-starter-parent:4.1.1` 继承 Spring Boot 依赖 BOM。表内「Boot BOM」项在 POM 中省略版本，由 BOM 统一解析。「POM」项由项目显式锁定。

| 用途 | Maven 坐标 | Scope | 解析版本 | 版本来源 |
| --- | --- | --- | --- | --- |
| Web MVC | `org.springframework.boot:spring-boot-starter-webmvc` | compile | 4.1.1 | Boot BOM |
| Bean Validation | `org.springframework.boot:spring-boot-starter-validation` | compile | 4.1.1 | Boot BOM |
| AOP | `org.springframework.boot:spring-boot-starter-aspectj` | compile | 4.1.1 | Boot BOM |
| JDBC 与事务 | `org.springframework.boot:spring-boot-starter-jdbc` | compile | 4.1.1 | Boot BOM |
| Redis | `org.springframework.boot:spring-boot-starter-data-redis` | compile | 4.1.1 | Boot BOM |
| 邮件 | `org.springframework.boot:spring-boot-starter-mail` | compile | 4.1.1 | Boot BOM |
| 测试 | `org.springframework.boot:spring-boot-starter-test` | test | 4.1.1 | Boot BOM |
| JSP 编译和 JSP API | `org.apache.tomcat.embed:tomcat-embed-jasper` | compile | 11.0.24 | Boot BOM |
| JSTL API | `jakarta.servlet.jsp.jstl:jakarta.servlet.jsp.jstl-api` | compile | 3.0.2 | Boot BOM |
| JSTL 实现 | `org.glassfish.web:jakarta.servlet.jsp.jstl` | runtime | 3.0.1 | Boot BOM |
| MyBatis | `org.mybatis.spring.boot:mybatis-spring-boot-starter` | compile | 4.1.0 | POM |
| MySQL 驱动 | `com.mysql:mysql-connector-j` | runtime | 9.7.0 | Boot BOM |
| BCrypt | `org.springframework.security:spring-security-crypto` | compile | 7.1.1 | Boot BOM |
| WebP 解码 | `com.twelvemonkeys.imageio:imageio-webp` | runtime | 3.15.3 | POM |
| PDF 与中文字体嵌入 | `org.apache.pdfbox:pdfbox` | compile | 3.0.8 | POM |
| Excel XLSX | `org.apache.poi:poi-ooxml` | compile | 6.0.0 | POM |
| 二维码 | `com.google.zxing:core` | compile | 3.5.4 | POM |

Jakarta JSP 4.0 API 随 Jasper 提供。Servlet 6.1 与 EL 6.0 由内嵌 Tomcat 提供，POM 排除了 JSTL API 传递引入的独立 Servlet 和 EL API。验收首页使用 `jakarta.tags.core` 的 `c:out` 实际编译和渲染。[Tomcat 11 技术规范](https://tomcat.apache.org/tomcat-11.0-doc/)

MyBatis Starter 4.1.0 和内核 3.5.19 分属不同版本体系。Starter 负责 Spring Boot 自动配置及集成，Mapper 继续采用接口与 XML。[MyBatis Starter 4.1.0 坐标](https://central.sonatype.com/artifact/org.mybatis.spring.boot/mybatis-spring-boot-starter/4.1.0)

## 主要传递依赖

| 来源 | 实际解析版本 | 版本来源 |
| --- | --- | --- |
| Web MVC | Spring Framework 7.0.9，Jackson Core / Databind 3.1.5，Jackson Annotations 2.21 | Boot BOM |
| Web MVC 与 Jasper | Tomcat Embed Core / EL / WebSocket 11.0.24，Jasper JSP 编译器 ECJ 3.45.0 | Tomcat 由 Boot BOM 管理，ECJ 随 Jasper 引入 |
| Validation | Hibernate Validator 9.1.3.Final，Jakarta Validation API 3.1.1 | Boot BOM |
| AOP | Spring AOP 7.0.9，AspectJ Weaver 1.9.25.1 | Boot BOM |
| JDBC | Spring JDBC / Tx 7.0.9，HikariCP 7.0.2 | Boot BOM |
| Redis | Spring Data Redis 4.1.1，Lettuce 7.5.2.RELEASE，Netty 4.2.17.Final | Boot BOM |
| 邮件 | Jakarta Mail API 2.1.5，Angus Mail 2.0.5 | Boot BOM |
| MyBatis Starter | MyBatis AutoConfigure 4.1.0，MyBatis-Spring 4.1.0，MyBatis Core 3.5.19 | Starter 自身的传递依赖 |
| PDFBox | FontBox 3.0.8，PDFBox IO 3.0.8 | PDFBox 自身的传递依赖 |
| POI | POI / OOXML Lite 6.0.0，XMLBeans 5.4.1，Commons Compress 1.28.0，Commons IO 2.22.0 | POI 自身的传递依赖 |
| 测试 | JUnit Jupiter 6.0.3，Mockito 5.23.0，AssertJ 3.27.7 | Boot BOM，test scope |

POI 6.0.0 的上游 POM 声明 Commons Codec 1.23.0 和 Log4j API 2.26.1。项目由 Boot BOM 统一解析为 1.21.0 和 2.25.5，基础 XLSX 写入与读回已实测。全部解析路径与 scope 见 Maven 生成的 [依赖树](verification/dependency-tree.txt)。[POI 6.0.0 发布记录](https://poi.apache.org/changes)

## 数据库迁移

| 版本 | 脚本 | 内容 |
| --- | --- | --- |
| `V001` | `src/main/resources/sql/schema.sql` | 建立 `campus_loop`、34 张业务表的 419 个字段及约束，并创建独立迁移表 `schema_version` |
| `V002` | `src/main/resources/sql/data.sql` | 事务内初始化基础字典、分类、课程、社团和发布模板，按部署配置创建缺失账号；用 `CONVERT(... USING utf8mb4)` 处理未设置的 BCrypt 会话变量，兼容 MySQL 8.0/8.4 的 `REGEXP_LIKE` 排序规则校验 |
| `V003` | `src/main/resources/sql/migration/V003__departure_item_club.sql` | 为 `departure_item` 增加逐件接收社团 `club_id` 并回填已授权明细；提供同名 `.rollback.sql` |

按版本顺序执行。迁移记录分别在建表全部完成和初始化事务成功时写入。`schema_version` 单独核对。

新库：`schema.sql` 的 `departure_item` 已包含 `club_id` 并直接登记 `V003`，随后执行 `data.sql` 即完成初始化；两脚本均已实测连续执行两轮成功，重跑不重复插入种子数据。V001/V002 存量库：在 `data.sql` 之后执行 `src/main/resources/sql/migration/V003__departure_item_club.sql`（只回填 `authorized=1` 的旧明细）；回退执行同名 `.rollback.sql`（先将非空社团写入 `departure_item_club_backup` 再删列/索引/外键并删 V003 记录），需要时重新执行增量。实测旧库含一单多件、授权/未授权混合行时增量与回退、重放均保留明细且回填/清除正确。

## 构建与验收

实测环境为 Windows 11、Eclipse Temurin 25.0.5.1+2、Maven 3.10.2、MySQL 8.4.13（发行更新标识 8.4.13.1）和 Redis 7.4.11。Maven 依赖插件 3.10.0、WAR 插件 3.5.1、Boot 重打包插件 4.1.1 均由父 POM 固定。

```powershell
mvn dependency:tree '-DoutputFile=verification/dependency-tree.txt' '-DoutputEncoding=UTF-8'
mvn clean package
java -jar target/campus-loop.war
```

- 两条 Maven 命令通过。测试组件已解析为 test scope，WAR 检查确认 JUnit、Mockito 和 Spring 测试库未进入运行包。本次运行验证由 WAR 冒烟探针执行。
- WAR 用内嵌 Tomcat 启动。JSP/JSTL 和 CSS 实际返回 HTTP 200，`/api/health` 通过包内 Mapper XML 和 HikariCP 连接 MySQL。实测数据库停机及恢复、Redis 连接、外置配置和目录校验。
- 从同一个 WAR 解包运行组件探针，Bean Validation、AspectJ、Lettuce、UTF-8 MIME 邮件构造、BCrypt、中文 PDF、XLSX 和二维码均通过。邮件验证覆盖 MIME 和 Angus SMTP 提供者加载。校园 SMTP 实发和外置容器待对应环境验证。
- PDF 实测使用环境提供的 Noto Sans SC TrueType 文件，生成 PDF 后检查字体确已嵌入、中文可提取且页面可渲染。FontBox 忽略了该字体的 Format 14 cmap，本次覆盖常用简体中文样例。部署时提供支持嵌入的中文 TrueType 字体。[PDFBox 3.0.8 文档](https://pdfbox.apache.org/3.0/getting-started.html)

### 成员4发布验收（1.0.0）

- 实测环境：Windows 11、Eclipse Temurin 25.0.1+8、Maven 3.9.16、隔离 MySQL 8.0.46。`mvn clean package` 成功，17 个 JUnit 单测全部通过，输出可执行 WAR。MySQL 8.4 与 Redis 7.4 的实机联调由验收环境另行复跑；本次用 MySQL 8.0.46 做脚本/事务验证，用 Redis 不可达验证降级。
- [成员4完整验收日志](verification/m4-acceptance.log)：519 项断言全部通过，覆盖快捐申请/审核/拒收/撤销、接收范围与幂等、PDF 失败按原号重试、下载鉴权与公开验真、跨社团台账与 XLSX 逐行一致、逐件离校混授与 7/3/1 提醒/到期复查/拒收通知/关闭停转、活动六接口与最后名额并发、统计总览/趋势/漏斗/导出/同日重算、市场价 180 天/5 笔门槛/异常排除重算、好评 168 小时边界与并发唯一加分。
- [成员4 JSP/静态资源冒烟](verification/m4-ui-smoke.log)：真实 HTTP 会话确认学生/社团/管理员页面、数据看板、物品详情市场价面板、脚本/样式/ECharts 均返回 200。未进行真实浏览器点击回放，详见交接记录。
- 日志头记录该次验收的 WAR SHA-256；验收脚本为 `verification/Member4Acceptance.py`，可直接对新建的一次性库和该 WAR 复跑。

[验收日志与 WAR SHA-256](verification/acceptance.log)记录了实际命令、版本和结果。二维码组件版本取自 [ZXing 3.5.4 发布记录](https://github.com/zxing/zxing/releases/tag/zxing-3.5.4)。

### 复跑组件探针

启动 Redis 后，按需设置 `REDIS_HOST`、`REDIS_PORT` 和 `REDIS_PASSWORD`。在项目根目录执行，按机器上的中文字体路径调整 `$font`。

```powershell
$war = (Resolve-Path 'target/campus-loop.war').Path
$probe = (Resolve-Path 'verification/WarComponentSmoke.java').Path
$font = 'C:/Windows/Fonts/NotoSansSC-VF.ttf'
$unpacked = [IO.Directory]::CreateTempSubdirectory('campus-loop-war-').FullName
Push-Location -LiteralPath $unpacked
try {
    jar xf $war WEB-INF/lib
    java '-Djava.awt.headless=true' -cp 'WEB-INF/lib/*' $probe $font
} finally {
    Pop-Location
}
```

## V1.1.1 浏览器解码依赖

固定 npm [jsqr@1.4.0](https://www.npmjs.com/package/jsqr/v/1.4.0)。取 dist/jsQR.js 与 Apache-2.0 LICENSE，随 static/vendor/jsqr 离线分发。原始脚本 SHA-256 为 bc40c8a15196236b2314db0856f72ca0b49980cd5413b8c852a7349f5fee0859（LF）。仅流转页加载，不向第三方上传图像。Maven 依赖沿用 1.1.0。
