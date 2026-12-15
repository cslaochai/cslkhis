-- ============================================================
-- 498 质控规则主表 + 规则限定词表（业务可配置规则目录）
-- 说明：对标国家医保智能审核规则库框架与医院端规则分级。规则编码、分类、控制等级、
--       触发环节、排除科室、启停状态落库后台维护；匹配词/限定值挂词表。
--       病历形式质控规则仍走 QcRuleEnum 枚举，本表承载可配置的业务逻辑性规则
--       （性别限定、年龄限定、诊断适配、项目互斥、适应证限定等）。
-- 幂等：表不存在才建；规则行按 rule_code、词行按 (rule_code, term) 判断，重复执行不重复插。
-- ============================================================

-- ----------------------------
-- biz_qc_rule 质控规则主表
-- ----------------------------
SET @ddl := IF((SELECT COUNT(*) FROM information_schema.TABLES
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_qc_rule') = 0,
  'CREATE TABLE `biz_qc_rule` (
     `id` bigint NOT NULL COMMENT ''主键ID（雪花）'',
     `rule_code` varchar(32) NOT NULL COMMENT ''规则编码（唯一，如 QC-GENDER-OP-001）'',
     `rule_name` varchar(128) NOT NULL COMMENT ''规则名称'',
     `category` tinyint NOT NULL DEFAULT ''1'' COMMENT ''一级分类（1-医疗类 2-管理类 3-政策类）'',
     `rule_type` varchar(32) NOT NULL DEFAULT '''' COMMENT ''二级分类（GENDER-性别限定 AGE-年龄限定 DIAG_MATCH-诊断适配 ITEM_EXCL-项目互斥 INDICATION-适应证限定）'',
     `severity` tinyint NOT NULL DEFAULT ''1'' COMMENT ''控制等级（对齐 QcSeverityEnum：1-提示 2-重要 3-否决；提示级只告警，否决/重要级阻断保存）'',
     `stages` varchar(32) COMMENT ''触发环节（逗号分隔：1-事前开单 2-事中执行/记账 3-事后结算清单/病案；空=全部环节生效）'',
     `exclude_dept_ids` varchar(255) COMMENT ''排除科室ID（逗号分隔；空=全院生效）'',
     `standard` varchar(500) COMMENT ''规则定义/评价标准'',
     `sort_order` int NOT NULL DEFAULT ''0'' COMMENT ''同分类内排序'',
     `status` tinyint NOT NULL DEFAULT ''1'' COMMENT ''状态（1-启用 0-停用）'',
     `create_by` varchar(64) NOT NULL COMMENT ''创建人'',
     `create_time` datetime NOT NULL DEFAULT (now()) COMMENT ''创建时间'',
     `update_by` varchar(64) NOT NULL COMMENT ''更新人'',
     `update_time` datetime NOT NULL DEFAULT (now()) COMMENT ''更新时间'',
     `del_flag` tinyint NOT NULL DEFAULT ''0'' COMMENT ''删除标志（0-正常 1-删除）'',
     `remark` varchar(512) COMMENT ''备注'',
     `create_by_id` bigint NOT NULL COMMENT ''创建人ID'',
     `update_by_id` bigint NOT NULL COMMENT ''更新人ID'',
     PRIMARY KEY (`id`),
     UNIQUE KEY `uk_qc_rule_code` (`rule_code`),
     KEY `idx_qc_rule_type` (`rule_type`,`status`)
   ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT=''质控规则主表''',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

-- ----------------------------
-- biz_qc_rule_term 规则限定词表
-- ----------------------------
SET @ddl := IF((SELECT COUNT(*) FROM information_schema.TABLES
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_qc_rule_term') = 0,
  'CREATE TABLE `biz_qc_rule_term` (
     `id` bigint NOT NULL COMMENT ''主键ID（雪花）'',
     `rule_code` varchar(32) NOT NULL COMMENT ''关联规则编码'',
     `term` varchar(64) NOT NULL COMMENT ''匹配词（部位/诊断/项目名称片段，子串匹配）'',
     `term_gender` tinyint NOT NULL DEFAULT ''0'' COMMENT ''词适用性别（1-男专属 2-女专属 0/空-通用词）'',
     `term_type` varchar(32) NOT NULL DEFAULT ''BODY_PART'' COMMENT ''词类型（BODY_PART-部位词 DIAG-诊断词 ITEM-项目词）'',
     `sort_order` int NOT NULL DEFAULT ''0'' COMMENT ''同规则内排序'',
     `status` tinyint NOT NULL DEFAULT ''1'' COMMENT ''状态（1-启用 0-停用）'',
     `create_by` varchar(64) NOT NULL COMMENT ''创建人'',
     `create_time` datetime NOT NULL DEFAULT (now()) COMMENT ''创建时间'',
     `update_by` varchar(64) NOT NULL COMMENT ''更新人'',
     `update_time` datetime NOT NULL DEFAULT (now()) COMMENT ''更新时间'',
     `del_flag` tinyint NOT NULL DEFAULT ''0'' COMMENT ''删除标志（0-正常 1-删除）'',
     `remark` varchar(512) COMMENT ''备注'',
     `create_by_id` bigint NOT NULL COMMENT ''创建人ID'',
     `update_by_id` bigint NOT NULL COMMENT ''更新人ID'',
     PRIMARY KEY (`id`),
     KEY `idx_qc_term_rule` (`rule_code`,`status`)
   ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT=''质控规则限定词表''',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

-- ----------------------------
-- 铺底：性别—手术操作矛盾规则（对齐病历质控 L01 的手术操作侧同类规则）
-- ----------------------------
INSERT INTO `biz_qc_rule`
    (`id`, `rule_code`, `rule_name`, `category`, `rule_type`, `severity`, `stages`,
     `exclude_dept_ids`, `standard`, `sort_order`, `status`, `create_by`, `create_time`,
     `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 4980000000000000001, 'QC-GENDER-OP-001', '性别与手术操作矛盾', 1, 'GENDER', 3, '1,2',
       NULL, '患者性别须与手术操作部位一致：男性专属术式（前列腺/睾丸/包皮等）不得挂女性患者，女性专属术式（子宫/卵巢/剖宫产等）同理',
       1, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0,
       '对齐病历质控 L01「性别与诊断矛盾」，手术操作侧同类逻辑性规则', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule` WHERE `rule_code` = 'QC-GENDER-OP-001');

-- ----------------------------
-- 铺底：男性专属部位词（term_gender=1）
-- ----------------------------
INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `sort_order`, `status`,
     `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
     `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 4980000000000000101 AS `id`, 'QC-GENDER-OP-001' AS `rule_code`, '前列腺' AS `term`, 1 AS `term_gender`, 'BODY_PART' AS `term_type`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-14 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-14 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 4980000000000000102, 'QC-GENDER-OP-001', '睾丸', 1, 'BODY_PART', 2, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000103, 'QC-GENDER-OP-001', '附睾', 1, 'BODY_PART', 3, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000104, 'QC-GENDER-OP-001', '精索', 1, 'BODY_PART', 4, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000105, 'QC-GENDER-OP-001', '阴茎', 1, 'BODY_PART', 5, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000106, 'QC-GENDER-OP-001', '包皮', 1, 'BODY_PART', 6, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000107, 'QC-GENDER-OP-001', '阴囊', 1, 'BODY_PART', 7, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000108, 'QC-GENDER-OP-001', '精囊', 1, 'BODY_PART', 8, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000109, 'QC-GENDER-OP-001', '隐睾', 1, 'BODY_PART', 9, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000110, 'QC-GENDER-OP-001', '尿道下裂', 1, 'BODY_PART', 10, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term`);

-- ----------------------------
-- 铺底：女性专属部位词（term_gender=2）
-- ----------------------------
INSERT INTO `biz_qc_rule_term`
    (`id`, `rule_code`, `term`, `term_gender`, `term_type`, `sort_order`, `status`,
     `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
     `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 4980000000000000111 AS `id`, 'QC-GENDER-OP-001' AS `rule_code`, '子宫' AS `term`, 2 AS `term_gender`, 'BODY_PART' AS `term_type`, 1 AS `sort_order`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-14 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-14 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 4980000000000000112, 'QC-GENDER-OP-001', '卵巢', 2, 'BODY_PART', 2, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000113, 'QC-GENDER-OP-001', '输卵管', 2, 'BODY_PART', 3, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000114, 'QC-GENDER-OP-001', '阴道', 2, 'BODY_PART', 4, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000115, 'QC-GENDER-OP-001', '宫颈', 2, 'BODY_PART', 5, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000116, 'QC-GENDER-OP-001', '外阴', 2, 'BODY_PART', 6, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000117, 'QC-GENDER-OP-001', '阴唇', 2, 'BODY_PART', 7, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000118, 'QC-GENDER-OP-001', '阴蒂', 2, 'BODY_PART', 8, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000119, 'QC-GENDER-OP-001', '剖宫产', 2, 'BODY_PART', 9, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1 UNION ALL
    SELECT 4980000000000000120, 'QC-GENDER-OP-001', '宫腔镜', 2, 'BODY_PART', 10, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `biz_qc_rule_term` d WHERE d.`rule_code` = v.`rule_code` AND d.`term` = v.`term`);
