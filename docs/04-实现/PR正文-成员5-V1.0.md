# 成员5 PR 正文（复制到 GitHub 新建 PR 页面）

> 分支：`feature/m5-qa-docs`（基于旧 `origin/main` `cfee551`）。
> **PR 目标（2026-12-17 已与成员5/用户确认，方案 B）：base = `feature/m4-donation-integration`（`e7d8248`），compare = `feature/m5-qa-docs`。**
> 原因：`origin/main` 于 2026-12-17 00:10 被强推重置为空树 `014982d`（与所有分支无共同祖先），直接 PR 到 `main` 会显示整树异常 diff；m5 与 m4 均基于 `cfee551`，三点 diff 仅 m5 的 `docs/04-实现/` 提交，无冲突。**待 m4 合入新 `main` 后，再把本 PR 目标改为 `main`（必要时 rebase/合并）；合并由成员4 负责，成员5 不自行 Merge。**
>
> 提交（均仅在 `docs/04-实现/`，不碰业务代码、不自行合并）：
> `b3b62af`（5.1 追踪表与 04-06/04-07 记录）、`33423d5`（PR 正文）、`c04121d`（5.2 QA 证据/D-06/xlsx）、`5415947`（V003 回退/健康检查/xlsx）、`b637b53`（5.6 交接三 md）、`1548359`（m4 基线 Windows 复跑证据/2B 节/R-09/E-10）、`dde4486`（云主机 Linux 干净复跑证据 13 个：R-09 Linux 不复现、D-06 m4 Linux 3/3 复现）、`902c1ba`/`8d72d42`（PR 正文与三份 md 补 Linux 结论）、`89a5601`（xlsx Linux 9 项回填）、`2239de1`（UiSmoke/R-07 Edge159 真实浏览器复跑证据 9 个与 2D/E-12）、`0929308`（xlsx 回填 UiSmoke/R-07 至 V1.3，19 项/37 格）。完整 hash 以 `git log --oneline` 为准。

## PR 标题

```
成员5：5.1 文档追踪 + 5.2 隔离QA复建（旧基线+m4基线+Linux复跑）与D-06/R-09登记
```

## PR 正文（可直接粘贴）

```markdown
## 任务编号
5.1（完成）、5.2（旧基线本地隔离项完成；m4 基线 Windows 受 R-09 阻断、云主机 Linux 已复跑定性；UiSmoke 已 Edge159 真实浏览器复跑，R-07 剩契约确认）、5.6（成员5 侧交接归档与 PR #2 已完成，合并待成员4）；对应交付物 04-06、04-07。

## 接口
无新增或修改接口，仅新增/更新 docs/04-实现 下的记录、追踪表与证据文件。

## 迁移
无数据库迁移改动。V003 增量迁移与回退仅在独立 QA 库 campus_loop_qa_v003_20261216 验证（脚本 USE 仅在 QA 副本替换，仓库原始 SQL 未改）；m4 基线 QA 库 campus_loop_qa_20261217（Windows 与云主机 Linux 各一独立实例）仅做 schema/data 导入与探针复跑。

## 内容
- 04-06-评审与变更记录-V1.0.md
- 04-07-验收测试记录-V1.0.md（2A 节旧基线 5.2 探针实测；2B 节 m4 基线 e7d8248 Windows 复跑；2C 节云主机 Linux 复跑；2D 节 UiSmoke Edge159 浏览器复跑；更新汇总/5.x 状态/证据索引 E-01—E-12/倒排表）
- 04-07-缺陷与风险记录-V1.0.md（D-06 并发死锁、R-06/R-07/R-08、R-09 本机 Windows 删除挂起；R-08 已闭环；R-07 经 Edge159 复跑推进为探针断言口径差异、待成员4 确认契约；R-09 经 Linux 复跑推进定性）
- 04-07-验收测试追踪表-V1.0.xlsx（12 个 sheet；已回填 00/01/02/06/07/09/11：Linux 9 项见 `89a5601`、UiSmoke/R-07 19 项/37 格见 `0929308`（V1.3）；03 接口表 120 行仍全部「未测」，因对应业务分支入口缺失（D-03））
- 04-07-测试执行卡-V1.0.md
- 04-07-交接摘要-V1.0.md（更新到 12-17 傍晚 UiSmoke 复跑与 xlsx V1.3/`0929308`）
- PR正文-成员5-V1.0.md
- 证据/ 目录 39 个文件（12-16 九个：探针日志、死锁现场、QA 重建/查重/一键脚本、V003 回退、健康 UP/断库脚本与日志；12-17 Windows m4 七个：WarComponent PASS、Foundation 受阻日志、QA 重建、复跑脚本、复跑说明与根因；12-17 云主机 Linux 十三个：WarComponent PASS、Foundation run5/6/7 日志、InnoDB 三次死锁现场、三份 console、复跑脚本、复跑说明与根因、环境信息；12-17 傍晚 UiSmoke 十个：原探针 run3 日志、诊断副本 run4 PASS 日志与 .cjs、QA 启动日志、5 张 Edge 截图、复跑说明）

## 本次完成（2026-12-16 晚）
1. 5.1：从 origin/main（cfee551）新建 feature/m5-qa-docs，归位正式文件；新增「11-测试账号与QA库」sheet；01-基线快照记录个人分支。
2. 5.2 隔离 QA 环境（独立库 campus_loop_qa_20261216，不碰业务库 campus_loop 与运行中 8080）：
   - schema/data 连跑两遍 exit=0、35 表，种子按业务键查重 0 重复，schema_version=V001/V002/V003；
   - WarComponentSmoke PASS（exit 0，8 组件）；
   - FoundationSmoke 跑通 JSP/MySQL/Hikari/Redis 降级/定时任务/通知/幂等/审计回滚/fileFlows 全链路（fileFlows 打印 PASS），随后在 concurrentApprovals 因 MySQL InnoDB 死锁中断（D-06），未到总 PASS；
   - V003 增量迁移与回退 rollback→up 一轮 PASS；QA 隔离实例健康 UP(code=0) 与断库 3002/DOWN 留证。
3. 追踪表回填与证据脱敏；一键复建脚本无明文口令。

## 本次完成（2026-12-17 上午，m4 基线 e7d8248 Windows 隔离复跑）
1. 独立 detached worktree D:\deepseek\java_train_m4（不向 m4 分支提交）+ 独立 QA 库 campus_loop_qa_20261217（35 表），不碰业务库与 8080。
2. WarComponentSmoke 在 m4 编译产物上 PASS（exit 0，8 组件）。
3. FoundationSmoke 四次复跑（09:04/09:08/09:15/09:22）均卡 fileFlows:307：mixed-invalid 后 .staging 残留 2 个 36B tmp，pictures=0、item=baseline、item_image=0；诊断见 Files.deleteIfExists 返回 true 但 Files.exists 连续 true（Windows 删除挂起/句柄或过滤驱动语义），JVM 退出后残留仍在、手动可删。
4. 定性 R-09（本机 Windows QA 环境问题，非 m4 业务回归）：上传/校验/审批链路 6 文件相对 cfee551 git diff 全空、探针未改、pom 仅版本号、昨天 cfee551 同机 fileFlows PASS；当时待 Linux/CI 或干净 Windows（Defender 排除）复跑确认。
5. D-06 在 m4 Windows 运行时未复现（探针未到达 concurrentApprovals）；代码审查 ItemStateService.review() 锁顺序 m4 未改，D-06 代码路径仍存在；m4c 退出后 InnoDB 最近死锁时间戳为 2026-12-16 23:00:58（旧基线），非本轮证据。
6. 本机 QA 适配仅存于 detached worktree、未提交：QaJspSuppressConfig（编程式 suppressSmap，唯一有效 JSP workaround）、remove 诊断重试（仅定位 R-09）。

## 本次完成（2026-12-17 中午，云主机 Linux 干净环境复跑，commit dde4486）
1. 在线云主机 vm（Ubuntu 22.04.5 / 2C3.9G / JDK25.0.5.1 / Maven3.10.3 / MySQL8.0.46 / Redis6.0.16）干净 clone e7d8248，不携带 Windows 本地 QA 适配；独立 QA 库 campus_loop_qa_20261217 每次 DROP/CREATE 重导 schema/data，存储每次清空。
2. WarComponentSmoke PASS（exit 0，8 组件，runtime classpath）。
3. **R-09 在 Linux 不复现（3/3）**：run5/6/7 均越过 fileFlows:307，fileFlows 全段打印 PASS，upload/item/.staging 为空（0 残留）；结合 Windows 删除「假成功/延迟删除」现象，R-09 高度指向 Windows 本机环境层（文件句柄/安全过滤驱动时序），非 m4 业务回归；**暂不正式关闭**，待成员4 干净 Windows（Defender 排除 QA 存储、无第三方过滤驱动）复核，若仍残留则升级 D-07。
4. **D-06 在 m4 Linux 运行时 3/3 稳定复现**：越过 fileFlows 后进入 concurrentApprovals，run5/6/7 分别于 11:17:42 / 11:20:09 / 11:20:43 触发 InnoDB 死锁。锁序与代码审查一致：事务(1) 先持 item(id=26 qa-cap-second) X 锁（lockedRow）再等 user(id=6 qa_live_cap) X 锁（findPublisherForUpdate）；事务(2) 先持 user(id=6) X 锁，再执行 occupyingIdsForShare「SELECT id FROM item WHERE owner_id=6 AND status IN(0,1,2) ... FOR SHARE」等 item(id=26) S 锁；循环等待后 InnoDB 回滚事务(1)。探针期望 [0,2003] 优雅额度拒绝，实际死锁 1213 未被捕获/重试，并发任务抛 Task completed with exception（FoundationSmoke.java:503），印证 D-06 无死锁重试、并发审批直接异常的危害。
5. 环境差异如实记录：MySQL 8.0.46 vs Windows 8.4.13（断言不依赖 8.4 专属特性，锁语义一致）；Redis 6.0.16（FoundationSmoke 以 port=1 降级，WarComponentSmoke 直连 PASS）；Linux unlink 立即语义 vs Windows NTFS 删除时序，为 R-09 对照核心变量。

## 本次完成（2026-12-17 傍晚，UiSmoke 真实浏览器复跑，commit 2239de1）
1. 独立 QA 库 campus_loop_ui_20261217（MySQL8.4.13，每次 DROP/CREATE 重建并清存储）+ exploded QA 实例 8099（SPRING_PROFILES_ACTIVE=dev、随机签名 key、CAMPUS_LOOP_JOBS_ENABLED=false），不碰业务库与 8080。
2. 系统 Edge159 + playwright-core 1.66.0 跑 verification/UiSmoke.cjs：原探针 run3 仅失败于第 179 行 profile 分页 URL 顺序正则（实际 `?pageSize=1&page=2`，前端 app.js 用 URLSearchParams 追加 page，功能正常），定性为断言口径差异、非业务缺陷；诊断副本仅放宽该正则后 run4 exit 0 PASS，覆盖 SSR/AJAX/三角色/CSRF/通知已读/发帖幂等/社团台账/管理员看板+XLSX 导出/桌面+移动布局，无 pageerror/4xx。
3. 登记 R-07（待成员4 确认第 179 行 URL 契约：调前端参数顺序或放宽探针正则）；成员4 的 m4-ui-smoke.log 仅 26 项 JSP/静态 HTTP 冒烟，不能替代本轮真实浏览器复跑。

## 测试结果
- 通过：旧基线 WarComponentSmoke 8/8、QA 幂等导入与种子查重、V003 rollback→up、QA 健康 UP/断库 3002/DOWN、FoundationSmoke 除并发专项外冒烟链路；m4 基线 Windows WarComponentSmoke 8/8；**m4 基线 Linux WarComponentSmoke 8/8、fileFlows 全段 PASS（run5/6/7）**；**m4 基线 UiSmoke 诊断副本 run4 全 PASS（Edge159，R-07 仅第 179 行口径差异）**。
- 失败/缺陷：D-06 并发审批 InnoDB 死锁（高，归属后端成员2/3/4；ItemStateService.review() 加锁顺序交叉且无死锁重试），**已在 m4 e7d8248 Linux 3/3 运行时复现**；成员5 只记录/复现/回归，未改业务代码；修复后需在同一 QA 库一键重建回归 FoundationSmoke 至总 PASS。
- 受阻：① R-07 UiSmoke 已 Edge159 复跑（诊断副本 PASS，原探针仅第 179 行 URL 顺序口径差异），剩成员4 确认契约并改探针/前端；② m4 基线 FoundationSmoke 在 Windows 受 R-09 阻断于 fileFlows:307（Linux 已越过，R-09 待干净 Windows 复核）；③ 5.3—5.5 正式专项依赖成员2/3/4 业务分支与成员4 统一基线（D-03/B-02/R-02），探针冒烟与成员4 自测 519 checks 均不等同正式验收。
- 未执行：5.3—5.5 正式专项（五主线/并发/权限/三规则/页面兼容）。

## 风险
- origin/main 已被重置为空树 014982d，本 PR 先临时 base 到 feature/m4-donation-integration 供成员4 审阅；m4 合入新 main 后需改目标并确认统一基线（B-02/R-02）；成员2/3/4 业务分支远端未见 F03/F04/F08/F10/E04 入口（D-03）；DDD V1.4、概要 V1.1 未见（B-04/R-03）。
- D-06 并发死锁需后端修复并回归（Linux 已稳定复现）；R-07 UiSmoke 已复跑、待成员4 确认第 179 行 URL 契约；R-09 经 Linux 复跑高度指向 Windows 环境层，待干净 Windows 复核关闭或升级 D-07；R-06 本机工具链问题成员4 集成环境需复核 war 打包。
- 若 12-18 相关分支未合入、D-06 未修复、R-09 未在干净 Windows 排除，第五组 5.3—5.5 实测与最终签通过将受影响；有阻塞不得签通过。
- 本 PR 只提交文档与证据，不修改业务逻辑；不自行合并，合并由成员4 负责。

## 关联
缺陷与风险见 04-07-缺陷与风险记录（D-06、R-06/R-07/R-08/R-09）；验收过程见 04-07-验收测试记录 第 2A/2B/2C/2D 节（2D 为 UiSmoke 浏览器复跑）；账号与 QA 库见追踪表「11-测试账号与QA库」；复跑见证据目录一键脚本与 `5.2-m4基线-复跑说明与根因-20261217.md`（Windows）、`5.2-m4基线-Linux复跑说明与根因-20261217.md`（Linux）、`5.2-m4基线-UiSmoke复跑说明-20261217.md`（浏览器）。
```

## 建 PR 步骤（网页，base 已确定为 m4）

1. 打开：https://github.com/guo-zzz/java_train/pull/new/feature/m5-qa-docs ，compare 为 `feature/m5-qa-docs`。
2. **base 分支选择 `feature/m4-donation-integration`**（不要选 `main`：空树 `014982d` 与本分支无共同祖先，会显示异常整树 diff）；若页面默认 base 为 main，手动切换 base。
3. 标题粘贴上面「PR 标题」，正文粘贴上面代码块内容。
4. 确认 Files changed 只有 `docs/04-实现/` 下文件（含 `证据/` 39 个文件，均为文档/日志/脚本/截图），无 `target/`、无口令、无临时数据；`config/application-test.yml`、`src/main/webapp/WEB-INF/web.xml`、m4 worktree 内 `QaJspSuppressConfig.java` 与 `LocalFileStorageService.java` 诊断改动均为本地 QA workaround，**未提交**。
5. 点 **Create pull request**。**不要点 Merge**（合并由成员4 负责）。
6. 待 m4 合入新 `main` 后，回到本 PR 把 base 改为 `main`（必要时先 rebase/合并），并通知成员4。

> 若网页提示分支无差异或 base 不对，先 `git fetch origin` 并确认 `origin/main`（空树 014982d）与 `feature/m5-qa-docs`（基于 cfee551）无共同祖先；这正是本 PR 先 base 到 m4 的原因。
