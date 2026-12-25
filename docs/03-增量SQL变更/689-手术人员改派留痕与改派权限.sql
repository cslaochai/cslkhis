-- 689 手术人员改派留痕与改派权限
-- 依据：《医疗机构手术分级管理办法》（国卫办医政发〔2022〕18号）第十六条「三、四级手术逐项授予术者权限」、
--      术中须变更术者的要请示上级医师、必要时报医务部门并重新取得患者同意；
--      《手术安全核查制度》（卫办医政发〔2010〕41号）三方（手术医师、麻醉医师、手术室护士）在麻醉前、
--      手术开始前、离室前核查签名 —— 人员换了，核查就必须重做，所以改派要把「已核对」退回「已排期」。
-- 真实医院做法：术前一日的排程核对与人员/器械统一调配权在手术协调员（手术室护士长兼）与手术排程护士；
--      术中动态分台另走「分台单」（麻醉住院总 + 手术室护站双签），不在排台里改。

-- 1. 改派留痕表（谁把谁换成谁、为什么换、谁操作的）
CREATE TABLE IF NOT EXISTS `biz_operation_team_change` (
  `id` bigint NOT NULL COMMENT '改派记录ID（雪花）',
  `apply_id` bigint NOT NULL COMMENT '手术申请单ID',
  `apply_no` varchar(32) DEFAULT NULL COMMENT '手术申请单号（快照）',
  `role_type` tinyint NOT NULL COMMENT '变更角色（1-主刀医师 2-助手 3-麻醉医师 4-巡回护士 5-洗手（器械）护士）',
  `old_employee_id` bigint DEFAULT NULL COMMENT '原担任人ID',
  `old_employee_name` varchar(64) DEFAULT NULL COMMENT '原担任人姓名（快照）',
  `new_employee_id` bigint NOT NULL COMMENT '新担任人ID',
  `new_employee_name` varchar(64) DEFAULT NULL COMMENT '新担任人姓名（快照）',
  `reason` varchar(200) NOT NULL COMMENT '变更原因',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人ID',
  `operator_name` varchar(64) DEFAULT NULL COMMENT '操作人姓名（快照）',
  `change_time` datetime DEFAULT NULL COMMENT '变更时间',
  `del_flag` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志（0-正常 1-已删除）',
  `create_by_id` bigint NOT NULL DEFAULT 0 COMMENT '创建人ID',
  `create_by` varchar(64) NOT NULL DEFAULT '' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by_id` bigint NOT NULL DEFAULT 0 COMMENT '更新人ID',
  `update_by` varchar(64) NOT NULL DEFAULT '' COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_otc_apply` (`apply_id`),
  KEY `idx_otc_new_emp` (`new_employee_id`),
  KEY `idx_otc_change_time` (`change_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='手术人员改派留痕（换主刀/助手/麻醉/巡回/洗手护士）';

-- 2. 按钮码：手术人员改派（隐藏按钮，与「手术排台」并列挂在「手术排期」下）
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`,
  `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `update_by`, `del_flag`, `remark`,
  `create_by_id`, `update_by_id`)
SELECT 8930000000000000122, '手术人员改派', 306, 4, 3, NULL, NULL, 'ipd.surgery.reassign',
  NULL, 'ipd:surgery:reassign', 0, 0, 1, 0, 1, 'sql689', 'sql689', 0, '换主刀/助手/麻醉/巡回/洗手护士（手术室调度、科护士长、科主任）',
  1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'ipd:surgery:reassign' AND `del_flag` = 0);

-- 3. 授权：手术室调度（10055）、科护士长（10040）、科主任（10037）
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `update_by`, `create_by_id`, `update_by_id`)
SELECT 9223122300000000301, r.`id`, 8930000000000000122, 'sql689', 'sql689', 1, 1
FROM `sys_role` r
WHERE r.`role_code` = '10055' AND r.`del_flag` = 0
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm WHERE rm.`role_id` = r.`id` AND rm.`menu_id` = 8930000000000000122);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `update_by`, `create_by_id`, `update_by_id`)
SELECT 9223122300000000302, r.`id`, 8930000000000000122, 'sql689', 'sql689', 1, 1
FROM `sys_role` r
WHERE r.`role_code` = '10040' AND r.`del_flag` = 0
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm WHERE rm.`role_id` = r.`id` AND rm.`menu_id` = 8930000000000000122);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `update_by`, `create_by_id`, `update_by_id`)
SELECT 9223122300000000303, r.`id`, 8930000000000000122, 'sql689', 'sql689', 1, 1
FROM `sys_role` r
WHERE r.`role_code` = '10037' AND r.`del_flag` = 0
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm WHERE rm.`role_id` = r.`id` AND rm.`menu_id` = 8930000000000000122);
