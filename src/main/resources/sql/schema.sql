-- 详细设计 DDD V1.4 第五章。按外键依赖顺序建表，逐表启用约束。
CREATE DATABASE IF NOT EXISTS `campus_loop`
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `campus_loop`;
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
SET SESSION time_zone = '+08:00';
SET SESSION foreign_key_checks = 1;

CREATE TABLE IF NOT EXISTS `club` (
  `id`           INT NOT NULL AUTO_INCREMENT,
  `name`         VARCHAR(100) NOT NULL COMMENT '社团名称',
  `campus`       VARCHAR(32)  NOT NULL COMMENT '校区',
  `accept_scope` VARCHAR(500) NOT NULL COMMENT '当前接收品类和条件',
  `contact_hint` VARCHAR(255) DEFAULT NULL COMMENT '授权公开联系方式',
  `status`       TINYINT      NOT NULL DEFAULT 1 COMMENT '0暂停接收、1可申请',
  `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`   TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_club_name` (`name`,`campus`),
  KEY `idx_club_status` (`campus`,`status`),
  CONSTRAINT `ck_club_status` CHECK (`status` IN (0, 1)),
  CONSTRAINT `ck_club_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公益社团';

CREATE TABLE IF NOT EXISTS `user` (
  `id`            INT NOT NULL AUTO_INCREMENT,
  `username`      VARCHAR(30)  NOT NULL COMMENT '账号，3—30字符',
  `public_alias`  VARCHAR(32)  NOT NULL COMMENT '公开信用代号，不含学号姓名',
  `password_hash` VARCHAR(100) NOT NULL COMMENT 'BCrypt摘要，不存明文',
  `email`         VARCHAR(120) NOT NULL COMMENT '校园邮箱，规范化后唯一',
  `student_no`    VARCHAR(32)  DEFAULT NULL COMMENT '学号，社团/管理员可空',
  `real_name`     VARCHAR(50)  DEFAULT NULL COMMENT '认证核对信息，仅授权后台查看',
  `role`          VARCHAR(16)  NOT NULL COMMENT 'student、club、admin',
  `campus`        VARCHAR(32)  NOT NULL COMMENT '校区字典值',
  `club_id`       INT          DEFAULT NULL COMMENT '社团账号归属，club角色必填',
  `phone`         VARCHAR(32)  DEFAULT NULL COMMENT '联系方式，不向匿名对方返回',
  `avatar_path`   VARCHAR(255) DEFAULT NULL COMMENT '头像相对路径',
  `credit_score`  INT          NOT NULL DEFAULT 100 COMMENT '初始100；等级由分值计算',
  `verify_status` TINYINT      NOT NULL DEFAULT 0 COMMENT '0未认证1邮箱通过2待复核3复核通过4驳回',
  `status`        TINYINT      NOT NULL DEFAULT 1 COMMENT '0停用、1启用',
  `failed_count`  INT          NOT NULL DEFAULT 0 COMMENT '连续登录失败次数',
  `locked_until`  DATETIME     DEFAULT NULL COMMENT '失败5次锁定10分钟截止',
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`    TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  UNIQUE KEY `uk_email` (`email`),
  UNIQUE KEY `uk_student_no` (`student_no`),
  UNIQUE KEY `uk_public_alias` (`public_alias`),
  KEY `idx_role` (`role`,`status`),
  KEY `idx_club` (`club_id`),
  CONSTRAINT `fk_user_club` FOREIGN KEY (`club_id`) REFERENCES `club` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_user_verify_status` CHECK (`verify_status` BETWEEN 0 AND 4),
  CONSTRAINT `ck_user_status` CHECK (`status` IN (0, 1)),
  CONSTRAINT `ck_user_role` CHECK (`role` IN ('student', 'club', 'admin')),
  CONSTRAINT `ck_user_is_deleted` CHECK (`is_deleted` IN (0, 1)),
  CONSTRAINT `ck_user_club_role` CHECK (`role` <> 'club' OR `club_id` IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户';

CREATE TABLE IF NOT EXISTS `category` (
  `id`         INT NOT NULL AUTO_INCREMENT,
  `parent_id`  INT         DEFAULT NULL COMMENT '父分类，根节点为空',
  `name`       VARCHAR(50) NOT NULL COMMENT '分类名称',
  `sort_no`    INT         NOT NULL DEFAULT 0 COMMENT '展示顺序',
  `status`     TINYINT     NOT NULL DEFAULT 1 COMMENT '0停用、1启用',
  `created_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted` TINYINT     NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_parent_name` (`parent_id`,`name`),
  KEY `idx_parent` (`parent_id`,`status`),
  CONSTRAINT `fk_category_parent` FOREIGN KEY (`parent_id`) REFERENCES `category` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_category_status` CHECK (`status` IN (0, 1)),
  CONSTRAINT `ck_category_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物品分类';

CREATE TABLE IF NOT EXISTS `course` (
  `id`          INT NOT NULL AUTO_INCREMENT,
  `name`        VARCHAR(100) NOT NULL COMMENT '课程名称',
  `course_code` VARCHAR(32)  NOT NULL COMMENT '课程唯一编码',
  `major`       VARCHAR(80)  DEFAULT NULL COMMENT '专业或通识',
  `campus`      VARCHAR(32)  NOT NULL COMMENT '适用校区',
  `spec_hint`   VARCHAR(255) DEFAULT NULL COMMENT '常见教材版次或器材型号说明',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '0停用、1启用',
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`  TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_course_code` (`course_code`),
  KEY `idx_course_name` (`name`,`campus`),
  CONSTRAINT `ck_course_status` CHECK (`status` IN (0, 1)),
  CONSTRAINT `ck_course_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='课程';

CREATE TABLE IF NOT EXISTS `item_template` (
  `id`             INT NOT NULL AUTO_INCREMENT,
  `name`           VARCHAR(100) NOT NULL COMMENT '模板名',
  `category_id`    INT          NOT NULL COMMENT '预填分类',
  `course_id`      INT          DEFAULT NULL COMMENT '预填课程',
  `title`          VARCHAR(80)  NOT NULL COMMENT '预填商品名',
  `spec_key`       VARCHAR(120) NOT NULL COMMENT '预填版次或型号',
  `accessory_hint` VARCHAR(255) DEFAULT NULL COMMENT '常见配件与核对提示',
  `status`         TINYINT      NOT NULL DEFAULT 1 COMMENT '0停用、1启用',
  `checked_at`     DATETIME     DEFAULT NULL COMMENT '最近人工核对时间',
  `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`     TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_template_category` (`category_id`,`status`),
  KEY `idx_template_course` (`course_id`),
  CONSTRAINT `fk_tpl_cate` FOREIGN KEY (`category_id`) REFERENCES `category` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_tpl_course` FOREIGN KEY (`course_id`) REFERENCES `course` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_item_template_status` CHECK (`status` IN (0, 1)),
  CONSTRAINT `ck_item_template_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='热门发布模板';

-- 锁引用按 lock_type 在 Service 校验。普通单、捐赠、三人组共用 item 条件更新抢占，
-- 多件物品按 ID 升序更新，任一失败时回滚整笔事务。
CREATE TABLE IF NOT EXISTS `item` (
  `id`              INT NOT NULL AUTO_INCREMENT,
  `owner_id`        INT          NOT NULL COMMENT '发布者',
  `category_id`     INT          NOT NULL COMMENT '分类',
  `course_id`       INT          DEFAULT NULL COMMENT '所属课程',
  `template_id`     INT          DEFAULT NULL COMMENT '使用的发布模板',
  `title`           VARCHAR(80)  NOT NULL COMMENT '展示标题，业务校验4—40字',
  `spec_key`        VARCHAR(120) NOT NULL COMMENT '规范化版次或型号；无特定规格为通用',
  `condition_level` VARCHAR(32)  NOT NULL COMMENT '统一成色字典值',
  `trade_mode`      VARCHAR(16)  NOT NULL COMMENT 'exchange、consign',
  `expect_item`     VARCHAR(200) DEFAULT NULL COMMENT '交换期望，交换模式必填',
  `price`           DECIMAL(10,2) DEFAULT NULL COMMENT '寄售必填且>0；交换为空',
  `campus`          VARCHAR(32)  NOT NULL COMMENT '校区',
  `trade_place`     VARCHAR(100) DEFAULT NULL COMMENT '建议公共面交点',
  `description`     VARCHAR(500) DEFAULT NULL COMMENT '使用痕迹、缺件及配件说明',
  `status`          TINYINT      NOT NULL DEFAULT 0 COMMENT '0待审1可流转2锁定3完成4下架5驳回',
  `lock_type`       VARCHAR(16)  DEFAULT NULL COMMENT 'order、donation、swap',
  `lock_ref_id`     INT          DEFAULT NULL COMMENT '锁定业务ID',
  `view_count`      INT          NOT NULL DEFAULT 0 COMMENT '浏览量',
  `audit_remark`    VARCHAR(255) DEFAULT NULL COMMENT '审核说明',
  `created_at`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`      TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_owner` (`owner_id`,`status`),
  KEY `idx_cate_status` (`category_id`,`status`),
  KEY `idx_campus_status` (`campus`,`status`),
  KEY `idx_spec` (`course_id`,`spec_key`,`status`),
  KEY `idx_lock` (`lock_type`,`lock_ref_id`),
  CONSTRAINT `fk_item_owner` FOREIGN KEY (`owner_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_item_cate` FOREIGN KEY (`category_id`) REFERENCES `category` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_item_course` FOREIGN KEY (`course_id`) REFERENCES `course` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_item_tpl` FOREIGN KEY (`template_id`) REFERENCES `item_template` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_item_lock` CHECK ((`lock_type` IS NULL AND `lock_ref_id` IS NULL)
                                OR (`lock_type` IS NOT NULL AND `lock_ref_id` IS NOT NULL)),
  CONSTRAINT `ck_item_price` CHECK (`price` IS NULL OR `price` > 0),
  CONSTRAINT `ck_item_status` CHECK (`status` BETWEEN 0 AND 5),
  CONSTRAINT `ck_item_trade_mode` CHECK (`trade_mode` IN ('exchange', 'consign')),
  CONSTRAINT `ck_item_lock_type` CHECK (`lock_type` IN ('order', 'donation', 'swap')),
  CONSTRAINT `ck_item_is_deleted` CHECK (`is_deleted` IN (0, 1)),
  CONSTRAINT `ck_item_trade_terms` CHECK ((`trade_mode` = 'exchange' AND `price` IS NULL AND `expect_item` IS NOT NULL)
                                OR (`trade_mode` = 'consign' AND `price` IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物品';

CREATE TABLE IF NOT EXISTS `item_image` (
  `id`         INT NOT NULL AUTO_INCREMENT,
  `item_id`    INT          NOT NULL COMMENT '所属物品',
  `file_path`  VARCHAR(255) NOT NULL COMMENT '随机文件名的相对路径',
  `sort_no`    INT          NOT NULL DEFAULT 0 COMMENT '0为封面，其余按序',
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted` TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_sort` (`item_id`,`sort_no`),
  KEY `idx_item` (`item_id`),
  CONSTRAINT `fk_image_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_item_image_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物品图片';

CREATE TABLE IF NOT EXISTS `skill` (
  `id`          INT NOT NULL AUTO_INCREMENT,
  `user_id`     INT          NOT NULL COMMENT '发布者',
  `name`        VARCHAR(60)  NOT NULL COMMENT '技能名称',
  `skill_type`  TINYINT      NOT NULL DEFAULT 0 COMMENT '0提供、1需要',
  `proficiency` VARCHAR(32)  DEFAULT NULL COMMENT '熟练度字典值',
  `description` VARCHAR(500) DEFAULT NULL COMMENT '范围、可用时间及说明',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '0关闭、1开放',
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`  TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_skill_user` (`user_id`,`skill_type`,`status`),
  KEY `idx_skill_name` (`name`,`status`),
  CONSTRAINT `fk_skill_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_skill_skill_type` CHECK (`skill_type` IN (0, 1)),
  CONSTRAINT `ck_skill_status` CHECK (`status` IN (0, 1)),
  CONSTRAINT `ck_skill_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='技能供需';

CREATE TABLE IF NOT EXISTS `demand` (
  `id`               INT NOT NULL AUTO_INCREMENT,
  `user_id`          INT          NOT NULL COMMENT '需求者',
  `demand_type`      TINYINT      NOT NULL DEFAULT 0 COMMENT '0课程求物、1自定义需求',
  `course_id`        INT          DEFAULT NULL COMMENT '课程求物必填',
  `category_id`      INT          NOT NULL COMMENT '需求分类',
  `title`            VARCHAR(80)  NOT NULL COMMENT '名称，4—40字',
  `spec_key`         VARCHAR(120) NOT NULL COMMENT '规范化版次或型号',
  `budget_min`       DECIMAL(10,2) DEFAULT NULL COMMENT '最低预算，>=0',
  `budget_max`       DECIMAL(10,2) DEFAULT NULL COMMENT '最高预算，>=最低',
  `campus`           VARCHAR(32)  NOT NULL COMMENT '校区',
  `deadline`         DATETIME     NOT NULL COMMENT '最晚取用时间',
  `accessory_hint`   VARCHAR(255) DEFAULT NULL COMMENT '必需配件和交接检查提示',
  `description`      VARCHAR(500) DEFAULT NULL COMMENT '补充说明',
  `status`           TINYINT      NOT NULL DEFAULT 0 COMMENT '0待审1有效2满足3到期4撤回5驳回',
  `first_response_at` DATETIME    DEFAULT NULL COMMENT '首次有效响应时间',
  `audit_remark`     VARCHAR(255) DEFAULT NULL COMMENT '审核或驳回说明',
  `created_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`       TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_demand_match` (`campus`,`category_id`,`spec_key`,`status`,`deadline`),
  KEY `idx_demand_course` (`course_id`,`status`),
  KEY `idx_demand_user` (`user_id`,`status`),
  CONSTRAINT `fk_demand_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_demand_course` FOREIGN KEY (`course_id`) REFERENCES `course` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_demand_cate` FOREIGN KEY (`category_id`) REFERENCES `category` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_demand_budget` CHECK (`budget_min` IS NULL OR `budget_min` >= 0),
  CONSTRAINT `ck_demand_budget_range` CHECK (`budget_max` IS NULL OR (`budget_max` >= 0
                                            AND (`budget_min` IS NULL OR `budget_max` >= `budget_min`))),
  CONSTRAINT `ck_demand_demand_type` CHECK (`demand_type` IN (0, 1)),
  CONSTRAINT `ck_demand_status` CHECK (`status` BETWEEN 0 AND 5),
  CONSTRAINT `ck_demand_is_deleted` CHECK (`is_deleted` IN (0, 1)),
  CONSTRAINT `ck_demand_course_required` CHECK (`demand_type` <> 0 OR `course_id` IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一求物单';

CREATE TABLE IF NOT EXISTS `exchange_order` (
  `id`                  INT NOT NULL AUTO_INCREMENT,
  `order_no`            VARCHAR(32)  NOT NULL COMMENT '服务端生成的唯一单号',
  `item_id`             INT          NOT NULL COMMENT '目标物品',
  `offer_item_id`       INT          DEFAULT NULL COMMENT '交换时发起人提供的物品',
  `from_user_id`        INT          NOT NULL COMMENT '发起人',
  `to_user_id`          INT          NOT NULL COMMENT '目标物品所有者',
  `trade_mode`          VARCHAR(16)  NOT NULL COMMENT 'exchange、consign',
  `agreed_price`        DECIMAL(10,2) DEFAULT NULL COMMENT '寄售线下成交金额',
  `order_status`        TINYINT      NOT NULL DEFAULT 0 COMMENT '0待确认1已确认2待面交3完成4取消5确认违约',
  `message`             VARCHAR(200) DEFAULT NULL COMMENT '发起留言',
  `demand_id`           INT          DEFAULT NULL COMMENT '本次满足的求物单',
  `appointment_at`      DATETIME     DEFAULT NULL COMMENT '预约时段开始时间',
  `trade_place`         VARCHAR(100) DEFAULT NULL COMMENT '约定公共点位',
  `appointment_from_ok` TINYINT      NOT NULL DEFAULT 0 COMMENT '发起方是否确认预约',
  `appointment_to_ok`   TINYINT      NOT NULL DEFAULT 0 COMMENT '对方是否确认预约',
  `verify_token_hash`   CHAR(64)     DEFAULT NULL COMMENT '核销令牌摘要',
  `verify_expires_at`   DATETIME     DEFAULT NULL COMMENT '核销码过期时间',
  `from_verified_at`    DATETIME     DEFAULT NULL COMMENT '发起方确认交付时间',
  `to_verified_at`      DATETIME     DEFAULT NULL COMMENT '另一方确认交付时间',
  `finished_at`         DATETIME     DEFAULT NULL COMMENT '双方核销后统一完成时间',
  `close_reason`        VARCHAR(255) DEFAULT NULL COMMENT '取消、超时或确认违约原因',
  `price_excluded`      TINYINT      NOT NULL DEFAULT 0 COMMENT '0纳入统计、1经核查排除',
  `price_exclude_reason` VARCHAR(255) DEFAULT NULL COMMENT '排除依据',
  `created_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`          TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_item_status` (`item_id`,`order_status`),
  KEY `idx_from_user` (`from_user_id`,`order_status`),
  KEY `idx_to_user` (`to_user_id`,`order_status`),
  KEY `idx_appoint` (`order_status`,`appointment_at`),
  KEY `idx_created` (`order_status`,`created_at`),
  CONSTRAINT `fk_order_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_order_offer` FOREIGN KEY (`offer_item_id`) REFERENCES `item` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_order_from` FOREIGN KEY (`from_user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_order_to` FOREIGN KEY (`to_user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_order_demand` FOREIGN KEY (`demand_id`) REFERENCES `demand` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_exchange_order_order_status` CHECK (`order_status` BETWEEN 0 AND 5),
  CONSTRAINT `ck_exchange_order_appointment_from_ok` CHECK (`appointment_from_ok` IN (0, 1)),
  CONSTRAINT `ck_exchange_order_appointment_to_ok` CHECK (`appointment_to_ok` IN (0, 1)),
  CONSTRAINT `ck_exchange_order_price_excluded` CHECK (`price_excluded` IN (0, 1)),
  CONSTRAINT `ck_exchange_order_trade_mode` CHECK (`trade_mode` IN ('exchange', 'consign')),
  CONSTRAINT `ck_exchange_order_is_deleted` CHECK (`is_deleted` IN (0, 1)),
  CONSTRAINT `ck_exchange_order_participants` CHECK (`from_user_id` <> `to_user_id`),
  CONSTRAINT `ck_exchange_order_agreed_price` CHECK (`agreed_price` IS NULL OR `agreed_price` > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='普通流转单';

CREATE TABLE IF NOT EXISTS `departure_list` (
  `id`         INT NOT NULL AUTO_INCREMENT,
  `user_id`    INT          NOT NULL COMMENT '本人',
  `name`       VARCHAR(100) NOT NULL COMMENT '清单名称',
  `deadline`   DATETIME     NOT NULL COMMENT '交接截止时间',
  `club_id`    INT          DEFAULT NULL COMMENT '授权快捐接收社团，授权时必填',
  `status`     TINYINT      NOT NULL DEFAULT 0 COMMENT '0处理中、1到期已处理、2已关闭',
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted` TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_departure_due` (`status`,`deadline`),
  KEY `idx_departure_user` (`user_id`),
  CONSTRAINT `fk_departure_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_departure_club` FOREIGN KEY (`club_id`) REFERENCES `club` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_departure_list_status` CHECK (`status` BETWEEN 0 AND 2),
  CONSTRAINT `ck_departure_list_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='毕业离校清单';

-- 有效清单的占位与清单状态在同一事务变更。active_item_id 为空时可以保留历史。
CREATE TABLE IF NOT EXISTS `departure_item` (
  `id`             INT NOT NULL AUTO_INCREMENT,
  `list_id`        INT      NOT NULL COMMENT '清单',
  `item_id`        INT      NOT NULL COMMENT '本人名下物品',
  `authorized`     TINYINT  NOT NULL DEFAULT 0 COMMENT '0未授权、1授权到期转待审',
  `club_id`        INT      DEFAULT NULL COMMENT '该明细授权的接收社团；为空时回退清单 club_id',
  `active_item_id` INT      DEFAULT NULL COMMENT '有效清单内为item_id，关闭后为空',
  `status`         TINYINT  NOT NULL DEFAULT 0 COMMENT '0待处理1已流转2已转待审3拒收待本人处理4不符合转捐条件',
  `created_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`     TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_list_item` (`list_id`,`item_id`),
  UNIQUE KEY `uk_departure_active` (`active_item_id`),
  KEY `idx_ditem_club` (`club_id`),
  CONSTRAINT `fk_ditem_list` FOREIGN KEY (`list_id`) REFERENCES `departure_list` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_ditem_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_ditem_club` FOREIGN KEY (`club_id`) REFERENCES `club` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_departure_item_authorized` CHECK (`authorized` IN (0, 1)),
  CONSTRAINT `ck_departure_item_status` CHECK (`status` BETWEEN 0 AND 4),
  CONSTRAINT `ck_departure_item_is_deleted` CHECK (`is_deleted` IN (0, 1)),
  CONSTRAINT `ck_departure_item_occupancy` CHECK (`active_item_id` IS NULL OR `active_item_id` = `item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='离校清单明细';

CREATE TABLE IF NOT EXISTS `donation` (
  `id`                     INT NOT NULL AUTO_INCREMENT,
  `item_id`                INT          NOT NULL COMMENT '捐赠物品',
  `donor_id`               INT          NOT NULL COMMENT '捐赠人',
  `club_id`                INT          NOT NULL COMMENT '接收社团',
  `departure_item_id`      INT          DEFAULT NULL COMMENT '离校自动转捐来源',
  `purpose`                VARCHAR(255) DEFAULT NULL COMMENT '用途说明',
  `status`                 TINYINT      NOT NULL DEFAULT 0 COMMENT '0待审1待收货2已入库3拒收4已撤销',
  `active_item_id`         INT          DEFAULT NULL COMMENT '进行中或已入库时为item_id，拒收撤销后置空',
  `reviewer_id`            INT          DEFAULT NULL COMMENT '社团审核人',
  `audit_remark`           VARCHAR(255) DEFAULT NULL COMMENT '拒收理由必填',
  `received_by`            INT          DEFAULT NULL COMMENT '实际收货登记人',
  `received_at`            DATETIME     DEFAULT NULL COMMENT '实际入库时间',
  `warehouse_ref`          VARCHAR(64)  DEFAULT NULL COMMENT '台账位置或登记号',
  `certificate_no`         VARCHAR(40)  DEFAULT NULL COMMENT '入库后生成的唯一凭证号',
  `certificate_token_hash` CHAR(64)     DEFAULT NULL COMMENT '验真令牌摘要',
  `certificate_status`     TINYINT      NOT NULL DEFAULT 0 COMMENT '0未到出证1待生成2可下载3失败',
  `certificate_path`       VARCHAR(255) DEFAULT NULL COMMENT '受控PDF相对路径',
  `created_at`             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`             TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_item` (`active_item_id`),
  UNIQUE KEY `uk_departure_item` (`departure_item_id`),
  UNIQUE KEY `uk_certificate` (`certificate_no`),
  KEY `idx_donation_club` (`club_id`,`status`),
  KEY `idx_donation_item` (`item_id`),
  CONSTRAINT `fk_donation_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_donation_donor` FOREIGN KEY (`donor_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_donation_club` FOREIGN KEY (`club_id`) REFERENCES `club` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_donation_departure` FOREIGN KEY (`departure_item_id`) REFERENCES `departure_item` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_donation_status` CHECK (`status` BETWEEN 0 AND 4),
  CONSTRAINT `ck_donation_certificate_status` CHECK (`certificate_status` BETWEEN 0 AND 3),
  CONSTRAINT `ck_donation_is_deleted` CHECK (`is_deleted` IN (0, 1)),
  CONSTRAINT `ck_donation_occupancy` CHECK ((`status` IN (0, 1, 2) AND `active_item_id` IS NOT NULL AND `active_item_id` = `item_id`)
                                    OR (`status` IN (3, 4) AND `active_item_id` IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='捐赠申请与入库';

-- 积分事务以唯一 event_key 去重，原子更新 user.credit_score = credit_score + delta，
-- 回读余额写入 balance_after。credit_log 和 oper_log 的业务记录只追加。
CREATE TABLE IF NOT EXISTS `credit_log` (
  `id`            INT NOT NULL AUTO_INCREMENT,
  `user_id`       INT          NOT NULL COMMENT '积分归属者',
  `biz_type`      VARCHAR(24)  NOT NULL COMMENT 'publish/finish/review/breach/report/appeal',
  `biz_id`        INT          NOT NULL COMMENT '关联单据ID',
  `rule_code`     VARCHAR(32)  NOT NULL COMMENT '本次计分规则',
  `delta`         INT          NOT NULL COMMENT '有正负号的变动值',
  `balance_after` INT          NOT NULL COMMENT '事务完成后的余额',
  `reason`        VARCHAR(255) NOT NULL COMMENT '变动依据',
  `event_key`     VARCHAR(100) NOT NULL COMMENT '同一事件同一用户的幂等键',
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`    TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_credit_event` (`event_key`),
  KEY `idx_credit_user` (`user_id`,`created_at`),
  CONSTRAINT `fk_credit_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_credit_log_is_deleted` CHECK (`is_deleted` = 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='积分流水';

CREATE TABLE IF NOT EXISTS `swap_group` (
  `id`                INT NOT NULL AUTO_INCREMENT,
  `group_no`          VARCHAR(32)  NOT NULL COMMENT '服务端生成的唯一组号',
  `campus`            VARCHAR(32)  NOT NULL COMMENT '同一校区',
  `status`            TINYINT      NOT NULL DEFAULT 0 COMMENT '0待三方确认1已锁定2待同场面交3完成4取消',
  `appointment_at`    DATETIME     DEFAULT NULL COMMENT '共同预约时间',
  `trade_place`       VARCHAR(100) DEFAULT NULL COMMENT '共同公共点位',
  `verify_token_hash` CHAR(64)     DEFAULT NULL COMMENT '组核销令牌摘要，不存明文',
  `verify_expires_at` DATETIME     DEFAULT NULL COMMENT '核销有效截止',
  `finished_at`       DATETIME     DEFAULT NULL COMMENT '统一完成时间',
  `cancel_reason`     VARCHAR(255) DEFAULT NULL COMMENT '撤销、物品不可用或未到场说明',
  `created_at`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`        TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_swap_no` (`group_no`),
  KEY `idx_swap_due` (`status`,`appointment_at`),
  CONSTRAINT `ck_swap_group_status` CHECK (`status` BETWEEN 0 AND 4),
  CONSTRAINT `ck_swap_group_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='三人换物组';

CREATE TABLE IF NOT EXISTS `review` (
  `id`            INT NOT NULL AUTO_INCREMENT,
  `order_id`      INT          DEFAULT NULL COMMENT '普通流转单',
  `swap_group_id` INT          DEFAULT NULL COMMENT '三人换物组，与order_id恰一非空',
  `from_user_id`  INT          NOT NULL COMMENT '评价人',
  `to_user_id`    INT          NOT NULL COMMENT '被评价人',
  `rating`        TINYINT      NOT NULL COMMENT '1—5星',
  `tags_json`     JSON         DEFAULT NULL COMMENT '字典标签数组',
  `content`       VARCHAR(500) DEFAULT NULL COMMENT '评价文字',
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`    TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_from` (`order_id`,`from_user_id`),
  UNIQUE KEY `uk_swap_from` (`swap_group_id`,`from_user_id`),
  KEY `idx_review_to` (`to_user_id`,`created_at`),
  CONSTRAINT `fk_review_order` FOREIGN KEY (`order_id`) REFERENCES `exchange_order` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_review_swap` FOREIGN KEY (`swap_group_id`) REFERENCES `swap_group` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_review_from` FOREIGN KEY (`from_user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_review_to` FOREIGN KEY (`to_user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_review_target` CHECK ((`order_id` IS NOT NULL) XOR (`swap_group_id` IS NOT NULL)),
  CONSTRAINT `ck_review_rating` CHECK (`rating` BETWEEN 1 AND 5),
  CONSTRAINT `ck_review_is_deleted` CHECK (`is_deleted` IN (0, 1)),
  CONSTRAINT `ck_review_participants` CHECK (`from_user_id` <> `to_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='履约评价';

CREATE TABLE IF NOT EXISTS `notify` (
  `id`          INT NOT NULL AUTO_INCREMENT,
  `user_id`     INT          NOT NULL COMMENT '接收人（逻辑关联 user.id）',
  `notify_type` VARCHAR(24)  NOT NULL COMMENT 'order/audit/credit/system/demand/chat/departure/swap',
  `biz_type`    VARCHAR(24)  DEFAULT NULL COMMENT '关联业务类型',
  `biz_id`      INT          DEFAULT NULL COMMENT '关联业务ID',
  `title`       VARCHAR(100) NOT NULL COMMENT '标题',
  `content`     VARCHAR(500) NOT NULL COMMENT '渲染后文案，不带真实身份',
  `event_key`   VARCHAR(100) NOT NULL COMMENT '业务事件与接收者唯一键',
  `is_read`     TINYINT      NOT NULL DEFAULT 0 COMMENT '0未读、1已读',
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`  TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notify_event` (`event_key`),
  KEY `idx_notify_user` (`user_id`,`is_read`,`created_at`),
  CONSTRAINT `ck_notify_is_read` CHECK (`is_read` IN (0, 1)),
  CONSTRAINT `ck_notify_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内通知';

CREATE TABLE IF NOT EXISTS `report` (
  `id`            INT NOT NULL AUTO_INCREMENT,
  `reporter_id`   INT          NOT NULL COMMENT '举报人',
  `target_type`   VARCHAR(24)  NOT NULL COMMENT 'item、demand、chat_message、user',
  `target_id`     INT          NOT NULL COMMENT '目标ID',
  `reason`        VARCHAR(500) NOT NULL COMMENT '举报理由',
  `evidence_json` JSON         DEFAULT NULL COMMENT '关联消息ID及必要证据引用',
  `status`        TINYINT      NOT NULL DEFAULT 0 COMMENT '0待处理1核查中2成立3不成立',
  `handler_id`    INT          DEFAULT NULL COMMENT '授权处理管理员',
  `action`        VARCHAR(32)  DEFAULT NULL COMMENT '下架、扣分、限制发布或封禁',
  `result`        VARCHAR(500) DEFAULT NULL COMMENT '处理依据与结果',
  `handled_at`    DATETIME     DEFAULT NULL COMMENT '核查结束时间',
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`    TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_report_status` (`status`,`created_at`),
  KEY `idx_target` (`target_type`,`target_id`),
  CONSTRAINT `fk_report_reporter` FOREIGN KEY (`reporter_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_report_handler` FOREIGN KEY (`handler_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_report_status` CHECK (`status` BETWEEN 0 AND 3),
  CONSTRAINT `ck_report_target_type` CHECK (`target_type` IN ('item', 'demand', 'chat_message', 'user')),
  CONSTRAINT `ck_report_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='举报';

CREATE TABLE IF NOT EXISTS `oper_log` (
  `id`            INT NOT NULL AUTO_INCREMENT,
  `operator_id`   INT           DEFAULT NULL COMMENT '操作人，系统任务为空（逻辑关联）',
  `operator_role` VARCHAR(16)   NOT NULL COMMENT 'student/club/admin/system',
  `operation`     VARCHAR(60)   NOT NULL COMMENT '状态变更、授权核查或导出动作',
  `biz_type`      VARCHAR(24)   DEFAULT NULL COMMENT '业务类型',
  `biz_id`        INT           DEFAULT NULL COMMENT '业务ID',
  `request_id`    VARCHAR(64)   NOT NULL COMMENT '链路追踪号',
  `ip`            VARCHAR(45)   DEFAULT NULL COMMENT '来源地址',
  `elapsed_ms`    INT           NOT NULL DEFAULT 0 COMMENT '耗时',
  `summary`       VARCHAR(1000) NOT NULL COMMENT '脱敏前后状态、结果及依据',
  `result_code`   INT           NOT NULL DEFAULT 0 COMMENT '执行结果',
  `created_at`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`    TINYINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_log_time` (`created_at`),
  KEY `idx_log_operator` (`operator_id`,`created_at`),
  KEY `idx_log_biz` (`biz_type`,`biz_id`),
  CONSTRAINT `ck_oper_log_operator_role` CHECK (`operator_role` IN ('student', 'club', 'admin', 'system')),
  CONSTRAINT `ck_oper_log_is_deleted` CHECK (`is_deleted` = 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作审计（不提供业务删除）';

CREATE TABLE IF NOT EXISTS `stat_daily` (
  `id`                      INT NOT NULL AUTO_INCREMENT,
  `stat_date`               DATE         NOT NULL COMMENT '按Asia/Shanghai归属日期',
  `campus`                  VARCHAR(32)  NOT NULL COMMENT '校区，ALL表示总计',
  `dimension`               VARCHAR(32)  NOT NULL DEFAULT 'total' COMMENT 'total/category/mode等',
  `dimension_key`           VARCHAR(64)  NOT NULL DEFAULT 'ALL' COMMENT '分类ID或模式值',
  `publish_count`           INT          NOT NULL DEFAULT 0 COMMENT '有效发布数',
  `complete_count`          INT          NOT NULL DEFAULT 0 COMMENT '已核销完成数',
  `donation_count`          INT          NOT NULL DEFAULT 0 COMMENT '实际入库数',
  `breach_count`            INT          NOT NULL DEFAULT 0 COMMENT '确认违约数',
  `demand_count`            INT          NOT NULL DEFAULT 0 COMMENT '有效求物数',
  `responded_count`         INT          NOT NULL DEFAULT 0 COMMENT '有有效响应的求物数',
  `response_seconds_sum`    BIGINT       NOT NULL DEFAULT 0 COMMENT '首次响应时长合计秒数',
  `appointment_count`       INT          NOT NULL DEFAULT 0 COMMENT '有效预约数',
  `appointment_complete_count` INT       NOT NULL DEFAULT 0 COMMENT '预约后完成数',
  `created_at`              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`              TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_date_campus` (`stat_date`,`campus`,`dimension`,`dimension_key`),
  CONSTRAINT `ck_stat_daily_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统计日表（可重算）';

-- 报名事务锁定活动行，检查报名状态及时间，并在 joined_count < quota 时原子加一。
-- 名额变更与 activity_join 同事务提交或回滚。
CREATE TABLE IF NOT EXISTS `activity` (
  `id`          INT NOT NULL AUTO_INCREMENT,
  `title`       VARCHAR(100)  NOT NULL COMMENT '活动标题',
  `creator_id`  INT           NOT NULL COMMENT '管理员或所属社团账号',
  `club_id`     INT           DEFAULT NULL COMMENT '社团发起活动归属',
  `campus`      VARCHAR(32)   NOT NULL COMMENT '校区',
  `location`    VARCHAR(100)  NOT NULL COMMENT '公共活动点',
  `start_at`    DATETIME      NOT NULL COMMENT '开始时间',
  `end_at`      DATETIME      NOT NULL COMMENT '结束时间',
  `quota`       INT           NOT NULL COMMENT '报名上限',
  `joined_count` INT          NOT NULL DEFAULT 0 COMMENT '有效报名人数，MySQL权威值',
  `status`      TINYINT       NOT NULL DEFAULT 0 COMMENT '0草稿1报名中2进行中3结束4取消',
  `description` VARCHAR(1000) DEFAULT NULL COMMENT '活动说明',
  `created_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`  TINYINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_activity_time` (`campus`,`status`,`start_at`),
  CONSTRAINT `fk_activity_creator` FOREIGN KEY (`creator_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_activity_club` FOREIGN KEY (`club_id`) REFERENCES `club` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_activity_quota` CHECK (`quota` > 0 AND `joined_count` BETWEEN 0 AND `quota`),
  CONSTRAINT `ck_activity_status` CHECK (`status` BETWEEN 0 AND 4),
  CONSTRAINT `ck_activity_is_deleted` CHECK (`is_deleted` IN (0, 1)),
  CONSTRAINT `ck_activity_times` CHECK (`end_at` > `start_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='集市活动';

CREATE TABLE IF NOT EXISTS `activity_join` (
  `id`          INT NOT NULL AUTO_INCREMENT,
  `activity_id` INT NOT NULL COMMENT '活动',
  `user_id`     INT NOT NULL COMMENT '报名学生',
  `item_id`     INT DEFAULT NULL COMMENT '关联参展物品',
  `status`      TINYINT NOT NULL DEFAULT 1 COMMENT '0取消、1有效',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`  TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_activity_user` (`activity_id`,`user_id`),
  KEY `idx_activity_item` (`item_id`),
  CONSTRAINT `fk_join_activity` FOREIGN KEY (`activity_id`) REFERENCES `activity` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_join_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_join_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_activity_join_status` CHECK (`status` IN (0, 1)),
  CONSTRAINT `ck_activity_join_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动报名';

CREATE TABLE IF NOT EXISTS `demand_match` (
  `id`           INT NOT NULL AUTO_INCREMENT,
  `demand_id`    INT          NOT NULL COMMENT '求物单',
  `item_id`      INT          NOT NULL COMMENT '响应或匹配物品',
  `supplier_id`  INT          NOT NULL COMMENT '持有者',
  `source`       TINYINT      NOT NULL DEFAULT 0 COMMENT '0主动响应、1系统匹配',
  `status`       TINYINT      NOT NULL DEFAULT 0 COMMENT '0已提醒1已查看2已发起流转3已满足4失效',
  `match_reason` VARCHAR(255) NOT NULL COMMENT '同课程、同规格、校区和时间等依据',
  `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`   TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_demand_item` (`demand_id`,`item_id`),
  KEY `idx_match_supplier` (`supplier_id`,`status`),
  CONSTRAINT `fk_match_demand` FOREIGN KEY (`demand_id`) REFERENCES `demand` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_match_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_match_supplier` FOREIGN KEY (`supplier_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_demand_match_source` CHECK (`source` IN (0, 1)),
  CONSTRAINT `ck_demand_match_status` CHECK (`status` BETWEEN 0 AND 4),
  CONSTRAINT `ck_demand_match_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='供给响应与匹配';

-- context_type/context_id 指向物品或求物单，由 Service 校验。
CREATE TABLE IF NOT EXISTS `chat_session` (
  `id`              INT NOT NULL AUTO_INCREMENT,
  `context_type`    VARCHAR(16)  NOT NULL COMMENT '上下文类型 item、demand',
  `context_id`      INT          NOT NULL COMMENT '关联物品或求物单，按类型逻辑关联',
  `user_low_id`     INT          NOT NULL COMMENT '参与者较小ID，约定写下即排序',
  `user_high_id`    INT          NOT NULL COMMENT '参与者较大ID',
  `status`          TINYINT      NOT NULL DEFAULT 1 COMMENT '0关闭、1开放',
  `last_message_at` DATETIME     DEFAULT NULL COMMENT '最近消息时间',
  `created_at`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`      TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_chat_pair` (`context_type`,`context_id`,`user_low_id`,`user_high_id`),
  KEY `idx_chat_time` (`last_message_at`),
  CONSTRAINT `fk_chat_low` FOREIGN KEY (`user_low_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_chat_high` FOREIGN KEY (`user_high_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_chat_order` CHECK (`user_low_id` < `user_high_id`),
  CONSTRAINT `ck_chat_session_status` CHECK (`status` IN (0, 1)),
  CONSTRAINT `ck_chat_session_context_type` CHECK (`context_type` IN ('item', 'demand')),
  CONSTRAINT `ck_chat_session_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='匿名会话';

CREATE TABLE IF NOT EXISTS `chat_member` (
  `id`                   INT NOT NULL AUTO_INCREMENT,
  `session_id`           INT          NOT NULL COMMENT '会话',
  `user_id`              INT          NOT NULL COMMENT '内部真实用户ID，不回传给对方',
  `alias`                VARCHAR(32)  NOT NULL COMMENT '会话内角色代号，如“校友A”',
  `last_read_message_id` INT          DEFAULT NULL COMMENT '最后已读消息ID，逻辑关联chat_message.id',
  `created_at`           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`           TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_chat_member` (`session_id`,`user_id`),
  KEY `idx_chat_user` (`user_id`,`session_id`),
  CONSTRAINT `fk_member_session` FOREIGN KEY (`session_id`) REFERENCES `chat_session` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_member_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_chat_member_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='会话成员';

CREATE TABLE IF NOT EXISTS `chat_message` (
  `id`                INT NOT NULL AUTO_INCREMENT,
  `session_id`        INT           NOT NULL COMMENT '会话',
  `sender_id`         INT           NOT NULL COMMENT '发送者内部ID',
  `client_message_id` VARCHAR(64)   NOT NULL COMMENT '客户端生成的去重标识',
  `content`           VARCHAR(1000) NOT NULL COMMENT '纯文字，输出转义',
  `status`            TINYINT       NOT NULL DEFAULT 1 COMMENT '0审核屏蔽、1正常',
  `created_at`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`        TINYINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_chat_client` (`session_id`,`sender_id`,`client_message_id`),
  KEY `idx_chat_message` (`session_id`,`id`),
  CONSTRAINT `fk_message_session` FOREIGN KEY (`session_id`) REFERENCES `chat_session` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_message_sender` FOREIGN KEY (`sender_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_chat_message_status` CHECK (`status` IN (0, 1)),
  CONSTRAINT `ck_chat_message_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='私聊消息';

CREATE TABLE IF NOT EXISTS `chat_block` (
  `id`              INT NOT NULL AUTO_INCREMENT,
  `user_id`         INT      NOT NULL COMMENT '屏蔽发起人',
  `blocked_user_id` INT      NOT NULL COMMENT '被屏蔽用户，接口由会话推导',
  `status`          TINYINT  NOT NULL DEFAULT 1 COMMENT '0解除、1屏蔽',
  `created_at`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`      TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_block_pair` (`user_id`,`blocked_user_id`),
  CONSTRAINT `fk_block_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_block_target` FOREIGN KEY (`blocked_user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_block_self` CHECK (`user_id` <> `blocked_user_id`),
  CONSTRAINT `ck_chat_block_status` CHECK (`status` IN (0, 1)),
  CONSTRAINT `ck_chat_block_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='私聊屏蔽';

-- 三条成员记录、闭环和占位释放由 Service 在同一事务内校验及推进。
CREATE TABLE IF NOT EXISTS `swap_member` (
  `id`              INT NOT NULL AUTO_INCREMENT,
  `group_id`        INT      NOT NULL COMMENT '换物组',
  `user_id`         INT      NOT NULL COMMENT '成员',
  `give_item_id`    INT      NOT NULL COMMENT '本人交出物品',
  `receive_item_id` INT      NOT NULL COMMENT '从组内另一人接收的物品',
  `confirmed`       TINYINT  NOT NULL DEFAULT 0 COMMENT '0未确认、1已确认加入闭环',
  `appointment_ok`  TINYINT  NOT NULL DEFAULT 0 COMMENT '0未确认共同预约、1已确认',
  `arrived_at`      DATETIME DEFAULT NULL COMMENT '到场确认时间',
  `verified_at`     DATETIME DEFAULT NULL COMMENT '交接确认时间',
  `active_item_id`  INT      DEFAULT NULL COMMENT '候选或进行中为交出物品ID，取消完成后为空',
  `created_at`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`      TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_swap_user` (`group_id`,`user_id`),
  UNIQUE KEY `uk_swap_give` (`group_id`,`give_item_id`),
  UNIQUE KEY `uk_swap_active` (`active_item_id`),
  CONSTRAINT `fk_sm_group` FOREIGN KEY (`group_id`) REFERENCES `swap_group` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_sm_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_sm_give` FOREIGN KEY (`give_item_id`) REFERENCES `item` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_sm_receive` FOREIGN KEY (`receive_item_id`) REFERENCES `item` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_swap_diff` CHECK (`give_item_id` <> `receive_item_id`),
  CONSTRAINT `ck_swap_member_confirmed` CHECK (`confirmed` IN (0, 1)),
  CONSTRAINT `ck_swap_member_appointment_ok` CHECK (`appointment_ok` IN (0, 1)),
  CONSTRAINT `ck_swap_member_is_deleted` CHECK (`is_deleted` IN (0, 1)),
  CONSTRAINT `ck_swap_member_occupancy` CHECK (`active_item_id` IS NULL OR `active_item_id` = `give_item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='三人换物成员';

CREATE TABLE IF NOT EXISTS `favorite` (
  `id`         INT NOT NULL AUTO_INCREMENT,
  `user_id`    INT      NOT NULL COMMENT '收藏者',
  `item_id`    INT      NOT NULL COMMENT '收藏物品',
  `status`     TINYINT  NOT NULL DEFAULT 1 COMMENT '0已取消、1收藏中',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted` TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_favorite` (`user_id`,`item_id`),
  KEY `idx_favorite_user` (`user_id`,`status`),
  CONSTRAINT `fk_fav_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_fav_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_favorite_status` CHECK (`status` IN (0, 1)),
  CONSTRAINT `ck_favorite_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物品收藏';

CREATE TABLE IF NOT EXISTS `credit_appeal` (
  `id`              INT NOT NULL AUTO_INCREMENT,
  `credit_log_id`   INT          NOT NULL COMMENT '被申诉流水',
  `user_id`         INT          NOT NULL COMMENT '申诉人',
  `reason`          VARCHAR(500) NOT NULL COMMENT '理由',
  `status`          TINYINT      NOT NULL DEFAULT 0 COMMENT '0待审、1成立、2驳回',
  `reviewer_id`     INT          DEFAULT NULL COMMENT '管理员',
  `result`          VARCHAR(500) DEFAULT NULL COMMENT '复核结论',
  `reversal_log_id` INT          DEFAULT NULL COMMENT '成立时对应冲正流水，不改原流水',
  `created_at`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`      TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_credit_appeal` (`credit_log_id`),
  KEY `idx_appeal_status` (`status`,`created_at`),
  CONSTRAINT `fk_appeal_log` FOREIGN KEY (`credit_log_id`) REFERENCES `credit_log` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_appeal_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_appeal_reviewer` FOREIGN KEY (`reviewer_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_appeal_reversal` FOREIGN KEY (`reversal_log_id`) REFERENCES `credit_log` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_credit_appeal_status` CHECK (`status` BETWEEN 0 AND 2),
  CONSTRAINT `ck_credit_appeal_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='积分申诉';

CREATE TABLE IF NOT EXISTS `skill_invitation` (
  `id`              INT NOT NULL AUTO_INCREMENT,
  `from_user_id`    INT      NOT NULL COMMENT '发起人',
  `to_user_id`      INT      NOT NULL COMMENT '被邀约者',
  `offer_skill_id`  INT      NOT NULL COMMENT '发起人提供的技能',
  `target_skill_id` INT      NOT NULL COMMENT '对方提供的技能',
  `status`          TINYINT  NOT NULL DEFAULT 0 COMMENT '0待回应1已接受2完成3拒绝4取消',
  `from_finished`   TINYINT  NOT NULL DEFAULT 0 COMMENT '0未确认完成、1确认完成',
  `to_finished`     TINYINT  NOT NULL DEFAULT 0 COMMENT '0未确认完成、1确认完成',
  `finished_at`     DATETIME DEFAULT NULL COMMENT '双方确认完成时间',
  `created_at`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`      TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_invitation_user` (`to_user_id`,`status`),
  KEY `idx_invitation_from` (`from_user_id`,`status`),
  CONSTRAINT `fk_inv_from` FOREIGN KEY (`from_user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_inv_to` FOREIGN KEY (`to_user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_inv_offer` FOREIGN KEY (`offer_skill_id`) REFERENCES `skill` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_inv_target` FOREIGN KEY (`target_skill_id`) REFERENCES `skill` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_skill_invitation_status` CHECK (`status` BETWEEN 0 AND 4),
  CONSTRAINT `ck_skill_invitation_from_finished` CHECK (`from_finished` IN (0, 1)),
  CONSTRAINT `ck_skill_invitation_to_finished` CHECK (`to_finished` IN (0, 1)),
  CONSTRAINT `ck_skill_invitation_is_deleted` CHECK (`is_deleted` IN (0, 1)),
  CONSTRAINT `ck_skill_invitation_participants` CHECK (`from_user_id` <> `to_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='技能邀约';

CREATE TABLE IF NOT EXISTS `sys_dict` (
  `id`         INT NOT NULL AUTO_INCREMENT,
  `dict_type`  VARCHAR(32)  NOT NULL COMMENT 'condition、campus、place、credit_rule、credit_level等',
  `dict_code`  VARCHAR(64)  NOT NULL COMMENT '类型内唯一编码',
  `label`      VARCHAR(100) NOT NULL COMMENT '显示名称',
  `value_json` JSON         DEFAULT NULL COMMENT '分值、等级阈值、点位所属校区等结构化值',
  `status`     TINYINT      NOT NULL DEFAULT 1 COMMENT '0停用、1启用',
  `sort_no`    INT          NOT NULL DEFAULT 0 COMMENT '排序',
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted` TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict` (`dict_type`,`dict_code`),
  KEY `idx_dict_status` (`dict_type`,`status`),
  CONSTRAINT `ck_sys_dict_status` CHECK (`status` IN (0, 1)),
  CONSTRAINT `ck_sys_dict_is_deleted` CHECK (`is_deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务字典与规则';

-- 业务操作与唯一事件同事务提交，投递在事务外执行。
CREATE TABLE IF NOT EXISTS `notify_outbox` (
  `id`            INT NOT NULL AUTO_INCREMENT,
  `event_key`     VARCHAR(100) NOT NULL COMMENT '事件与接收者唯一标识',
  `user_id`       INT          NOT NULL COMMENT '接收人，逻辑关联user.id',
  `notify_type`   VARCHAR(24)  NOT NULL COMMENT '通知类型',
  `biz_type`      VARCHAR(24)  NOT NULL COMMENT '业务类型',
  `biz_id`        INT          NOT NULL COMMENT '业务ID',
  `payload_json`  JSON         NOT NULL COMMENT '脱敏模板参数',
  `status`        TINYINT      NOT NULL DEFAULT 0 COMMENT '0待投递1成功2重试3人工处理',
  `retry_count`   INT          NOT NULL DEFAULT 0 COMMENT '失败次数',
  `next_retry_at` DATETIME     DEFAULT NULL COMMENT '下次处理时间',
  `last_error`    VARCHAR(255) DEFAULT NULL COMMENT '脱敏失败原因',
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`    TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_outbox_event` (`event_key`),
  KEY `idx_outbox_due` (`status`,`next_retry_at`),
  CONSTRAINT `ck_notify_outbox_status` CHECK (`status` BETWEEN 0 AND 3),
  CONSTRAINT `ck_notify_outbox_is_deleted` CHECK (`is_deleted` = 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='可靠通知任务';

-- 同一用户、接口及请求键由唯一键裁决，业务事务成功后回填脱敏结果。
CREATE TABLE IF NOT EXISTS `idempotency_record` (
  `id`            INT NOT NULL AUTO_INCREMENT,
  `user_id`       INT         NOT NULL COMMENT '发起用户',
  `api_key`       VARCHAR(80) NOT NULL COMMENT '接口规范标识',
  `request_key`   VARCHAR(64) NOT NULL COMMENT '请求头 Idempotency-Key',
  `request_hash`  CHAR(64)    NOT NULL COMMENT '规范化参数摘要，不保存密码和消息原文',
  `status`        TINYINT     NOT NULL DEFAULT 0 COMMENT '0处理中、1成功、2失败',
  `response_json` JSON        DEFAULT NULL COMMENT '脱敏业务结果，不保存验证码、明文密码或核销密钥',
  `expires_at`    DATETIME    NOT NULL COMMENT '请求幂等记录保留截止',
  `created_at`    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`    TINYINT     NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_idempotency` (`user_id`,`api_key`,`request_key`),
  KEY `idx_idempotency_expire` (`expires_at`),
  CONSTRAINT `fk_idem_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_idempotency_record_status` CHECK (`status` BETWEEN 0 AND 2),
  CONSTRAINT `ck_idempotency_record_is_deleted` CHECK (`is_deleted` = 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='写请求幂等记录';

-- 第十一章迁移元数据。
CREATE TABLE IF NOT EXISTS `schema_version` (
  `version`      VARCHAR(32)  NOT NULL,
  `script_name`  VARCHAR(128) NOT NULL,
  `installed_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='已执行的数据库迁移';

INSERT INTO `schema_version` (`version`, `script_name`) VALUES ('V001', 'schema.sql')
ON DUPLICATE KEY UPDATE `version` = `schema_version`.`version`;

INSERT INTO `schema_version` (`version`, `script_name`) VALUES ('V003', 'schema.sql')
ON DUPLICATE KEY UPDATE `version` = `schema_version`.`version`;
