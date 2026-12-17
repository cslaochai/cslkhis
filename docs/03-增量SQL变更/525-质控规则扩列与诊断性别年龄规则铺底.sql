-- ============================================================
-- 525 质控规则扩列 + 诊断性别/年龄矛盾规则铺底
-- 说明：498 建的 biz_qc_rule / biz_qc_rule_term 只够"词表 + 子串匹配"，承载不了
--       诊断适配需要的匹配方式、年龄区间、适用就诊类型与生效期，本文件补齐这四类维度，
--       并铺底两条诊断侧规则（性别矛盾、年龄矛盾）。
--       规则主数据（sys_icd10）不加任何业务列：目录走医保贯标覆盖导入，规则走院内维护，
--       混在一张表里下次贯标整表导入会把院内规则冲掉。
-- 幂等：加列前查 information_schema.COLUMNS；规则按 rule_code、词按 (rule_code, term, term_gender) 判重。
-- 注意：severity 与 QcRuleEnum 的 L01/L07 保持一致（3-否决），引擎当前以枚举为准，
--       本列供后台维护页与后续按库取级的场景使用。
-- ============================================================

-- ----------------------------
-- biz_qc_rule 扩列：适用就诊类型 + 生效期
-- ----------------------------
SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_qc_rule'
                   AND COLUMN_NAME = 'encounter_scope') = 0,
  'ALTER TABLE `biz_qc_rule` ADD COLUMN `encounter_scope` varchar(16) DEFAULT NULL
     COMMENT ''适用就诊类型（逗号分隔：1-门诊 2-住院 3-急诊；空=全部）''',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_qc_rule'
                   AND COLUMN_NAME = 'effective_from') = 0,
  'ALTER TABLE `biz_qc_rule` ADD COLUMN `effective_from` date DEFAULT NULL
     COMMENT ''生效日期（空=不限制起点）''',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_qc_rule'
                   AND COLUMN_NAME = 'effective_to') = 0,
  'ALTER TABLE `biz_qc_rule` ADD COLUMN `effective_to` date DEFAULT NULL
     COMMENT ''失效日期（空=不限制终点）''',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

-- ----------------------------
-- biz_qc_rule_term 扩列：匹配方式 + 年龄区间（单位）
-- ----------------------------
SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_qc_rule_term'
                   AND COLUMN_NAME = 'match_mode') = 0,
  'ALTER TABLE `biz_qc_rule_term` ADD COLUMN `match_mode` tinyint NOT NULL DEFAULT ''1''
     COMMENT ''匹配方式（1-子串 2-前缀 3-精确 4-编码段 5-正则）''',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_qc_rule_term'
                   AND COLUMN_NAME = 'age_min') = 0,
  'ALTER TABLE `biz_qc_rule_term` ADD COLUMN `age_min` int DEFAULT NULL
     COMMENT ''适用年龄下限（含端点；空=不限）''',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_qc_rule_term'
                   AND COLUMN_NAME = 'age_max') = 0,
  'ALTER TABLE `biz_qc_rule_term` ADD COLUMN `age_max` int DEFAULT NULL
     COMMENT ''适用年龄上限（含端点；空=不限）''',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_qc_rule_term'
                   AND COLUMN_NAME = 'age_unit') = 0,
  'ALTER TABLE `biz_qc_rule_term` ADD COLUMN `age_unit` tinyint DEFAULT ''1''
     COMMENT ''年龄单位（1-岁 2-月 3-天）''',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

-- ----------------------------
-- 铺底规则一：性别与诊断矛盾
-- ----------------------------
INSERT INTO `biz_qc_rule`
    (`id`, `rule_code`, `rule_name`, `category`, `rule_type`, `severity`, `stages`,
     `exclude_dept_ids`, `encounter_scope`, `effective_from`, `effective_to`, `standard`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5250000000000000001, 'QC-GENDER-DIAG-001', '性别与诊断矛盾', 1, 'GENDER', 3, '2,3',
       NULL, '1,2,3', NULL, NULL,
       '诊断须与患者性别一致：女性专属诊断（妊娠/分娩/子宫/卵巢/宫颈等，ICD-10 C53-C58、N80-N98）不得用于男性患者，男性专属诊断（前列腺/睾丸/阴茎等，C60-C63）不得用于女性患者',
       1, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0,
       '对齐病历质控 L01；词表按 match_mode 区分中文片段与 ICD 编码段', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule` WHERE `rule_code` = 'QC-GENDER-DIAG-001');

-- 女性专属编码段（match_mode=4 编码段，term_gender=2）
INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `age_min`, `age_max`, `age_unit`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
     `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5250000000000000101 AS `id`, 'QC-GENDER-DIAG-001' AS `rule_code`, 'C53-C58' AS `term`, 2 AS `term_gender`, 'DIAG' AS `term_type`, 4 AS `match_mode`, NULL AS `age_min`, NULL AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, '宫颈至胎盘恶性肿瘤' AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 5250000000000000102, 'QC-GENDER-DIAG-001', 'C60-C63', 1, 'DIAG', 4, NULL, NULL, 1, 2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, '阴茎至男性生殖器官恶性肿瘤', 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term` AND d.`term_gender` = v.`term_gender`);

-- 女性专属诊断词（match_mode=1 子串，term_gender=2）
INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `age_min`, `age_max`, `age_unit`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
     `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5250000000000000111 AS `id`, 'QC-GENDER-DIAG-001' AS `rule_code`, '妊娠' AS `term`, 2 AS `term_gender`, 'DIAG' AS `term_type`, 1 AS `match_mode`, NULL AS `age_min`, NULL AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 5250000000000000112, 'QC-GENDER-DIAG-001', '分娩', 2, 'DIAG', 1, NULL, NULL, 1, 2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5250000000000000113, 'QC-GENDER-DIAG-001', '子宫', 2, 'DIAG', 1, NULL, NULL, 1, 3, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5250000000000000114, 'QC-GENDER-DIAG-001', '卵巢', 2, 'DIAG', 1, NULL, NULL, 1, 4, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5250000000000000115, 'QC-GENDER-DIAG-001', '月经', 2, 'DIAG', 1, NULL, NULL, 1, 5, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5250000000000000116, 'QC-GENDER-DIAG-001', '输卵管', 2, 'DIAG', 1, NULL, NULL, 1, 6, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5250000000000000117, 'QC-GENDER-DIAG-001', '阴道', 2, 'DIAG', 1, NULL, NULL, 1, 7, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5250000000000000118, 'QC-GENDER-DIAG-001', '宫颈', 2, 'DIAG', 1, NULL, NULL, 1, 8, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5250000000000000119, 'QC-GENDER-DIAG-001', '胎盘', 2, 'DIAG', 1, NULL, NULL, 1, 9, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5250000000000000120, 'QC-GENDER-DIAG-001', '产褥', 2, 'DIAG', 1, NULL, NULL, 1, 10, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5250000000000000121, 'QC-GENDER-DIAG-001', '剖宫产', 2, 'DIAG', 1, NULL, NULL, 1, 11, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term` AND d.`term_gender` = v.`term_gender`);

-- 男性专属诊断词（match_mode=1 子串，term_gender=1）
INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `age_min`, `age_max`, `age_unit`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
     `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5250000000000000131 AS `id`, 'QC-GENDER-DIAG-001' AS `rule_code`, '前列腺' AS `term`, 1 AS `term_gender`, 'DIAG' AS `term_type`, 1 AS `match_mode`, NULL AS `age_min`, NULL AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 5250000000000000132, 'QC-GENDER-DIAG-001', '睾丸', 1, 'DIAG', 1, NULL, NULL, 1, 2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5250000000000000133, 'QC-GENDER-DIAG-001', '精囊', 1, 'DIAG', 1, NULL, NULL, 1, 3, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5250000000000000134, 'QC-GENDER-DIAG-001', '阴茎', 1, 'DIAG', 1, NULL, NULL, 1, 4, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5250000000000000135, 'QC-GENDER-DIAG-001', '附睾', 1, 'DIAG', 1, NULL, NULL, 1, 5, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term` AND d.`term_gender` = v.`term_gender`);

-- ----------------------------
-- 铺底规则二：年龄与诊断矛盾
-- 区间语义 = 该诊断的"适用年龄"，患者落在区间外即命中；空端点表示该侧不限
-- ----------------------------
INSERT INTO `biz_qc_rule`
    (`id`, `rule_code`, `rule_name`, `category`, `rule_type`, `severity`, `stages`,
     `exclude_dept_ids`, `encounter_scope`, `effective_from`, `effective_to`, `standard`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5250000000000000002, 'QC-AGE-DIAG-001', '年龄与诊断矛盾', 1, 'AGE', 3, '2,3',
       NULL, '1,2,3', NULL, NULL,
       '诊断须与患者年龄相符：小儿/儿童期诊断仅适用于 0~14 岁，新生儿期诊断仅适用于不满 1 岁，老年期诊断仅适用于 60 岁及以上',
       2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0,
       '对齐病历质控 L07；年龄按岁取整判定，月/天精度需患者出生日期', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule` WHERE `rule_code` = 'QC-AGE-DIAG-001');

INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `age_min`, `age_max`, `age_unit`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
     `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5250000000000000301 AS `id`, 'QC-AGE-DIAG-001' AS `rule_code`, '小儿' AS `term`, 0 AS `term_gender`, 'DIAG' AS `term_type`, 1 AS `match_mode`, 0 AS `age_min`, 14 AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, '儿科年龄段诊断，如小儿支气管炎/小儿肺炎' AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 5250000000000000302, 'QC-AGE-DIAG-001', '儿童', 0, 'DIAG', 1, 0, 14, 1, 2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, '儿科年龄段诊断', 1, 1 UNION ALL
    SELECT 5250000000000000303, 'QC-AGE-DIAG-001', '新生儿', 0, 'DIAG', 1, 0, 0, 1, 3, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, '按岁取整：0 岁即不满 1 岁，月/天精度待出生日期接入', 1, 1 UNION ALL
    SELECT 5250000000000000304, 'QC-AGE-DIAG-001', '老年性', 0, 'DIAG', 1, 60, NULL, 1, 4, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, '老年期诊断', 1, 1 UNION ALL
    SELECT 5250000000000000305, 'QC-AGE-DIAG-001', '阿尔茨海默', 0, 'DIAG', 1, 60, NULL, 1, 5, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, '老年期诊断', 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term` AND d.`term_gender` = v.`term_gender`);
