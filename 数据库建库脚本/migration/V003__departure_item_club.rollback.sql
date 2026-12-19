-- V003 回退：仅用于发布回滚。执行前先备份数据库。
-- 逐件授权社团无法无损还原为清单级单值；先存档明细社团再移除列。
USE `campus_loop`;
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `departure_item_club_backup` AS
SELECT `id`, `list_id`, `item_id`, `club_id` FROM `departure_item` WHERE `club_id` IS NOT NULL;

ALTER TABLE `departure_item`
  DROP FOREIGN KEY `fk_ditem_club`,
  DROP KEY `idx_ditem_club`,
  DROP COLUMN `club_id`;

DELETE FROM `schema_version` WHERE `version` = 'V003';
