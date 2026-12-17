-- =============================================================
-- 531 三级质控流转（人审）与机器质控单（规则跑出来的单子）接通
-- 背景：机器质控单 biz_quality_control 此刻 7515 张、每天还在产，
--       而三级流转单 biz_record_qc_flow 只有 1 张 —— 人审时看不到机器已经查出的缺陷与得分，
--       退回缺陷、终审评分全手填，两套数字对不上账（二级与三级脱节的直接表现）。
-- 本增量做四件事：
--   ① 流转单快照发起时的机器质控结果（质控单ID/得分/缺陷数/最高严重度/TOP 缺陷摘要）
--      → 机器分成为终审评分的基线，只允许往下调，改动进 _action 留痕
--   ② 缺陷明细区分「机器规则」与「人工录入」：source + flow_id + flow_level
--      → 人工补录的缺陷与机器缺陷同表同列，页面一个列表就能混排
--   ③ 规则库补 enum_code：把 biz_qc_rule 的 QC-xxx 编码与 QcRuleEnum 的 L01/F09 对上
--      → 两套编码此前只能靠代码里的 RULE_OF_CODE 常量硬对，规则库配置项与质控单明细互不可查
--   ④ issue.rule_code 放宽到 varchar(32)：人工补录允许填规则库编码（QC-GENDER-DIAG-001 已 18 位，
--      原 varchar(16) 会 Data too long 把「补录一条缺陷」干成 500）
-- 幂等：全部列存在性判断 + PREPARE，可重复执行。
-- =============================================================

-- ---------- ① 流转单：机器质控快照列 ----------

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_record_qc_flow' AND COLUMN_NAME = 'base_qc_id');
SET @ddl := IF(@c = 0,
    'ALTER TABLE `biz_record_qc_flow` ADD COLUMN `base_qc_id` bigint NULL COMMENT ''发起时快照的机器质控单ID'' AFTER `return_deadline`',
    'SELECT 1');
PREPARE st FROM @ddl; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_record_qc_flow' AND COLUMN_NAME = 'base_score');
SET @ddl := IF(@c = 0,
    'ALTER TABLE `biz_record_qc_flow` ADD COLUMN `base_score` int NULL COMMENT ''机器质控得分（终审评分的基线）'' AFTER `base_qc_id`',
    'SELECT 1');
PREPARE st FROM @ddl; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_record_qc_flow' AND COLUMN_NAME = 'base_error_count');
SET @ddl := IF(@c = 0,
    'ALTER TABLE `biz_record_qc_flow` ADD COLUMN `base_error_count` int NULL COMMENT ''机器质控缺陷数'' AFTER `base_score`',
    'SELECT 1');
PREPARE st FROM @ddl; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_record_qc_flow' AND COLUMN_NAME = 'base_severity_max');
SET @ddl := IF(@c = 0,
    'ALTER TABLE `biz_record_qc_flow` ADD COLUMN `base_severity_max` tinyint NULL COMMENT ''机器质控最高严重度（0-无问题 1-提示 2-重要 3-否决）'' AFTER `base_error_count`',
    'SELECT 1');
PREPARE st FROM @ddl; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_record_qc_flow' AND COLUMN_NAME = 'base_summary');
SET @ddl := IF(@c = 0,
    'ALTER TABLE `biz_record_qc_flow` ADD COLUMN `base_summary` varchar(500) NULL COMMENT ''机器质控缺陷摘要（按扣分降序前几条规则名）'' AFTER `base_severity_max`',
    'SELECT 1');
PREPARE st FROM @ddl; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------- ② 缺陷明细：机器 / 人工 同表同列 ----------

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_quality_control_issue' AND COLUMN_NAME = 'source');
SET @ddl := IF(@c = 0,
    'ALTER TABLE `biz_quality_control_issue` ADD COLUMN `source` tinyint NOT NULL DEFAULT 1 COMMENT ''缺陷来源（1-机器规则 2-人工录入）'' AFTER `evidence`',
    'SELECT 1');
PREPARE st FROM @ddl; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_quality_control_issue' AND COLUMN_NAME = 'flow_id');
SET @ddl := IF(@c = 0,
    'ALTER TABLE `biz_quality_control_issue` ADD COLUMN `flow_id` bigint NULL COMMENT ''人工录入所属三级流转单ID'' AFTER `source`',
    'SELECT 1');
PREPARE st FROM @ddl; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_quality_control_issue' AND COLUMN_NAME = 'flow_level');
SET @ddl := IF(@c = 0,
    'ALTER TABLE `biz_quality_control_issue` ADD COLUMN `flow_level` tinyint NULL COMMENT ''录入时所在质控级别（1-科级 2-病案室 3-医务处）'' AFTER `flow_id`',
    'SELECT 1');
PREPARE st FROM @ddl; EXECUTE st; DEALLOCATE PREPARE st;

-- ④ 人工补录可填规则库编码（最长 QC-GENDER-ITEM-001 = 18 位），原 varchar(16) 会截断报错
ALTER TABLE `biz_quality_control_issue`
    MODIFY COLUMN `rule_code` varchar(32) NULL COMMENT '规则编码（机器：QcRuleEnum 编码如 L01/C06；人工：规则库 QC-xxx 编码或空）';

-- ---------- ③ 规则库：与 QcRuleEnum 对齐 ----------

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_qc_rule' AND COLUMN_NAME = 'enum_code');
SET @ddl := IF(@c = 0,
    'ALTER TABLE `biz_qc_rule` ADD COLUMN `enum_code` varchar(8) NULL COMMENT ''对应病历质控规则枚举码（L01/F09 等），质控单明细按此回查规则库'' AFTER `rule_code`',
    'SELECT 1');
PREPARE st FROM @ddl; EXECUTE st; DEALLOCATE PREPARE st;

-- 九条走 QcRuleEngine 的规则回填枚举码（手术侧三条由 OperationIndicationRule / OperationGenderRule 独立判定，无枚举，留空）
UPDATE `biz_qc_rule` SET `enum_code` = 'L01' WHERE `rule_code` = 'QC-GENDER-DIAG-001';
UPDATE `biz_qc_rule` SET `enum_code` = 'L07' WHERE `rule_code` = 'QC-AGE-DIAG-001';
UPDATE `biz_qc_rule` SET `enum_code` = 'L08' WHERE `rule_code` = 'QC-DIAG-EXCL-001';
UPDATE `biz_qc_rule` SET `enum_code` = 'L10' WHERE `rule_code` = 'QC-MAIN-DIAG-001';
UPDATE `biz_qc_rule` SET `enum_code` = 'L11' WHERE `rule_code` = 'QC-DEPT-GENDER-001';
UPDATE `biz_qc_rule` SET `enum_code` = 'L12' WHERE `rule_code` = 'QC-DEPT-AGE-001';
UPDATE `biz_qc_rule` SET `enum_code` = 'L13' WHERE `rule_code` = 'QC-ALLERGY-RX-001';
UPDATE `biz_qc_rule` SET `enum_code` = 'L14' WHERE `rule_code` = 'QC-GENDER-ITEM-001';
UPDATE `biz_qc_rule` SET `enum_code` = 'L15' WHERE `rule_code` = 'QC-GENDER-HISTORY-001';

-- ⑤ 流转动作补 6-补录缺陷（人审补录也要进时间线，与机器缺陷同一页面对照）
ALTER TABLE `biz_record_qc_flow_action`
    MODIFY COLUMN `action` tinyint NOT NULL COMMENT '动作（1-发起送审 2-审核通过 3-退回整改 4-整改提交 5-终审通过 6-补录缺陷）';

-- 回查
SELECT rule_code, enum_code, rule_name, status FROM `biz_qc_rule` ORDER BY sort_order, rule_code;
