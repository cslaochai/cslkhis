-- ------------------------------------------------------------------
-- 603 费用记账表加欠费榜覆盖索引（在院欠费聚合 4.8s → 0.5s）
--
-- 背景：欠费管控榜要按 encounter 聚合 biz_fee_record（28 万行）。原索引
--   idx_fee_encounter(encounter_type, encounter_id) 不含 amount，优化器选它后逐行回表，
--   实测 4.8 秒；EXPLAIN ANALYZE 显示 Filter 阶段 14~15 秒（24 万次随机读）。
--   本索引把聚合用到的列全部带进索引（encounter_type/del_flag/fee_status/encounter_id/amount），
--   聚合可以只读索引不回表，实测 0.5 秒。
--
-- 注意：SQL 里写了 FORCE INDEX(idx_fee_arrears) —— 两套索引的估价相同，不加 FORCE 优化器
--   仍会选回表那条（已实测）。改索引名时必须同步
--   his-ms-charge/.../mapper/BizArrearsPolicyMapper.java#selectArrearsBoardList。
-- ------------------------------------------------------------------

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS
                  WHERE TABLE_SCHEMA = DATABASE()
                    AND TABLE_NAME = 'biz_fee_record'
                    AND INDEX_NAME = 'idx_fee_arrears');
SET @ddl := IF(@has_idx = 0,
  'ALTER TABLE biz_fee_record ADD INDEX idx_fee_arrears (encounter_type, del_flag, fee_status, encounter_id, amount)',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

ANALYZE TABLE biz_fee_record;
