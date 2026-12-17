# 校园闲置互助流转平台工程约定

## 命名与分层

- 根包为 `edu.csu.campusloop`，按 `common`、`config`、`controller`、`service`（含 `impl`）、`mapper`、`entity`、`dto`、`vo`、`query`、`util` 分包。
- Entity 将表名转为首字母大写的驼峰名，如 `item_image` → `ItemImage`。实体不得直接作为接口入参或出参。
- DTO 使用「业务名 + 动作 + `Dto`」，如 `ItemPublishDto`。VO 沿用概要设计表 28 的输出对象名，如 `ItemSummary`、`OrderDetail`。Query 使用「业务名 + `Query`」，如 `ItemSearchQuery`。
- Mapper 使用「实体名 + `Mapper`」。Service 接口使用「业务名 + `Service`」，实现在 `service.impl` 下使用「业务名 + `ServiceImpl`」。Controller 使用「模块名 + `Controller`」，JSON 接口统一使用 `/api` 前缀。
- Controller 绑定并校验请求参数，调用 Service。Service 负责业务规则、事务、跨表校验与权限检查，并调用 Mapper。Mapper 只负责数据访问。
- 依赖方向为 `Controller → Service → Mapper`。Service 间调用保持无环，公共能力禁止回调业务模块。

## JSON 返回

- 普通 JSON 接口遵循详细设计第一章。Service 接口、Service 实现和 Controller 使用相同的 `Result<T>` 返回类型，Controller 原样返回 Service 结果。
- `Result<T>` 固定包含 `code`、`msg`、`data`。`code=0` 表示成功，`msg` 是可读文案，失败时 `data` 默认 `null`，按接口契约可携带脱敏明细。
- 只读分页返回 `Result<Page<T>>`，分页字段为 `total`、`list`、`pages`、`page`、`pageSize`。`page` 从 1 开始，`pageSize` 默认 12、上限 100。详情 VO 放在 `data` 中。
- 第二章只读返回 `Page` 或 VO、第六章由 Controller 包装 `Result` 的描述与本约定冲突时，以第一章为准。
- 普通 JSON 响应使用 HTTP 200，客户端按 `code` 判断结果。`GlobalExceptionHandler` 将异常转成统一 `Result`，响应中禁止泄露 SQL、堆栈等内部信息。

## SQL 与事务

- 使用 MyBatis Mapper 接口和 XML。值参数用 `#{}` 绑定，禁用 `${}` 和 `SELECT *`。排序列及方向由服务端白名单映射。
- 写事务在 Service 实现方法上声明 `@Transactional(rollbackFor = Exception.class)`。状态变更、积分流水、outbox 登记、关键审计和幂等成功回填同事务提交或回滚。
- Redis 访问、邮件发送、通知投递、PDF 生成和 Excel 导出等耗时或外部调用在事务外执行。
- MySQL 是业务事实的唯一来源。普通流转单、捐赠和三人组共用物品占用逻辑，以数据库条件更新裁决。Redis 只用于加速。
- ID 使用 Java `Integer` 和 SQL `INT`，值必须大于 0。时间使用 `LocalDateTime` 和 `DATETIME`，统一 `Asia/Shanghai`，JSON 格式为 `yyyy-MM-dd HH:mm:ss`。
- 金额使用 `BigDecimal` 和 `DECIMAL(10,2)`，JSON 输出十进制字符串。状态值集中定义在枚举中，数据库使用 `TINYINT`。

## 安全与幂等

- 所有写请求校验与服务端会话绑定的 CSRF 令牌。角色和用户身份以服务端会话为准，Service 据此核验资源归属及参与关系。
- 密码使用 BCrypt 摘要存储。日志须脱敏，禁止写入明文密码、验证码、完整核销令牌、私聊原文、学号和联系方式。
- 概要设计约定的创建和状态变更接口强制要求 `Idempotency-Key`，长度不超过 64。
- 幂等先 `INSERT` 占位，由 `(user_id, api_key, request_key)` 唯一键裁决。遇到冲突再回读，已成功且参数摘要相同则重放，参数不一致或仍处理中返回 `2028`。
- 业务成功时在同一事务回填脱敏响应。积分与通知各用数据库唯一 `event_key` 兜底，防止重复记账或投递。

## 评审与改动

- 发布额度（2026-12-15 决议）：待审、在售、锁定均占额度，每人合计不超过 10 件。提交与重提按变更后数量判定，审核前再查；超限返回 2003，审核失败保留待审且不加分。编辑同一件不重复计数，锁定件解回在售不增加总数；按发布者 user 行加锁串行计算，涉及额度的发布、重提和审核先锁发布者，再按物品 ID 升序处理，在 READ COMMITTED 下读取占用总数。锁定转在售不增加额度，不回锁发布者。
- 跨单好评防刷（2026-12-15 决议）：同一评价人→同一被评价人跨单统算，普通单与三人组均适用。4—5 星好评距上次实际加分不足 7×24 小时仍保存但不加分，满 168 小时可再加；锁被评价人 user 行后读取最新有效加分流水并串行记账，事件键去重，反方向独立计算，未加分的评价不重置窗口。
- 改动前阅读相关详细设计、DTO/VO、Mapper 和调用方。
