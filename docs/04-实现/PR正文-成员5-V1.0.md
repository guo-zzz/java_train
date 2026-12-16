# 成员5 PR 正文（复制到 GitHub 新建 PR 页面）

> 分支：`feature/m5-qa-docs` → `main`（若成员4 已公布统一集成分支，改目标分支）
> 提交（均仅在 `docs/04-实现/`，不碰业务代码、不自行合并）：
> `b3b62af`（5.1 追踪表与 04-06/04-07 记录）、`33423d5`（PR 正文）、`c04121d`（5.2 QA 证据/D-06/xlsx）、`5415947`（V003 回退/健康检查/xlsx）。

## PR 标题

```
成员5：5.1 文档追踪 + 5.2 隔离QA复建与探针/迁移/健康证据，登记D-06
```

## PR 正文（可直接粘贴）

```markdown
## 任务编号
5.1（完成）、5.2（本地隔离项完成，UiSmoke 除外）、5.6（部分）；对应交付物 04-06、04-07。

## 接口
无新增或修改接口，仅新增/更新 docs/04-实现 下的记录、追踪表与证据文件。

## 迁移
无数据库迁移改动。V003 增量迁移与回退仅在独立 QA 库 campus_loop_qa_v003_20261216 验证（脚本 USE 仅在 QA 副本替换，仓库原始 SQL 未改）。

## 内容
- 04-06-评审与变更记录-V1.0.md
- 04-07-验收测试记录-V1.0.md（新增 2A 节 5.2 探针实测，更新汇总/5.x 状态/证据索引/倒排表）
- 04-07-缺陷与风险记录-V1.0.md（新增 D-06 并发死锁、R-06/R-07/R-08，R-08 已闭环）
- 04-07-验收测试追踪表-V1.0.xlsx（12 个 sheet；回填 01/02/07/09/11，03 接口表 120 行仍全部「未测」）
- 04-07-测试执行卡-V1.0.md
- 04-07-交接摘要-V1.0.md（更新到 5.2 收口）
- PR正文-成员5-V1.0.md
- 证据/ 目录 9 个文件（探针日志、死锁现场、QA 重建/查重/一键脚本、V003 回退、健康 UP/断库脚本与日志）

## 本次完成（2026-12-16 晚）
1. 5.1：从 origin/main（cfee551）新建 feature/m5-qa-docs，归位正式文件；新增「11-测试账号与QA库」sheet（账号矩阵 + QA 库初始化 9 项核对）；01-基线快照记录个人分支。
2. 5.2 隔离 QA 环境（独立库 campus_loop_qa_20261216，不碰业务库 campus_loop 与运行中 8080）：
   - schema/data 连跑两遍 exit=0、35 表，种子按业务键查重 0 重复，schema_version=V001/V002/V003；
   - WarComponentSmoke PASS（exit 0，8 组件：Bean Validation/AOP/Lettuce/Angus Mail/BCrypt/PDFBox 中文字体/POI/ZXing）；
   - FoundationSmoke 跑通 JSP/MySQL/Hikari/Redis 降级/定时任务/通知/幂等/审计回滚/fileFlows 全链路（fileFlows 打印 PASS），随后在 concurrentApprovals 因 MySQL InnoDB 死锁中断（D-06），未到总 PASS；
   - V003 增量迁移与回退在独立库完成 rollback→up 一轮 PASS（club_id 列/idx_ditem_club/fk_ditem_club/schema_version/备份表逐项核对）；
   - QA 隔离实例健康检查：8099 连 QA 库返回 code=0/status=UP，8098 连无监听 3307 模拟断库返回 code=3002/status=DOWN（健康端点 HTTP 恒 200，靠 body code 区分）；PID 精确起停，验证后无残留。
3. 追踪表回填：09 环境复建（git/JDK/MySQL/Redis/存储/种子/V003/健康=通过，Maven war 与 UiSmoke=部分/受阻）、11 账号与 QA 库、06 缺陷 D-06、02 任务 5.2、01 分支、07 交付物索引；原有 120 接口实测仍全部「未测」，未用探针冒烟回填正式专项，下拉与一致度公式校验完好。
4. 证据全部脱敏（无真实密码/BCrypt 哈希/完整学号/可用令牌/联系方式）；一键复建脚本无明文口令。

## 测试结果
- 通过：WarComponentSmoke 8/8；QA 库幂等导入与种子查重；V003 rollback→up；QA 健康 UP 与断库 3002/DOWN；FoundationSmoke 除并发专项外的冒烟链路。
- 失败/缺陷：D-06 并发审批 InnoDB 死锁（高，归属后端成员2/3/4；ItemStateService.review() 加锁顺序交叉且无死锁重试），成员5 只记录/复现/回归，未改业务代码；修复后需在同一 QA 库一键重建回归 FoundationSmoke 至总 PASS。
- 受阻：UiSmoke（R-07）——maven-war-plugin 3.5.1 打 war 报 scatterzip 异常（0 字节 war），node v24.21.0 无 Playwright/浏览器；需可执行 WAR 或 exploded 启动 + Playwright + ui-fixtures.sql/books.jpg/CAMPUS_UI_QA_*。
- 未执行：5.3—5.5 正式专项（五主线/并发/权限/三规则/页面兼容），依赖成员2/3/4 业务分支与成员4 集成分支（D-03/B-02/R-02）；探针冒烟不等同 24 组专项验收。

## 风险
- 验收基线 main cfee551 与尚未公布的成员4 统一集成分支（B-02/R-02）；成员2/3/4 业务分支远端未见（D-03：F03/F04/F06/F08/F10/F15/E04/E08/F07 入口缺失）；DDD V1.4、概要 V1.1 未见（B-04/R-03）。
- D-06 并发死锁需后端修复并回归；UiSmoke 受 war 打包与 Playwright 环境阻塞（R-07）；本机工具宿主 C Temp/Jasper/war scatterzip 为环境问题（R-06），成员4 集成环境需复核 war 打包。
- 若 12-17 前相关分支未合入、D-06 未修复，第五组 5.3—5.5 实测与最终签通过将受影响；有阻塞不得签通过。
- 本 PR 只提交文档与证据，不修改业务逻辑；不自行合并，合并由成员4 负责。

## 关联
缺陷与风险见 04-07-缺陷与风险记录（D-06、R-06/R-07/R-08）；验收过程见 04-07-验收测试记录 第 2A 节；账号与 QA 库见追踪表「11-测试账号与QA库」；复跑见证据目录一键脚本。
```

## 建 PR 步骤（网页）

1. 打开：https://github.com/guo-zzz/java_train/pull/new/feature/m5-qa-docs
2. base 选 `main`（若成员4 已给统一集成分支则改它），compare 为 `feature/m5-qa-docs`。
3. 标题粘贴上面「PR 标题」，正文粘贴上面代码块内容。
4. 确认 Files changed 只有 `docs/04-实现/` 下文件（含 `证据/` 9 个文件，均为文档/日志/脚本），无 `target/`、无口令、无临时数据；`config/application-test.yml`、`src/main/webapp/WEB-INF/web.xml` 为本地 QA workaround，**未提交**。
5. 点 **Create pull request**。**不要点 Merge**（合并由成员4 负责）。

> 若网页提示分支无差异或 base 不对，先 `git fetch origin` 并确认 `origin/main` 与 `feature/m5-qa-docs` 的关系；本分支基于最新 origin/main cfee551，含 4 个 docs 提交。
