-- =====================================================================
-- 591-权限申请与临时授权到期回收（权限生命周期闭环）
-- 背景：授权只能由信息科在「角色管理」里直接改，谁批的、给到哪天、到期收没收回全无凭证。
-- 本变更把「申请 → 审批 → 授权 → 到期提醒 → 到期回收」做成可审计的一条链。
-- 口径：本系统的「权限」= 岗位（角色 × 科室），所以授权与回收都落在 sys_employee_post。
-- =====================================================================

-- 1. 申请单
CREATE TABLE IF NOT EXISTS `sys_perm_apply` (
  `id` bigint NOT NULL COMMENT '主键',
  `apply_no` varchar(32) NOT NULL COMMENT '申请单号（PA+yyyyMMdd+4位当日序号）',
  `apply_type` tinyint NOT NULL DEFAULT '1' COMMENT '申请类型（1-临时角色授权）',
  `employee_id` bigint NOT NULL COMMENT '被授权员工ID',
  `employee_name` varchar(50) NOT NULL COMMENT '被授权员工姓名（快照）',
  `dept_id` bigint NOT NULL COMMENT '授权科室ID（岗位落点）',
  `dept_name` varchar(100) NOT NULL COMMENT '授权科室名称（快照）',
  `role_id` bigint NOT NULL COMMENT '授权角色ID',
  `role_name` varchar(50) NOT NULL COMMENT '授权角色名称（快照）',
  `valid_from` date NOT NULL COMMENT '生效日期',
  `valid_until` date NOT NULL COMMENT '失效日期（含当日）',
  `reason` varchar(500) NOT NULL COMMENT '申请理由',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-待审批 2-已生效 3-已驳回 4-已撤销 5-已到期回收 6-已提前回收）',
  `post_id` bigint COMMENT '落地的员工岗位ID（回收按它下线）',
  `approver_id` bigint COMMENT '审批人ID',
  `approver_name` varchar(50) COMMENT '审批人姓名',
  `approve_time` datetime COMMENT '审批时间',
  `approve_remark` varchar(500) COMMENT '审批意见',
  `remind_time` datetime COMMENT '到期提醒发送时间',
  `recycle_time` datetime COMMENT '回收时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_apply_no` (`apply_no`),
  KEY `idx_emp` (`employee_id`),
  KEY `idx_status_until` (`status`, `valid_until`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='权限申请单（临时授权的审批与到期回收凭证）';

-- 2. 岗位来源：区分人工配置与临时授权，员工档案保存时不得覆盖临时岗位
ALTER TABLE `sys_employee_post`
  ADD COLUMN `grant_source` tinyint NOT NULL DEFAULT '1' COMMENT '岗位来源（1-人工配置 2-权限申请临时授权）' AFTER `expire_date`,
  ADD COLUMN `apply_id` bigint COMMENT '来源权限申请ID' AFTER `grant_source`,
  ADD KEY `idx_apply` (`apply_id`);

-- 3. 菜单与按钮码（系统管理 → 权限申请）
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_by_id`, `update_by`, `update_by_id`, `remark`)
SELECT 1110, '权限申请', 1100, 7, 2, '/system/permApply', NULL, 'system/permApply', 'DocumentChecked', 'system:permApply:list', 0, 0, 1, 1, 1, 'system', 0, 'system', 0, '临时授权的申请、审批与到期回收'
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 1110 OR `menu_key` = 'system/permApply');

INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_by_id`, `update_by`, `update_by_id`, `remark`)
SELECT 11071, '提交申请', 1110, 1, 3, NULL, NULL, 'system:permApply:add', NULL, 'system:permApply:add', 0, 0, 1, 1, 1, 'system', 0, 'system', 0, '提交临时授权申请'
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 11071 OR `permission` = 'system:permApply:add');

INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_by_id`, `update_by`, `update_by_id`, `remark`)
SELECT 11072, '审批', 1110, 2, 3, NULL, NULL, 'system:permApply:approve', NULL, 'system:permApply:approve', 0, 0, 1, 1, 1, 'system', 0, 'system', 0, '通过/驳回申请单，提前回收'
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 11072 OR `permission` = 'system:permApply:approve');

INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_by_id`, `update_by`, `update_by_id`, `remark`)
SELECT 11073, '撤销/回收', 1110, 3, 3, NULL, NULL, 'system:permApply:revoke', NULL, 'system:permApply:revoke', 0, 0, 1, 1, 1, 'system', 0, 'system', 0, '申请人撤回待审批单'
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 11073 OR `permission` = 'system:permApply:revoke');

-- 4. 角色授权：管理者发起，信息科审批（职责分离）
--    发起：系统管理员(1)、病区护士长(10)、医务科管理员(26)、科主任(27)、护理部主任(29)、信息科管理员(33)
--    审批：系统管理员(1)、信息科管理员(33)
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_by_id`, `update_by`, `update_by_id`)
SELECT 9110710000000000000 + r.id * 10000 + (m.id % 10000), r.id, m.id, 'system', 0, 'system', 0
FROM `sys_role` r
JOIN `sys_menu` m ON m.id IN (1110, 11071, 11073)
WHERE r.id IN (1, 10, 26, 27, 29, 33)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_by_id`, `update_by`, `update_by_id`)
SELECT 9110710000002000000 + r.id * 10000 + 72, r.id, m.id, 'system', 0, 'system', 0
FROM `sys_role` r
JOIN `sys_menu` m ON m.id = 11072
WHERE r.id IN (1, 33)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);

-- 5. 生效提示：执行后清一次权限缓存（或走「角色管理 → 刷新全部缓存」）
--    redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del

