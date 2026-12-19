-- Fresh local QA only. Apply after demo.sql, once per disposable schema.
INSERT INTO demand(user_id,demand_type,category_id,title,spec_key,campus,deadline,status)
SELECT 101,1,11,CONCAT('分页测试教材',n),CONCAT('QA-',n),'main',NOW()+INTERVAL 7 DAY,0
FROM (VALUES ROW(1),ROW(2),ROW(3),ROW(4),ROW(5),ROW(6),ROW(7),ROW(8),ROW(9),ROW(10),ROW(11),ROW(12),ROW(13),ROW(14),ROW(15),ROW(16),ROW(17),ROW(18),ROW(19),ROW(20)) AS fixtures(n);
