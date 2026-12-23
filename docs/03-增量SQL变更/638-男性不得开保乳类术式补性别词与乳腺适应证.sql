-- ============================================================
-- 638 男性患者开保乳类术式不拦：补性别词表与乳腺适应证
-- 背景：仿真造出一台「男 · 64 岁 · 甲状腺结节诊断 · 乳腺部分切除术」，
--       提交到 HIS 手术申请时一路通过。原因两层：
--       ① QC-GENDER-OP-001 的女性专属词表只收到子宫/卵巢等，乳腺整体被排除在外，
--          注释理由是「乳腺男女都做」——但保乳、区段、旋切、活检是腺体术式，男性不做
--          （男性乳腺发育做的是皮下乳腺组织切除，术式名不落这些词）；
--       ② QC-OP-INDICATION-001 没有「乳腺」这条术式关键词，甲状腺结节的诊断配乳腺术式
--          照样通过适应证判定。
-- 口径：①只收男性确实不做的腺体术式，乳腺癌根治/改良根治不入表（男性患病极少但真实，
--       由适应证规则判「诊断里有没有乳腺疾病」）；②适应证侧按「术式名含乳腺 → 诊断须含乳腺」，
--       不限性别，女性拿甲状腺结节的诊断开乳腺术式同样拦。
-- 幂等：按 (rule_code, term, target_term) 判重，重放 0 行。
-- ============================================================

-- ----------------------------
-- ① 性别词表：女性专属补 5 条腺体术式词
-- ----------------------------
INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `target_term`,
     `age_min`, `age_max`, `age_unit`, `sort_order`, `status`, `create_by`, `create_time`,
     `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 6380000000000000101 AS `id`, 'QC-GENDER-OP-001' AS `rule_code`, '乳腺部分切除' AS `term`, 2 AS `term_gender`, 'BODY_PART' AS `term_type`, 1 AS `match_mode`, NULL AS `target_term`, NULL AS `age_min`, NULL AS `age_max`, 1 AS `age_unit`, 11 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-23 10:20:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-23 10:20:00' AS `update_time`, 0 AS `del_flag`, '保乳类术式，男性不做' AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 6380000000000000102, 'QC-GENDER-OP-001', '乳腺区段', 2, 'BODY_PART', 1, NULL, NULL, NULL, 1, 12, 1, 'admin', '2026-12-23 10:20:00', 'admin', '2026-12-23 10:20:00', 0, '保乳类术式，男性不做', 1, 1 UNION ALL
    SELECT 6380000000000000103, 'QC-GENDER-OP-001', '乳腺旋切', 2, 'BODY_PART', 1, NULL, NULL, NULL, 1, 13, 1, 'admin', '2026-12-23 10:20:00', 'admin', '2026-12-23 10:20:00', 0, '微创旋切活检，男性不做', 1, 1 UNION ALL
    SELECT 6380000000000000104, 'QC-GENDER-OP-001', '乳腺活检', 2, 'BODY_PART', 1, NULL, NULL, NULL, 1, 14, 1, 'admin', '2026-12-23 10:20:00', 'admin', '2026-12-23 10:20:00', 0, '腺体活检，男性不做', 1, 1 UNION ALL
    SELECT 6380000000000000105, 'QC-GENDER-OP-001', '保乳', 2, 'BODY_PART', 1, NULL, NULL, NULL, 1, 15, 1, 'admin', '2026-12-23 10:20:00', 'admin', '2026-12-23 10:20:00', 0, '保乳手术，男性不做', 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term`
                    AND IFNULL(d.`target_term`, '') = IFNULL(v.`target_term`, ''));

-- ----------------------------
-- ② 适应证词表：术式名含「乳腺」→ 住院诊断须含「乳腺」或「乳房」（不限性别）
--    两行同术式 = 任一诊断满足即通过（规则本来就这么设计）：诊断写「乳腺纤维腺瘤」命中前者，
--    写「乳房良性肿瘤」命中后者，只配「乳腺」会把后者误判成适应证不符
-- ----------------------------
INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `target_term`,
     `age_min`, `age_max`, `age_unit`, `sort_order`, `status`, `create_by`, `create_time`,
     `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 6380000000000000201 AS `id`, 'QC-OP-INDICATION-001' AS `rule_code`, '乳腺' AS `term`, 0 AS `term_gender`, 'OPERATION' AS `term_type`, 1 AS `match_mode`, '乳腺' AS `target_term`, NULL AS `age_min`, NULL AS `age_max`, 1 AS `age_unit`, 17 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-23 10:20:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-23 10:20:00' AS `update_time`, 0 AS `del_flag`, '乳腺术式须有乳腺疾病诊断，避免甲状腺/其他病种套乳腺术式' AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 6380000000000000202, 'QC-OP-INDICATION-001', '乳腺', 0, 'OPERATION', 1, '乳房', NULL, NULL, 1, 18, 1, 'admin', '2026-12-23 10:20:00', 'admin', '2026-12-23 10:20:00', 0, '诊断写「乳房」的（乳房良性肿瘤/乳房肿块）同样算支持乳腺术式', 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term`
                    AND IFNULL(d.`target_term`, '') = IFNULL(v.`target_term`, ''));

-- 回查
SELECT rule_code, term, term_gender, target_term, sort_order, status
FROM `biz_qc_rule_term`
WHERE `rule_code` IN ('QC-GENDER-OP-001', 'QC-OP-INDICATION-001')
ORDER BY rule_code, term_gender, sort_order;