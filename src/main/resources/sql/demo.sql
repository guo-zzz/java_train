-- 仅在隔离演示库执行。先在同一连接设置 @demo_bcrypt，未提供有效摘要或库已有用户时跳过。
-- 在 schema.sql、data.sql 之后运行。请勿使用生产凭据。
SET NAMES utf8mb4;
SET SESSION time_zone = '+08:00';
START TRANSACTION;
SET @ready = (SELECT COUNT(*)=0 FROM user)
    AND REGEXP_LIKE(CONVERT(@demo_bcrypt USING utf8mb4),'^[$]2[aby][$](10|11|12)[$][./A-Za-z0-9]{53}$','c');
SET @club = (SELECT MIN(id) FROM club WHERE campus='main' AND status=1);
INSERT INTO user (id,username,public_alias,password_hash,email,role,campus,club_id,verify_status)
SELECT id,account,alias_name,@demo_bcrypt,CONCAT(account,'@example.test'),kind,'main',
       IF(kind='club',@club,NULL),3
FROM (VALUES ROW(101,'demo_a','松风','student'),ROW(102,'demo_b','山茶','student'),
    ROW(103,'demo_c','晴川','student'),ROW(104,'demo_admin','审核员','admin'),
    ROW(105,'demo_club','校园公益社','club')) AS seed(id,account,alias_name,kind)
WHERE @ready;

INSERT INTO item (id,owner_id,category_id,title,spec_key,condition_level,trade_mode,expect_item,price,campus,status)
SELECT id,owner,11,title,spec,'like90',IF(price IS NULL,'exchange','consign'),wish,price,'main',1
FROM (VALUES ROW(201,101,'高等数学上册','第七版','大学物理上册',NULL),
    ROW(202,102,'大学物理上册','第三版','线性代数教材',NULL),
    ROW(203,103,'线性代数教材','第六版','高等数学上册',NULL),
    ROW(204,102,'数学分析习题集','第二版',NULL,16.00),
    ROW(205,103,'大学英语读写教程','第四版',NULL,12.00)) AS seed(id,owner,title,spec,wish,price)
WHERE @ready;

INSERT INTO skill (user_id,name,skill_type,proficiency,description)
SELECT owner,'摄影入门',direction,level_text,note FROM (VALUES
    ROW(101,0,'熟练','周末在图书馆门前练习构图和用光。'),
    ROW(102,1,'初学','希望学习拍摄社团活动照片。')) AS seed(owner,direction,level_text,note)
WHERE @ready;
INSERT INTO demand (user_id,demand_type,category_id,title,spec_key,campus,deadline,status)
SELECT 101,1,11,'求购数学分析习题集','第二版','main',NOW()+INTERVAL 10 DAY,0 WHERE @ready;
INSERT INTO activity (title,creator_id,club_id,campus,location,start_at,end_at,quota,status)
SELECT '周末教材交换集市',105,@club,'main','图书馆前坪',NOW()+INTERVAL 5 DAY,NOW()+INTERVAL 6 DAY,30,1 WHERE @ready;

-- 五笔历史成交同时供市场价和看板演示，按实际成交日期保留统计。
INSERT INTO item (id,owner_id,category_id,title,spec_key,condition_level,trade_mode,price,campus,status)
SELECT 300+n,102,11,'数学分析习题集','第二版','like90','consign',12+n,'main',3
FROM (VALUES ROW(1),ROW(2),ROW(3),ROW(4),ROW(5)) AS seed(n) WHERE @ready;
INSERT INTO exchange_order (order_no,item_id,from_user_id,to_user_id,trade_mode,agreed_price,order_status,created_at,finished_at)
SELECT CONCAT('DEMO-',id),id,103,102,'consign',price,3,NOW()-INTERVAL 8 DAY,NOW()-INTERVAL 7 DAY
FROM item WHERE id BETWEEN 301 AND 305 AND @ready;
INSERT INTO stat_daily (stat_date,campus,dimension,dimension_key,complete_count)
SELECT DATE(o.finished_at),IF(s.all_campuses=1,'ALL',i.campus),d.kind,
       CASE d.kind WHEN 'total' THEN 'ALL' WHEN 'mode' THEN o.trade_mode ELSE CAST(i.category_id AS CHAR) END,
       COUNT(*)
FROM exchange_order o JOIN item i ON i.id=o.item_id
CROSS JOIN (VALUES ROW(0),ROW(1)) AS s(all_campuses)
CROSS JOIN (VALUES ROW('total'),ROW('category'),ROW('mode')) AS d(kind)
WHERE @ready AND o.order_no=CONCAT('DEMO-',i.id) AND i.id BETWEEN 301 AND 305 AND o.order_status=3
GROUP BY 1,2,3,4;
COMMIT;
SELECT IF(@ready,'demo loaded','skipped: users exist or invalid @demo_bcrypt') AS demo_result;
SET @demo_bcrypt=NULL;
