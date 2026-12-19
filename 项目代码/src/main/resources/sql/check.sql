-- V1.1.1 只读核对。先在客户端选择目标库。前两组为结构信息，此后均应为空。
SELECT DATABASE() AS current_schema, COUNT(DISTINCT table_name) AS expected_34,
       COUNT(*) AS expected_420
FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name IN
('club','user','category','course','item_template','item',
'item_image','skill','demand','exchange_order','departure_list','departure_item',
'donation','credit_log','swap_group','review','notify','report',
'oper_log','stat_daily','activity','activity_join','demand_match','chat_session',
'chat_member','chat_message','chat_block','swap_member','favorite','credit_appeal',
'skill_invitation','sys_dict','notify_outbox','idempotency_record');
SELECT version,script_name FROM schema_version ORDER BY version;

-- 同一物品只能有一个有效占用。双向检查缺锁、错锁及孤立锁。
WITH claims AS (
    SELECT item_id,'order' AS kind,id AS ref FROM exchange_order WHERE is_deleted=0 AND order_status IN (0,1,2)
    UNION ALL
    SELECT offer_item_id,'order',id FROM exchange_order WHERE is_deleted=0 AND order_status IN (0,1,2) AND offer_item_id IS NOT NULL
    UNION ALL
    SELECT item_id,'donation',id FROM donation WHERE is_deleted=0 AND status IN (0,1)
    UNION ALL
    SELECT m.give_item_id,'swap',g.id FROM swap_group g JOIN swap_member m ON m.group_id=g.id
    WHERE g.is_deleted=0 AND g.status IN (1,2)
)
SELECT c.item_id,c.kind,c.ref,'missing_or_wrong_lock' AS problem FROM claims c
LEFT JOIN item i ON i.id=c.item_id
WHERE i.id IS NULL OR i.status<>2 OR i.is_deleted<>0 OR NOT (i.lock_type <=> c.kind AND i.lock_ref_id <=> c.ref)
UNION ALL
SELECT i.id,i.lock_type,i.lock_ref_id,'orphan_lock' FROM item i LEFT JOIN claims c
ON c.item_id=i.id AND i.lock_type=c.kind AND i.lock_ref_id=c.ref
WHERE (i.status=2 OR i.lock_type IS NOT NULL) AND c.item_id IS NULL;
SELECT owner_id,COUNT(*) AS occupied FROM item WHERE is_deleted=0 AND status IN (0,1,2)
GROUP BY owner_id HAVING COUNT(*)>10;
SELECT a.id,a.joined_count,COUNT(j.id) AS actual FROM activity a LEFT JOIN activity_join j
ON a.id=j.activity_id AND j.is_deleted=0 AND j.status=1
WHERE a.is_deleted=0 GROUP BY a.id,a.joined_count,a.quota
HAVING COUNT(j.id)<>a.joined_count OR COUNT(j.id)>a.quota;
SELECT 'credit_log' AS source,MIN(id) AS sample_id FROM credit_log GROUP BY event_key HAVING COUNT(*)>1
UNION ALL
SELECT 'notify_outbox',MIN(id) FROM notify_outbox GROUP BY event_key HAVING COUNT(*)>1;
SELECT id AS needs_manual_retry FROM notify_outbox WHERE status=3;
-- 历史版本按不区分重音规则建立的候选。新版查询对不兼容项展示为失效，供维护人员核对。
SELECT m.id AS obsolete_match_id FROM demand_match m
JOIN item i ON i.id=m.item_id JOIN demand d ON d.id=m.demand_id
WHERE m.status IN (0,1) AND m.is_deleted=0
  AND TRIM(d.spec_key) COLLATE utf8mb4_0900_as_ci <> TRIM(i.spec_key);
