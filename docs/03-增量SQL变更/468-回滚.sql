-- ============================================================
-- 468 回滚：撤出院评估标准项、评估单与路径步骤标准项列
-- 日期：2026-12-03
-- 目标库：hn_biz_his  @ 192.168.88.132:3306
--
-- 说明：本轮只建表铺底，没有业务代码依赖，回滚可直接删。
--       若后续 discharge 第七道门闩已上线，先确认 his.discharge.require-assessment=false，
--       再执行本脚本，否则所有出院都会被闸门拦住。
-- 幂等：DROP IF EXISTS；删列按 information_schema 判存在。
-- ============================================================
SET NAMES utf8mb4;

DROP TABLE IF EXISTS `biz_discharge_assessment`;
DROP TABLE IF EXISTS `biz_discharge_criteria`;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_pathway_step' AND COLUMN_NAME = 'criteria_code'
);
SET @ddl := IF(@col_exists = 1,
  'ALTER TABLE `biz_pathway_step` DROP COLUMN `criteria_code`',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
