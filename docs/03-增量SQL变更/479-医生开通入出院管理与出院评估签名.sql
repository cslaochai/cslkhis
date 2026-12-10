-- 479 医生岗位开通「入出院管理」，用于出院评估签核
-- 背景：出院评估的「医师签名」已收口到医生/急诊医生/科主任三个岗位（DischargeAssessmentServiceImpl.DOCTOR_SIGN_ROLES）。
--       护士只能生成草稿。医生若进不了 /inpatient，评估就没有人能签。
-- 口径：只给医生（role_id=2）页面 301 + 修改 2016；不给新增 2015，医生不在护士站办入院。
--       sys_role_menu.id 非自增，显式给；先判重避免重复跑。

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9210000000000047501, 2, 301, 'sql479', NOW(), 'sql479', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 2 AND `menu_id` = 301);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9210000000000047502, 2, 2016, 'sql479', NOW(), 'sql479', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 2 AND `menu_id` = 2016);

-- 回查
-- SELECT rm.id, rm.role_id, m.id AS menu_id, m.permission
-- FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id
-- WHERE rm.role_id = 2 AND rm.menu_id IN (301, 2016);