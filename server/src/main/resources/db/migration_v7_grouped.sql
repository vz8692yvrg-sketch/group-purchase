-- =====================================================================
-- v7：成团门槛改造
--   付款先记「已支付（拼团中）」，已付款人数达到 target_count 才成团，
--   订单转「待提货」；到点没成团的，已付款订单原路退款。
--
--   本脚本给存量库补 grouped 列，并把历史上已经有「待提货 / 已核销」
--   订单的活动标记为已成团，避免老场次被当成没成团。
--
-- 用法：mysql -uroot -p --default-character-set=utf8mb4 group_purchase < migration_v7_grouped.sql
-- =====================================================================
SET NAMES utf8mb4;

ALTER TABLE group_activity
    ADD COLUMN grouped TINYINT NOT NULL DEFAULT 0
    COMMENT '1 已成团（已付款人数达到成团目标）' AFTER status;

UPDATE group_activity a
   SET a.grouped = 1
 WHERE EXISTS (SELECT 1 FROM group_order o
                WHERE o.activity_id = a.id AND o.status IN (2, 3));

-- 已经有足够多已付款订单、只是当年没记成团标记的场次，一并补上
UPDATE group_activity a
   SET a.grouped = 1
 WHERE (SELECT COUNT(*) FROM group_order o
         WHERE o.activity_id = a.id AND o.status IN (1, 2, 3)) >= a.target_count;

-- 已成团的场次里，老的「已支付」订单按新口径转「待提货」
UPDATE group_order o
  JOIN group_activity a ON a.id = o.activity_id
   SET o.status = 2
 WHERE a.grouped = 1 AND o.status = 1;

SELECT id, target_count, grouped, status FROM group_activity ORDER BY id LIMIT 20;
SELECT COUNT(*) AS grouped_total FROM group_activity WHERE grouped = 1;
