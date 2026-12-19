-- Run only in an empty, disposable QA database after schema.sql and data.sql.
-- Set @qa_bcrypt on this connection to a generated BCrypt digest for the three QA accounts.
SET NAMES utf8mb4;
SET SESSION time_zone = '+08:00';

INSERT INTO user (id, username, public_alias, password_hash, email, student_no, real_name, phone, role, campus, club_id, verify_status)
VALUES
    (601, 'ui_student', '青松-A7', @qa_bcrypt, 'ui_student@example.test', 'QA601', 'QA-private-real-name', 'QA-private-phone', 'student', 'main', NULL, 3),
    (602, 'ui_admin', '山岚-B2', @qa_bcrypt, 'ui_admin@example.test', NULL, NULL, NULL, 'admin', 'main', NULL, 3),
    (603, 'ui_club', '雪松-C9', @qa_bcrypt, 'ui_club@example.test', NULL, NULL, NULL, 'club', 'main', (SELECT MIN(id) FROM club), 3);

INSERT INTO item (id, owner_id, category_id, title, spec_key, condition_level, trade_mode, price, campus, status, description)
VALUES
    (701, 601, 11, '教材 <b>安全渲染</b>', '习题版', 'like90', 'consign', 12.50, 'main', 1, '<img src=bad>'),
    (702, 601, 12, '校园实验教材', '第二版', 'like99', 'consign', 10, 'main', 1, NULL),
    (703, 601, 11, '待审教材', '第三版', 'like99', 'consign', 20, 'main', 0, NULL);
INSERT INTO item_image (item_id, file_path, sort_no)
VALUES (701, 'upload/item/202612/123456789012345678901234567890ab.jpg', 0);

INSERT INTO notify (id, user_id, notify_type, title, content, biz_type, biz_id, event_key)
VALUES (801, 601, 'system', '验收通知 <em>纯文本</em>', '<img src=bad>', 'item', 701, 'qa:ui:801');

INSERT INTO stat_daily (stat_date, campus, dimension, dimension_key, publish_count, complete_count, donation_count, demand_count)
VALUES
    (CURRENT_DATE, 'ALL', 'total', 'ALL', 7, 4, 2, 3),
    (CURRENT_DATE, 'main', 'total', 'ALL', 5, 3, 1, 2),
    (CURRENT_DATE, 'ALL', 'mode', 'exchange', 5, 0, 0, 0),
    (CURRENT_DATE, 'ALL', 'mode', 'consign', 2, 0, 0, 0);
