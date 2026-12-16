-- 详细设计 DDD V1.4 第五章基础数据。先执行 schema.sql。
USE `campus_loop`;
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
SET SESSION time_zone = '+08:00';
SET SESSION foreign_key_checks = 1;

START TRANSACTION;

-- 串行化初始化，保留首次运行后运营人员的修改。
SELECT `version` INTO @campus_loop_seed_lock
FROM `schema_version` WHERE `version` = 'V001' FOR UPDATE;
SELECT NOT EXISTS (SELECT 1 FROM `schema_version` WHERE `version` = 'V002')
INTO @campus_loop_seed_pending;

-- 校区、成色、面交点、积分规则与信用等级。
INSERT INTO `sys_dict` (`dict_type`, `dict_code`, `label`, `value_json`, `sort_no`)
SELECT seed.dict_type, seed.dict_code, seed.label, seed.value_json, seed.sort_no
FROM (VALUES
  ROW ('campus','main','校本部',   NULL, 10),
  ROW ('campus','south','南校区',  NULL, 20),
  ROW ('campus','rail','铁道校区', NULL, 30),
  ROW ('campus','xy','湘雅校区',   NULL, 40),
  ROW ('condition','new','全新',NULL, 10),
  ROW ('condition','like99','99新',NULL, 20),
  ROW ('condition','like90','九成新',NULL, 30),
  ROW ('condition','like70','七成新',NULL, 40),
  ROW ('condition','worn','有明显使用痕迹',NULL, 50),
  ROW ('place','lib_main','图书馆一楼大厅',   JSON_OBJECT('campus','main'),  10),
  ROW ('place','canteen2_main','第二食堂门口', JSON_OBJECT('campus','main'),  20),
  ROW ('place','gym_main','体育馆前台',       JSON_OBJECT('campus','main'),  30),
  ROW ('place','lib_south','南校区图书馆大厅', JSON_OBJECT('campus','south'), 40),
  ROW ('credit_rule','publish',  '发布物品',   JSON_OBJECT('delta', 2),   10),
  ROW ('credit_rule','complete', '完成流转',   JSON_OBJECT('delta', 5),   20),
  ROW ('credit_rule','good_review','收到好评', JSON_OBJECT('delta', 3,'minRating',4), 30),
  ROW ('credit_rule','no_show',  '爽约',       JSON_OBJECT('delta', -10), 40),
  ROW ('credit_rule','report_valid','举报成立',JSON_OBJECT('delta', -15), 50),
  ROW ('credit_level','excellent','优秀', JSON_OBJECT('min',120,'max',null), 10),
  ROW ('credit_level','good',     '良好', JSON_OBJECT('min', 90,'max',120),  20),
  ROW ('credit_level','normal',   '一般', JSON_OBJECT('min', 60,'max', 90),  30),
  ROW ('credit_level','limited',  '受限', JSON_OBJECT('min',null,'max', 60), 40)
) AS seed (dict_type, dict_code, label, value_json, sort_no)
WHERE @campus_loop_seed_pending = 1
ON DUPLICATE KEY UPDATE `id` = `sys_dict`.`id`;

-- 固定分类 ID 只用于首次插入。遇到已有同名分类时复用其 ID。
INSERT INTO `category` (`id`, `parent_id`, `name`, `sort_no`)
SELECT seed.id, NULL, seed.name, seed.sort_no
FROM (VALUES
  ROW (1,NULL,'教材书籍',10), ROW (2,NULL,'电子数码',20), ROW (3,NULL,'生活用品',30),
  ROW (4,NULL,'文体用品',40), ROW (5,NULL,'代步工具',50), ROW (6,NULL,'学习资料',60),
  ROW (7,NULL,'服饰箱包',70), ROW (8,NULL,'其他',99)
) AS seed (id, parent_id, name, sort_no)
WHERE @campus_loop_seed_pending = 1
  AND NOT EXISTS (
    SELECT 1 FROM `category` AS existing
    WHERE existing.`parent_id` IS NULL AND existing.`name` = seed.name
  );

INSERT INTO `category` (`id`, `parent_id`, `name`, `sort_no`)
SELECT seed.id, parent.`id`, seed.name, seed.sort_no
FROM (VALUES
  ROW (11,'教材书籍','公共课教材',10), ROW (12,'教材书籍','专业课教材',20), ROW (13,'教材书籍','考研用书',30),
  ROW (21,'电子数码','手机与配件',10), ROW (22,'电子数码','电脑与配件',20), ROW (23,'电子数码','耳机与音箱',30),
  ROW (61,'学习资料','课堂笔记',10), ROW (62,'学习资料','真题与题库',20)
) AS seed (id, parent_name, name, sort_no)
JOIN `category` AS parent ON parent.`parent_id` IS NULL AND parent.`name` = seed.parent_name
WHERE @campus_loop_seed_pending = 1
  AND NOT EXISTS (
    SELECT 1 FROM `category` AS existing
    WHERE existing.`parent_id` = parent.`id` AND existing.`name` = seed.name
  );

INSERT INTO `course` (`course_code`, `name`, `major`, `campus`, `spec_hint`)
SELECT seed.course_code, seed.name, seed.major, seed.campus, seed.spec_hint
FROM (VALUES
  ROW ('CS101','高级程序设计实践','计算机类','main','Java 教材以课程指定版次为准'),
  ROW ('CS201','数据结构与算法','计算机类','main','教材版次与实验指导书配套'),
  ROW ('MA101','高等数学（上）','通识','main','按学期指定版本，注意上下册'),
  ROW ('PE100','大学体育','通识','south','器材按任课教师要求自备')
) AS seed (course_code, name, major, campus, spec_hint)
WHERE @campus_loop_seed_pending = 1
ON DUPLICATE KEY UPDATE `id` = `course`.`id`;

INSERT INTO `club` (`name`, `campus`, `accept_scope`, `contact_hint`, `status`)
SELECT seed.name, seed.campus, seed.accept_scope, seed.contact_hint, seed.status
FROM (VALUES
  ROW ('绿色循环社','main','接收教材、学习资料、生活用品；不接收电子数码与贴身衣物','社团办公室（工作日 14:00—17:00）',1),
  ROW ('爱心助学社','south','接收教材与文体用品；破损严重或缺件物品不接收','体育馆北侧值班室',1)
) AS seed (name, campus, accept_scope, contact_hint, status)
WHERE @campus_loop_seed_pending = 1
ON DUPLICATE KEY UPDATE `id` = `club`.`id`;

INSERT INTO `item_template`
    (`name`, `category_id`, `course_id`, `title`, `spec_key`, `accessory_hint`, `status`, `checked_at`)
SELECT seed.name, child.`id`, course.`id`, seed.title, seed.spec_key, seed.accessory_hint, 1, NOW()
FROM (VALUES
  ROW ('高等数学教材', '教材书籍', '公共课教材', 'MA101', '高等数学（上）教材',
       '课程指定版次（含上册）', '核对随书光盘与课后习题册是否齐全'),
  ROW ('Java 实训教材', '教材书籍', '专业课教材', 'CS101', '高级程序设计实践教材',
       '课程指定版次', '核对实验指导书与代码打包要求')
) AS seed (name, parent_name, category_name, course_code, title, spec_key, accessory_hint)
JOIN `category` AS parent ON parent.`parent_id` IS NULL AND parent.`name` = seed.parent_name
JOIN `category` AS child ON child.`parent_id` = parent.`id` AND child.`name` = seed.category_name
JOIN `course` ON course.`course_code` = seed.course_code
WHERE @campus_loop_seed_pending = 1
  AND NOT EXISTS (
    SELECT 1 FROM `item_template` AS existing
    WHERE existing.`name` = seed.name AND existing.`category_id` = child.`id`
      AND existing.`course_id` = course.`id`
  );

-- 部署连接可传入管理员 BCrypt 摘要。只创建缺失账号。
INSERT INTO `user`
    (`username`, `public_alias`, `password_hash`, `email`, `real_name`,
     `role`, `campus`, `club_id`, `verify_status`, `status`)
SELECT 'admin', '管理员账号',
       CASE WHEN REGEXP_LIKE(CONVERT(@campus_loop_admin_bcrypt USING utf8mb4),
            '^[$]2[aby][$](0[4-9]|[12][0-9]|3[01])[$][./A-Za-z0-9]{53}$', 'c')
            THEN @campus_loop_admin_bcrypt END,
       'admin@example.edu.cn', '系统管理员', 'admin', 'main', NULL, 3, 1
WHERE @campus_loop_admin_bcrypt IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `user` WHERE `username` = 'admin');

-- 演示账号独立启用，只在演示环境注入对应的 BCrypt 摘要。
INSERT INTO `user`
    (`username`, `public_alias`, `password_hash`, `email`, `real_name`,
     `role`, `campus`, `club_id`, `verify_status`, `status`)
SELECT 'demo_student', '演示学生',
       CASE WHEN REGEXP_LIKE(CONVERT(@campus_loop_demo_student_bcrypt USING utf8mb4),
            '^[$]2[aby][$](0[4-9]|[12][0-9]|3[01])[$][./A-Za-z0-9]{53}$', 'c')
            THEN @campus_loop_demo_student_bcrypt END,
       'demo.student@example.edu.cn', NULL, 'student', 'main', NULL, 3, 1
WHERE @campus_loop_demo_student_bcrypt IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `user` WHERE `username` = 'demo_student');

INSERT INTO `user`
    (`username`, `public_alias`, `password_hash`, `email`, `real_name`,
     `role`, `campus`, `club_id`, `verify_status`, `status`)
SELECT 'demo_club', '演示社团',
       CASE WHEN REGEXP_LIKE(CONVERT(@campus_loop_demo_club_bcrypt USING utf8mb4),
            '^[$]2[aby][$](0[4-9]|[12][0-9]|3[01])[$][./A-Za-z0-9]{53}$', 'c')
            THEN @campus_loop_demo_club_bcrypt END,
       'demo.club@example.edu.cn', NULL, 'club', 'main',
       (SELECT `id` FROM `club` WHERE `name` = '绿色循环社' AND `campus` = 'main'), 3, 1
WHERE @campus_loop_demo_club_bcrypt IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `user` WHERE `username` = 'demo_club');

INSERT INTO `schema_version` (`version`, `script_name`) VALUES ('V002', 'data.sql')
ON DUPLICATE KEY UPDATE `version` = `schema_version`.`version`;

COMMIT;
