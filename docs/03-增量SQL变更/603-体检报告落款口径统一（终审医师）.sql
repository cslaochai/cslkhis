-- =============================================================================
-- 603 体检报告落款口径统一（终审医师）
--
-- 背景：报告落款、前端详情、提示文案原写「终审医生」，列注释与部分 Java 注释写「终检医师」，
--       同一岗位三种叫法。正式医疗文书用「医师」，并与「总检医师」对仗，全系统统一为「终审医师」。
-- 范围：只改 biz_checkup_report 的列注释，不动列定义、不动数据、不动状态码值。
--       write_by 原注释已是「总检医师（提交人）」，无需变更。
-- =============================================================================

SET NAMES utf8mb4;

ALTER TABLE `biz_checkup_report`
  MODIFY COLUMN `audit_by` varchar(64) DEFAULT NULL COMMENT '终审医师（审核签发人）',
  MODIFY COLUMN `audit_by_id` bigint DEFAULT NULL COMMENT '终审医师员工ID';

-- 回查：四列注释应为 总检医师（提交人）/ 总检医师员工ID / 终审医师（审核签发人）/ 终审医师员工ID
SELECT COLUMN_NAME, COLUMN_TYPE, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'biz_checkup_report'
  AND COLUMN_NAME IN ('write_by', 'write_by_id', 'audit_by', 'audit_by_id')
ORDER BY ORDINAL_POSITION;
