-- ============================================================
-- 527 结诊拦截补三条：过敏史—处方、检查项目—性别、既往史—性别
-- 说明：这三条的取数都在临床模块内部（biz_prescription_detail / biz_inspection_apply /
--       biz_laboratory_apply / biz_medical_record），不需要跨模块端口，可直挂在门诊结诊否决闸上。
-- 幂等：规则按 rule_code、词按 (rule_code, term, term_gender) 判重。
-- 注意：severity 与 QcRuleEnum 的 L13/L14/L15 对齐（3 否决 / 2 重要）。
-- ============================================================

-- ----------------------------
-- 规则一：过敏史与处方用药矛盾（term 过敏原 / target_term 药品名关键词）
-- 处方比对同时认商品名与通用名：患者记「青霉素」，处方写「阿莫西林」
-- ----------------------------
INSERT INTO `biz_qc_rule`
    (`id`, `rule_code`, `rule_name`, `category`, `rule_type`, `severity`, `stages`,
     `exclude_dept_ids`, `encounter_scope`, `effective_from`, `effective_to`, `standard`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5270000000000000001, 'QC-ALLERGY-RX-001', '过敏史与处方用药矛盾', 1, 'ALLERGY', 3, '2,3',
       NULL, '1,2', NULL, NULL,
       '过敏史记载的过敏原与本次处方/出院带药同类时不得放行；须更换药品或核对过敏史是否记错',
       1, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0,
       '对齐病历质控 L13；门诊比本次处方，住院比出院用药指导；未开药不判', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule` WHERE `rule_code` = 'QC-ALLERGY-RX-001');

INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `target_term`,
     `age_min`, `age_max`, `age_unit`, `sort_order`, `status`, `create_by`, `create_time`,
     `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5270000000000000101 AS `id`, 'QC-ALLERGY-RX-001' AS `rule_code`, '青霉素' AS `term`, 0 AS `term_gender`, 'DRUG' AS `term_type`, 1 AS `match_mode`, '阿莫西林' AS `target_term`, NULL AS `age_min`, NULL AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 5270000000000000102, 'QC-ALLERGY-RX-001', '青霉素', 0, 'DRUG', 1, '氨苄西林', NULL, NULL, 1, 2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000103, 'QC-ALLERGY-RX-001', '青霉素', 0, 'DRUG', 1, '哌拉西林', NULL, NULL, 1, 3, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000104, 'QC-ALLERGY-RX-001', '青霉素', 0, 'DRUG', 1, '青霉素', NULL, NULL, 1, 4, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000105, 'QC-ALLERGY-RX-001', '头孢', 0, 'DRUG', 1, '头孢', NULL, NULL, 1, 5, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000106, 'QC-ALLERGY-RX-001', '磺胺', 0, 'DRUG', 1, '磺胺', NULL, NULL, 1, 6, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000107, 'QC-ALLERGY-RX-001', '阿司匹林', 0, 'DRUG', 1, '阿司匹林', NULL, NULL, 1, 7, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term` AND d.`term_gender` = v.`term_gender`);

-- ----------------------------
-- 规则二：既往史与患者性别矛盾（term_gender 为"该词专属性别"）
-- 男性病历留着妇科模板是套模板未改的典型缺陷
-- ----------------------------
INSERT INTO `biz_qc_rule`
    (`id`, `rule_code`, `rule_name`, `category`, `rule_type`, `severity`, `stages`,
     `exclude_dept_ids`, `encounter_scope`, `effective_from`, `effective_to`, `standard`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5270000000000000002, 'QC-GENDER-HISTORY-001', '既往史与患者性别矛盾', 1, 'GENDER', 2, '2,3',
       NULL, '1,2', NULL, NULL,
       '既往史须与患者性别一致：男性不得有妊娠、分娩、月经、子宫手术史',
       2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0,
       '对齐病历质控 L15；只查异性专属病史词，通用病史（高血压、手术史等）不参与', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule` WHERE `rule_code` = 'QC-GENDER-HISTORY-001');

INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `target_term`,
     `age_min`, `age_max`, `age_unit`, `sort_order`, `status`, `create_by`, `create_time`,
     `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5270000000000000201 AS `id`, 'QC-GENDER-HISTORY-001' AS `rule_code`, '妊娠' AS `term`, 2 AS `term_gender`, 'DIAG' AS `term_type`, 1 AS `match_mode`, NULL AS `target_term`, NULL AS `age_min`, NULL AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 5270000000000000202, 'QC-GENDER-HISTORY-001', '分娩', 2, 'DIAG', 1, NULL, NULL, NULL, 1, 2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000203, 'QC-GENDER-HISTORY-001', '月经', 2, 'DIAG', 1, NULL, NULL, NULL, 1, 3, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000204, 'QC-GENDER-HISTORY-001', '孕产', 2, 'DIAG', 1, NULL, NULL, NULL, 1, 4, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000205, 'QC-GENDER-HISTORY-001', '剖宫产', 2, 'DIAG', 1, NULL, NULL, NULL, 1, 5, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000206, 'QC-GENDER-HISTORY-001', '子宫切除', 2, 'DIAG', 1, NULL, NULL, NULL, 1, 6, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term` AND d.`term_gender` = v.`term_gender`);

-- ----------------------------
-- 规则三：检查项目与患者性别矛盾（term_gender 为项目的适用性别）
-- 刻意不含「乳腺」：男性乳腺发育症需要乳腺超声，加进去就是误伤
-- ----------------------------
INSERT INTO `biz_qc_rule`
    (`id`, `rule_code`, `rule_name`, `category`, `rule_type`, `severity`, `stages`,
     `exclude_dept_ids`, `encounter_scope`, `effective_from`, `effective_to`, `standard`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5270000000000000003, 'QC-GENDER-ITEM-001', '检查项目与患者性别矛盾', 1, 'GENDER', 3, '2,3',
       NULL, '1', NULL, NULL,
       '检查/检验项目须与患者性别匹配：男性不得开子宫附件、卵巢、前列腺以外的异性专属项目，女性不得开前列腺、睾丸等项目',
       3, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0,
       '对齐病历质控 L14；乳腺等男女共有部位不入词表', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule` WHERE `rule_code` = 'QC-GENDER-ITEM-001');

INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `target_term`,
     `age_min`, `age_max`, `age_unit`, `sort_order`, `status`, `create_by`, `create_time`,
     `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5270000000000000301 AS `id`, 'QC-GENDER-ITEM-001' AS `rule_code`, '子宫附件' AS `term`, 2 AS `term_gender`, 'ITEM' AS `term_type`, 1 AS `match_mode`, NULL AS `target_term`, NULL AS `age_min`, NULL AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 5270000000000000302, 'QC-GENDER-ITEM-001', '子宫', 2, 'ITEM', 1, NULL, NULL, NULL, 1, 2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000303, 'QC-GENDER-ITEM-001', '卵巢', 2, 'ITEM', 1, NULL, NULL, NULL, 1, 3, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000304, 'QC-GENDER-ITEM-001', '宫颈', 2, 'ITEM', 1, NULL, NULL, NULL, 1, 4, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000305, 'QC-GENDER-ITEM-001', '胎心', 2, 'ITEM', 1, NULL, NULL, NULL, 1, 5, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000306, 'QC-GENDER-ITEM-001', '阴道', 2, 'ITEM', 1, NULL, NULL, NULL, 1, 6, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000307, 'QC-GENDER-ITEM-001', '前列腺', 1, 'ITEM', 1, NULL, NULL, NULL, 1, 7, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000308, 'QC-GENDER-ITEM-001', '睾丸', 1, 'ITEM', 1, NULL, NULL, NULL, 1, 8, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000309, 'QC-GENDER-ITEM-001', '精囊', 1, 'ITEM', 1, NULL, NULL, NULL, 1, 9, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5270000000000000310, 'QC-GENDER-ITEM-001', '附睾', 1, 'ITEM', 1, NULL, NULL, NULL, 1, 10, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term` AND d.`term_gender` = v.`term_gender`);
