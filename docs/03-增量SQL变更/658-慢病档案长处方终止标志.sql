-- =============================================================================
-- 658-慢病档案「长处方终止」标志（停用后再次使用按首次管理）
-- 依据：《湖南省长期处方管理实施细则》（湘卫医发〔2024〕1 号）
--   第二十二条 …不符合条件的，终止使用长期处方。停用后再次使用长期处方的，应当按照首次开具长期处方进行管理。
--   第二十三条 出现以下情况需重新评估并判断是否终止长期处方：(一)长期用药管理未达预期目标；
--            (二)罹患其他疾病需其他药物治疗；(三)患者因任何原因住院治疗；(四)其他需要终止长期处方的情况。
--
-- 背景：系统原先只有「档案作废」和「档案到期」两种失去资格的方式，没有「终止长处方」这个动作 ——
--      第二十二条的「停用后再用按首次管理」无从落地：作废会把整份档案连同随访管理一起废掉，
--      而终止只是停长处方资格，档案（随访、复审）继续有效。
--
-- 落法：终止标志挂在档案上（一份档案 = 一个病种的长处方资格），不另开业务表：
--   1) 终止 → long_rx_stop_flag=1，记录时间/原因/操作人；
--   2) 该档案下次开长处方 → 按首次管理（卡「疾病相关专业 + 中级以上职称」，见 ChronicRecordServiceImpl）；
--   3) 再次开出长处方后置回 0（恢复正常续开），与第二十二条「再次使用按首次管理」闭环。
--
-- 影响：新增 5 列，可空/带默认值，存量 23 行按 0（未终止）读，既有逻辑不变。
-- 回滚：ALTER TABLE biz_chronic_record DROP COLUMN long_rx_stop_by_id, DROP COLUMN long_rx_stop_by,
--      DROP COLUMN long_rx_stop_reason, DROP COLUMN long_rx_stop_time, DROP COLUMN long_rx_stop_flag;
-- 幂等：加列前判存在（MySQL 8 无 ADD COLUMN IF NOT EXISTS，用 information_schema 判）。
-- =============================================================================

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_chronic_record' AND COLUMN_NAME = 'long_rx_stop_flag');
SET @s := IF(@c = 0,
  'ALTER TABLE `biz_chronic_record`
     ADD COLUMN `long_rx_stop_flag` tinyint NOT NULL DEFAULT 0 COMMENT ''长处方终止标志（0-正常 1-已终止，再次开具后置回 0）'' AFTER `last_review_time`,
     ADD COLUMN `long_rx_stop_time` datetime DEFAULT NULL COMMENT ''终止长处方时间'' AFTER `long_rx_stop_flag`,
     ADD COLUMN `long_rx_stop_reason` varchar(500) DEFAULT NULL COMMENT ''终止长处方原因'' AFTER `long_rx_stop_time`,
     ADD COLUMN `long_rx_stop_by` varchar(64) DEFAULT NULL COMMENT ''终止长处方操作人姓名'' AFTER `long_rx_stop_reason`,
     ADD COLUMN `long_rx_stop_by_id` bigint DEFAULT NULL COMMENT ''终止长处方操作人ID'' AFTER `long_rx_stop_by`',
  'SELECT ''biz_chronic_record.long_rx_stop_flag 已存在，跳过'' AS skip_msg');
PREPARE stmt FROM @s;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
