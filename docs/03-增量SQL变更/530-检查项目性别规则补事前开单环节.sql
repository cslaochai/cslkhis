-- ============================================================
-- 530 检查项目—性别规则补「事前开单」环节与住院就诊范围
-- 背景：住院医嘱开立新增「检查/检验项目—患者性别」事前闸（QcRuleStageEnum.BEFORE = 1），
--       住院文书提交/归档也按住院就诊类型判同一条规则。
--       527 铺底时这条规则是 stages='2,3'（事中/事后）、encounter_scope='1'（仅门诊），
--       医嘱开立会判「不适用」、住院文书会判「不适用」，两处闸门都空转。
-- 幂等：只在缺少对应码值时才更新。
-- ============================================================

UPDATE `biz_qc_rule`
SET `stages`      = '1,2,3',
    `update_by`   = 'admin',
    `update_time` = NOW()
WHERE `rule_code` = 'QC-GENDER-ITEM-001'
  AND `del_flag` = 0
  AND FIND_IN_SET('1', `stages`) = 0;

UPDATE `biz_qc_rule`
SET `encounter_scope` = '1,2',
    `update_by`       = 'admin',
    `update_time`     = NOW()
WHERE `rule_code` = 'QC-GENDER-ITEM-001'
  AND `del_flag` = 0
  AND FIND_IN_SET('2', `encounter_scope`) = 0;

-- 回查：stages 应为 1,2,3；encounter_scope 应为 1,2
-- SELECT `rule_code`, `stages`, `encounter_scope` FROM `biz_qc_rule` WHERE `rule_code` = 'QC-GENDER-ITEM-001';

-- 词类型注释补齐实际在用的两个码值：ICD 段词（QC-MAIN-DIAG-001 的 R00-R99）、科室词（科室类规则）
ALTER TABLE `biz_qc_rule_term`
    MODIFY COLUMN `term_type` varchar(32) COMMENT '词类型（BODY_PART-部位词 DIAG-诊断词 ITEM-项目词 DRUG-药品词 OPERATION-术式词 ICD-编码段词 DEPT-科室词）';
