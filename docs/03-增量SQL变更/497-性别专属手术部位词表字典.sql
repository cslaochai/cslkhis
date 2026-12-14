-- ============================================================
-- 497 性别专属手术部位词表（性别—术式矛盾校验规则的配置数据）
-- 说明：性别—术式矛盾判定逻辑在 OperationGenderRule，部位词表作为规则数据挂通用字典，
--       后台字典管理页可增删改，不必发版；字典为空时代码回退内置默认词表。
-- 口径：只收器官专属部位词，乳腺、甲状腺、疝气、阑尾等男女都做的术式不入表，避免子串误伤。
-- 幂等：类型按 dict_type、数据按 (dict_type, dict_label) 判断，重复执行不重复插入。
-- ============================================================

-- ----------------------------
-- 字典类型：男性专属手术部位词
-- ----------------------------
INSERT INTO `sys_dict_type`
    (`id`, `dict_type`, `dict_name`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `dict_source`, `create_by_id`, `update_by_id`)
SELECT 880000000000000911, 'his_op_gender_male_only', '男性专属手术部位词', 1,
       'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00',
       0, '性别—术式矛盾校验：只可能出现在男性手术名称中的部位（前列腺/睾丸/包皮等）', 1, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'his_op_gender_male_only');

-- ----------------------------
-- 字典类型：女性专属手术部位词
-- ----------------------------
INSERT INTO `sys_dict_type`
    (`id`, `dict_type`, `dict_name`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `dict_source`, `create_by_id`, `update_by_id`)
SELECT 880000000000000912, 'his_op_gender_female_only', '女性专属手术部位词', 1,
       'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00',
       0, '性别—术式矛盾校验：只可能出现在女性手术名称中的部位（子宫/卵巢/剖宫产等）', 1, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'his_op_gender_female_only');

-- ----------------------------
-- 字典数据：男性专属部位词
-- ----------------------------
INSERT INTO `sys_dict_data`
    (`id`, `dict_type`, `dict_label`, `dict_value`, `dict_sort`, `dict_class`, `list_class`,
     `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `dict_source`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 8920614330000000101 AS `id`, 'his_op_gender_male_only' AS `dict_type`, '前列腺' AS `dict_label`, '1' AS `dict_value`, 1 AS `dict_sort`, NULL AS `dict_class`, 'default' AS `list_class`, 0 AS `is_default`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-14 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-14 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `dict_source`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 8920614330000000102, 'his_op_gender_male_only', '睾丸', '2', 2, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000103, 'his_op_gender_male_only', '附睾', '3', 3, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000104, 'his_op_gender_male_only', '精索', '4', 4, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000105, 'his_op_gender_male_only', '阴茎', '5', 5, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000106, 'his_op_gender_male_only', '包皮', '6', 6, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000107, 'his_op_gender_male_only', '阴囊', '7', 7, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000108, 'his_op_gender_male_only', '精囊', '8', 8, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000109, 'his_op_gender_male_only', '隐睾', '9', 9, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000110, 'his_op_gender_male_only', '尿道下裂', '10', 10, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` d WHERE d.`dict_type` = v.`dict_type` AND d.`dict_label` = v.`dict_label`);

-- ----------------------------
-- 字典数据：女性专属部位词
-- ----------------------------
INSERT INTO `sys_dict_data`
    (`id`, `dict_type`, `dict_label`, `dict_value`, `dict_sort`, `dict_class`, `list_class`,
     `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
     `del_flag`, `remark`, `dict_source`, `create_by_id`, `update_by_id`)
SELECT v.* FROM (
    SELECT 8920614330000000111 AS `id`, 'his_op_gender_female_only' AS `dict_type`, '子宫' AS `dict_label`, '1' AS `dict_value`, 1 AS `dict_sort`, NULL AS `dict_class`, 'default' AS `list_class`, 0 AS `is_default`, 1 AS `status`, 'admin' AS `create_by`, '2026-12-14 00:00:00' AS `create_time`, 'admin' AS `update_by`, '2026-12-14 00:00:00' AS `update_time`, 0 AS `del_flag`, NULL AS `remark`, 1 AS `dict_source`, 1 AS `create_by_id`, 1 AS `update_by_id` UNION ALL
    SELECT 8920614330000000112, 'his_op_gender_female_only', '卵巢', '2', 2, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000113, 'his_op_gender_female_only', '输卵管', '3', 3, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000114, 'his_op_gender_female_only', '阴道', '4', 4, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000115, 'his_op_gender_female_only', '宫颈', '5', 5, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000116, 'his_op_gender_female_only', '外阴', '6', 6, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000117, 'his_op_gender_female_only', '阴唇', '7', 7, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000118, 'his_op_gender_female_only', '阴蒂', '8', 8, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000119, 'his_op_gender_female_only', '剖宫产', '9', 9, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1 UNION ALL
    SELECT 8920614330000000120, 'his_op_gender_female_only', '宫腔镜', '10', 10, NULL, 'default', 0, 1, 'admin', '2026-12-14 00:00:00', 'admin', '2026-12-14 00:00:00', 0, NULL, 1, 1, 1
) v
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` d WHERE d.`dict_type` = v.`dict_type` AND d.`dict_label` = v.`dict_label`);
