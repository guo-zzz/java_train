-- V003：离校清单从整单授权改为逐件授权。
-- 新库直接执行 schema.sql 即包含本列；本脚本供 V001/V002 存量库增量执行。
USE `campus_loop`;
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
SET SESSION time_zone = '+08:00';

ALTER TABLE `departure_item`
  ADD COLUMN `club_id` INT DEFAULT NULL COMMENT '该明细授权的接收社团；为空时回退清单 club_id' AFTER `authorized`,
  ADD KEY `idx_ditem_club` (`club_id`),
  ADD CONSTRAINT `fk_ditem_club` FOREIGN KEY (`club_id`) REFERENCES `club` (`id`)
    ON DELETE RESTRICT ON UPDATE RESTRICT;

-- 旧数据回读：原清单级授权社团回填到已授权明细；未授权明细保持空值。
UPDATE `departure_item` d
JOIN `departure_list` l ON l.`id` = d.`list_id`
SET d.`club_id` = l.`club_id`
WHERE d.`authorized` = 1 AND d.`club_id` IS NULL AND l.`club_id` IS NOT NULL;

INSERT INTO `schema_version` (`version`, `script_name`)
VALUES ('V003', 'migration/V003__departure_item_club.sql')
ON DUPLICATE KEY UPDATE `version` = `schema_version`.`version`;
