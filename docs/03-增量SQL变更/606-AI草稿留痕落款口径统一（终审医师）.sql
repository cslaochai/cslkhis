-- =============================================================================
-- 606 AI 草稿留痕落款口径统一（终审医师）
--
-- 背景：biz_ai_draft_diff 的 doctor_id / doctor_name 列注释原写「终审医生」，
--       正式医疗文书口径统一为「终审医师」，与体检报告落款用词一致。
-- 范围：只改列注释，不动列定义、不动数据、不动码值。
-- =============================================================================

SET NAMES utf8mb4;

ALTER TABLE `biz_ai_draft_diff`
  MODIFY COLUMN `doctor_id` bigint COMMENT '终审医师ID',
  MODIFY COLUMN `doctor_name` varchar(50) COMMENT '终审医师姓名';

-- 回查：两列注释应为 终审医师ID / 终审医师姓名
SELECT COLUMN_NAME, COLUMN_TYPE, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'biz_ai_draft_diff'
  AND COLUMN_NAME IN ('doctor_id', 'doctor_name')
ORDER BY ORDINAL_POSITION;
