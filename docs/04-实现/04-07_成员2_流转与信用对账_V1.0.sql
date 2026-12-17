-- MySQL 8.4，先选择目标库。仅查询，不读令牌、私聊及联系方式。
-- 1. 每次建单、取消和核销前后对比。同一普通交换应有两件，寄售一件，三人组三件。
SELECT id, owner_id, status, lock_type, lock_ref_id
FROM item WHERE is_deleted = 0 ORDER BY id DESC LIMIT 50;

-- 2. 预期占用与物品事实差异。正常返回零行，捐赠占用不在本次检查范围。
WITH expected AS (
    SELECT 'order' kind, id ref_id, item_id FROM exchange_order WHERE order_status IN (0,1,2) AND is_deleted=0
    UNION ALL
    SELECT 'order', id, offer_item_id FROM exchange_order WHERE order_status IN (0,1,2) AND offer_item_id IS NOT NULL AND is_deleted=0
    UNION ALL
    SELECT 'swap', g.id, m.give_item_id FROM swap_group g JOIN swap_member m ON m.group_id=g.id
    WHERE g.status IN (1,2) AND g.is_deleted=0 AND m.is_deleted=0
)
SELECT e.kind,e.ref_id,e.item_id,'missing' problem FROM expected e LEFT JOIN item i
ON i.id=e.item_id AND i.status=2 AND i.lock_type=e.kind AND i.lock_ref_id=e.ref_id AND i.is_deleted=0 WHERE i.id IS NULL
UNION ALL
SELECT i.lock_type,i.lock_ref_id,i.id,'orphan' FROM item i LEFT JOIN expected e
ON i.id=e.item_id AND i.lock_type=e.kind AND i.lock_ref_id=e.ref_id
WHERE i.lock_type IN ('order','swap') AND e.item_id IS NULL;

-- 3. 组员数、有效占位和核销。正常返回零行。
SELECT g.id,g.status,COUNT(m.id) members_count,COUNT(m.active_item_id) active_count,COUNT(m.verified_at) verified
FROM swap_group g LEFT JOIN swap_member m ON m.group_id=g.id AND m.is_deleted=0 WHERE g.is_deleted=0
GROUP BY g.id,g.status HAVING COUNT(m.id)<>3 OR COUNT(m.active_item_id)<>IF(g.status IN (0,1,2),3,0)
OR (g.status=3 AND COUNT(m.verified_at)<>3);

-- 4. 普通单的关联求物和匹配状态。创建后分别为 1 和 2，仍有效时完成后为 2 和 3。
SELECT o.id,o.order_status,o.demand_id,d.status demand_status,m.status match_status
FROM exchange_order o JOIN demand d ON d.id=o.demand_id
LEFT JOIN demand_match m ON m.demand_id=d.id AND m.item_id=o.item_id ORDER BY o.id DESC LIMIT 50;

-- 5. 已记分的同向好评，排除已冲正流水。间隔不足 168 小时需复核。
WITH awards AS (
    SELECT r.from_user_id,r.to_user_id,r.id,l.created_at,
           LAG(l.created_at) OVER(PARTITION BY r.from_user_id,r.to_user_id ORDER BY l.created_at,l.id) previous_at
    FROM review r JOIN credit_log l ON l.biz_type='review' AND l.biz_id=r.id AND l.user_id=r.to_user_id
    WHERE l.rule_code='good_review' AND l.delta>0
    AND NOT EXISTS(SELECT 1 FROM credit_appeal a WHERE a.credit_log_id=l.id AND a.reversal_log_id IS NOT NULL)
)
SELECT from_user_id,to_user_id,id,created_at,previous_at FROM awards
WHERE TIMESTAMPDIFF(SECOND,previous_at,created_at)<604800;

-- 6. 申诉冲正金额、归属与流水号。正常返回零行。
SELECT a.id,a.credit_log_id,a.reversal_log_id FROM credit_appeal a
JOIN credit_log l ON l.id=a.credit_log_id LEFT JOIN credit_log v ON v.id=a.reversal_log_id
WHERE a.status=1 AND (v.id IS NULL OR v.user_id<>l.user_id OR v.delta<>-l.delta OR v.biz_type<>'appeal' OR v.biz_id<>a.id);

-- 7. 完成事件与通知。历史版本的普通单使用 credit:finish:order 前缀，禁止对旧订单补发第二笔。
SELECT event_key,user_id,delta,balance_after,created_at FROM credit_log WHERE rule_code='complete' ORDER BY id DESC LIMIT 50;
SELECT event_key,user_id,biz_type,biz_id,status FROM notify_outbox WHERE biz_type IN ('order','swap','appeal','review') ORDER BY id DESC LIMIT 50;
