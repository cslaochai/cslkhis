-- ============================================================
-- 529 手术侧补适应证与年龄两类规则
-- 背景：手术申请原来只有「性别—术式」一条硬拦（QC-GENDER-OP-001），
--       术式对不上诊断、年龄不在术式适用范围都放过去了，只能靠术前讨论人工发现。
-- 幂等：规则按 rule_code、词按 (rule_code, term, target_term) 判重（同一术式可对应多条备选诊断，
--       所以判重键含 target_term，不能只按 term 判）。
-- 口径：两条都只作用于住院、事前环节；未铺底即不判（不给出医生无法整改的矛盾）。
-- ============================================================

-- ----------------------------
-- 0. 码值注释同步：498 建表时词类型只列了三种、二级分类缺过敏用药，
--    527（DRUG/ITEM）与本号（OPERATION/ALLERGY）用到的新码值必须回写注释，
--    否则后台维护页的下拉与列注释各说一套。重复执行无副作用（同值重设）。
-- ----------------------------
ALTER TABLE `biz_qc_rule`
    MODIFY COLUMN `rule_type` varchar(32) NOT NULL DEFAULT ''
        COMMENT '二级分类（GENDER-性别限定 AGE-年龄限定 DIAG_MATCH-诊断适配 ITEM_EXCL-项目互斥 INDICATION-适应证限定 ALLERGY-过敏用药）';

ALTER TABLE `biz_qc_rule_term`
    MODIFY COLUMN `term_type` varchar(32) NOT NULL DEFAULT 'BODY_PART'
        COMMENT '词类型（BODY_PART-部位词 DIAG-诊断词 ITEM-项目词 DRUG-药品词 OPERATION-术式词）';

-- ----------------------------
-- 规则一：术式适应证（term 术式名关键词 / target_term 必备诊断关键词，同术式多行 = 任一诊断满足即可）
-- ----------------------------
INSERT INTO `biz_qc_rule`
    (`id`, `rule_code`, `rule_name`, `category`, `rule_type`, `severity`, `stages`,
     `exclude_dept_ids`, `encounter_scope`, `effective_from`, `effective_to`, `standard`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5290000000000000001, 'QC-OP-INDICATION-001', '术式与诊断适应证不符', 1, 'INDICATION', 3, '1',
       NULL, '2', NULL, NULL,
       '拟施术式必须在住院诊断中有对应适应证；术式与诊断不匹配属适应证不符，须补诊断或改术式',
       1, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0,
       '对齐病历质控 L01 同类逻辑性矛盾；同术式配多行诊断 = 任一满足即通过', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule` WHERE `rule_code` = 'QC-OP-INDICATION-001');

INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `target_term`,
     `age_min`, `age_max`, `age_unit`, `sort_order`, `status`, `create_by`, `create_time`,
     `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5290000000000000101 AS `id`, 'QC-OP-INDICATION-001' AS `rule_code`, '胆囊切除' AS `term`, 0 AS `term_gender`, 'OPERATION' AS `term_type`, 1 AS `match_mode`, '胆囊结石' AS `target_term`, NULL AS `age_min`, NULL AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 5290000000000000102, 'QC-OP-INDICATION-001', '胆囊切除', 0, 'OPERATION', 1, '胆囊炎', NULL, NULL, 1, 2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000103, 'QC-OP-INDICATION-001', '胆囊切除', 0, 'OPERATION', 1, '胆囊息肉', NULL, NULL, 1, 3, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000104, 'QC-OP-INDICATION-001', '阑尾切除', 0, 'OPERATION', 1, '阑尾炎', NULL, NULL, 1, 4, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000105, 'QC-OP-INDICATION-001', '剖宫产', 2, 'OPERATION', 1, '妊娠', NULL, NULL, 1, 5, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000106, 'QC-OP-INDICATION-001', '子宫切除', 2, 'OPERATION', 1, '子宫肌瘤', NULL, NULL, 1, 6, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000107, 'QC-OP-INDICATION-001', '子宫切除', 2, 'OPERATION', 1, '子宫腺肌', NULL, NULL, 1, 7, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000108, 'QC-OP-INDICATION-001', '卵巢囊肿', 2, 'OPERATION', 1, '卵巢', NULL, NULL, 1, 8, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000109, 'QC-OP-INDICATION-001', '前列腺', 1, 'OPERATION', 1, '前列腺', NULL, NULL, 1, 9, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000110, 'QC-OP-INDICATION-001', '白内障', 0, 'OPERATION', 1, '白内障', NULL, NULL, 1, 10, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000111, 'QC-OP-INDICATION-001', '疝修补', 0, 'OPERATION', 1, '疝', NULL, NULL, 1, 11, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000112, 'QC-OP-INDICATION-001', '骨折切开复位', 0, 'OPERATION', 1, '骨折', NULL, NULL, 1, 12, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000113, 'QC-OP-INDICATION-001', '骨折内固定', 0, 'OPERATION', 1, '骨折', NULL, NULL, 1, 13, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000114, 'QC-OP-INDICATION-001', '甲状腺切除', 0, 'OPERATION', 1, '甲状腺', NULL, NULL, 1, 14, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000115, 'QC-OP-INDICATION-001', '扁桃体', 0, 'OPERATION', 1, '扁桃体', NULL, NULL, 1, 15, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000116, 'QC-OP-INDICATION-001', '碎石', 0, 'OPERATION', 1, '结石', NULL, NULL, 1, 16, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term`
                    AND IFNULL(d.`target_term`, '') = IFNULL(v.`target_term`, ''));

-- ----------------------------
-- 规则二：术式与年龄适配（term 术式名关键词 + age_min/age_max，单位岁）
-- 只收"年龄本身就是适应证边界"的术式；成人儿童都做的（阑尾、疝）不入表，否则整片误伤
-- ----------------------------
INSERT INTO `biz_qc_rule`
    (`id`, `rule_code`, `rule_name`, `category`, `rule_type`, `severity`, `stages`,
     `exclude_dept_ids`, `encounter_scope`, `effective_from`, `effective_to`, `standard`,
     `sort_order`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5290000000000000002, 'QC-OP-AGE-001', '术式与患者年龄不符', 1, 'AGE', 3, '1',
       NULL, '2', NULL, NULL,
       '拟施术式必须在患者年龄段内：先天性/新生儿期术式不用于成人，老年性病变术式不用于青壮年',
       2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0,
       '对齐病历质控 L07；年龄按岁取整，14 岁整仍在 0~14 内', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule` WHERE `rule_code` = 'QC-OP-AGE-001');

INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `match_mode`, `target_term`,
     `age_min`, `age_max`, `age_unit`, `sort_order`, `status`, `create_by`, `create_time`,
     `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 5290000000000000201 AS `id`, 'QC-OP-AGE-001' AS `rule_code`, '先天性' AS `term`, 0 AS `term_gender`, 'OPERATION' AS `term_type`, 1 AS `match_mode`, NULL AS `target_term`, 0 AS `age_min`, 14 AS `age_max`, 1 AS `age_unit`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-16 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-16 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 5290000000000000202, 'QC-OP-AGE-001', '新生儿', 0, 'OPERATION', 1, NULL, 0, 0, 1, 2, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 5290000000000000203, 'QC-OP-AGE-001', '老年性', 0, 'OPERATION', 1, NULL, 60, NULL, 1, 3, 1, 'admin', '2026-12-16 00:00:00', 'admin', '2026-12-16 00:00:00', 0, NULL, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d
                  WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term`
                    AND IFNULL(d.`target_term`, '') = IFNULL(v.`target_term`, ''));
