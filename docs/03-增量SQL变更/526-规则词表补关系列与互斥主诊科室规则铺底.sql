-- ============================================================
-- 526 规则词表补成对关系列 + 铺底互斥诊断/主诊类型/科室适配规则
-- 说明：525 只补了"单值范围"（性别、年龄），成对关系（诊断互斥、诊断↔项目）表达不了，
--       本文件给词表加关系右值 target_term，并铺底三条只依赖"病历 + 患者主数据"就能判定的规则，
--       挂在门诊结诊的否决项预检上。
-- 幂等：加列查 information_schema；规则按 rule_code、词按 (rule_code, term, term_gender) 判重。
-- ============================================================

-- ----------------------------
-- biz_qc_rule_term 扩列：关系右值
-- ----------------------------
SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_qc_rule_term'
                   AND COLUMN_NAME = 'target_term') = 0,
  'ALTER TABLE `biz_qc_rule_term` ADD COLUMN `target_term` varchar(128) DEFAULT NULL
     COMMENT ''关系右值（成对规则的对方词值，单值规则为空）''',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

-- ----------------------------
-- 规则一：互斥诊断同时出现（term 左值 + target_term 右值，两边同时出现才命中）
-- ----------------------------
INSERT INTO `biz_qc_rule`
    (`id`, `rule_code`, `rule_name`, `category`, `rule_type`, `severity`, `stages`,
     `exclude_dept_ids`, `encounter_scope`, `effective_from`, `effective_to`, `standard`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5260000000000000001, 'QC-DIAG-EXCL-001', '互斥诊断同时出现', 1, 'DIAG_MATCH', 3, '2,3',
       NULL, '1,2,3', NULL, NULL,
       '互相排斥的两条诊断不可能同时成立于同一次就诊；如本次既有糖尿病又有低血糖、既有高钾又有低钾，须删掉非本次的那条',
       1, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0,
       '对齐病历质控 L08；成对关系配在 target_term', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule` WHERE `rule_code` = 'QC-DIAG-EXCL-001');

INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `target_term`,
     `age_min`, `age_max`, `age_unit`, `sort_order`, `status`, `create_by`, `create_time`,
     `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5260000000000000101 AS `id`, 'QC-DIAG-EXCL-001' AS `rule_code`, '糖尿病' AS `term`, 0 AS `term_gender`, 'DIAG' AS `term_type`, 1 AS `match_mode`, '低血糖' AS `target_term`, NULL AS `age_min`, NULL AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 5260000000000000102, 'QC-DIAG-EXCL-001', '高血压', 0, 'DIAG', 1, '低血压', NULL, NULL, 1, 2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5260000000000000103, 'QC-DIAG-EXCL-001', '高钾血症', 0, 'DIAG', 1, '低钾血症', NULL, NULL, 1, 3, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5260000000000000104, 'QC-DIAG-EXCL-001', '酸中毒', 0, 'DIAG', 1, '碱中毒', NULL, NULL, 1, 4, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5260000000000000105, 'QC-DIAG-EXCL-001', '贫血', 0, 'DIAG', 1, '红细胞增多', NULL, NULL, 1, 5, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term` AND d.`term_gender` = v.`term_gender`);

-- ----------------------------
-- 规则二：主要诊断不能作为主诊（住院病案首页）
-- 只铺症状/体征编码段 R00-R99：Z 码不作一刀切 —— 肿瘤化疗（Z51.1）、术后复查（Z09）作主诊是合法的，
-- 需要限制时按具体 Z 码另配词行。
-- ----------------------------
INSERT INTO `biz_qc_rule`
    (`id`, `rule_code`, `rule_name`, `category`, `rule_type`, `severity`, `stages`,
     `exclude_dept_ids`, `encounter_scope`, `effective_from`, `effective_to`, `standard`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5260000000000000002, 'QC-MAIN-DIAG-001', '主要诊断不能作为主诊', 1, 'DIAG_MATCH', 3, '2,3',
       NULL, '2', NULL, NULL,
       '症状、体征编码（R00-R99）不得作为住院主要诊断，须改选本次住院明确的疾病诊断',
       2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0,
       '对齐病历质控 L10；只查病案首页主诊编码，门诊不判（门诊写 R50 发热待查合法）', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule` WHERE `rule_code` = 'QC-MAIN-DIAG-001');

INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `target_term`,
     `age_min`, `age_max`, `age_unit`, `sort_order`, `status`, `create_by`, `create_time`,
     `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5260000000000000201 AS `id`, 'QC-MAIN-DIAG-001' AS `rule_code`, 'R00-R99' AS `term`, 0 AS `term_gender`, 'ICD' AS `term_type`, 4 AS `match_mode`, NULL AS `target_term`, NULL AS `age_min`, NULL AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, '症状、体征和临床与实验室异常所见' AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id`
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term` AND d.`term_gender` = v.`term_gender`);

-- ----------------------------
-- 规则三：科室与患者性别矛盾
-- 本规则的 term_gender 是"该科室适用的患者性别"（妇科/产科只收女性、男科只收男性），
-- 与 L01 的"专属词"语义相反，语义写在规则说明里，避免一处配错两处误判。
-- ----------------------------
INSERT INTO `biz_qc_rule`
    (`id`, `rule_code`, `rule_name`, `category`, `rule_type`, `severity`, `stages`,
     `exclude_dept_ids`, `encounter_scope`, `effective_from`, `effective_to`, `standard`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5260000000000000003, 'QC-DEPT-GENDER-001', '科室与患者性别矛盾', 1, 'GENDER', 3, '2,3',
       NULL, '1,2,3', NULL, NULL,
       '妇科、产科仅接受女性患者，男科仅接受男性患者；挂错科室须改挂',
       3, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0,
       '对齐病历质控 L11；term_gender 表示科室适用性别', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule` WHERE `rule_code` = 'QC-DEPT-GENDER-001');

INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `target_term`,
     `age_min`, `age_max`, `age_unit`, `sort_order`, `status`, `create_by`, `create_time`,
     `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5260000000000000301 AS `id`, 'QC-DEPT-GENDER-001' AS `rule_code`, '妇科' AS `term`, 2 AS `term_gender`, 'DEPT' AS `term_type`, 1 AS `match_mode`, NULL AS `target_term`, NULL AS `age_min`, NULL AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 5260000000000000302, 'QC-DEPT-GENDER-001', '产科', 2, 'DEPT', 1, NULL, NULL, NULL, 1, 2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5260000000000000303, 'QC-DEPT-GENDER-001', '男科', 1, 'DEPT', 1, NULL, NULL, NULL, 1, 3, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term` AND d.`term_gender` = v.`term_gender`);

-- ----------------------------
-- 规则四：患者年龄与就诊科室不符（只提示，不阻断结诊）
-- ----------------------------
INSERT INTO `biz_qc_rule`
    (`id`, `rule_code`, `rule_name`, `category`, `rule_type`, `severity`, `stages`,
     `exclude_dept_ids`, `encounter_scope`, `effective_from`, `effective_to`, `standard`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5260000000000000004, 'QC-DEPT-AGE-001', '患者年龄与就诊科室不符', 1, 'AGE', 1, '2,3',
       NULL, '1,2,3', NULL, NULL,
       '儿科适用 0~14 岁、新生儿科适用不满 1 岁；成人先心病、血液病在儿科长期随访属正常情形，此条只提示',
       4, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0,
       '对齐病历质控 L12；severity=1 提示项，不进结诊否决闸', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule` WHERE `rule_code` = 'QC-DEPT-AGE-001');

INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `target_term`,
     `age_min`, `age_max`, `age_unit`, `sort_order`, `status`, `create_by`, `create_time`,
     `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5260000000000000401 AS `id`, 'QC-DEPT-AGE-001' AS `rule_code`, '儿科' AS `term`, 0 AS `term_gender`, 'DEPT' AS `term_type`, 1 AS `match_mode`, NULL AS `target_term`, 0 AS `age_min`, 14 AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 5260000000000000402, 'QC-DEPT-AGE-001', '新生儿科', 0, 'DEPT', 1, NULL, 0, 0, 1, 2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term` AND d.`term_gender` = v.`term_gender`);
