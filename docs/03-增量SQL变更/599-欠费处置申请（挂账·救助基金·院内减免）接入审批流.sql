-- =====================================================================
-- 599 欠费处置申请（挂账 / 疾病应急救助基金 / 院内减免）接入审批流
-- ---------------------------------------------------------------------
-- 背景：598 让绿色通道患者在院期间不停费、不催缴，但这笔钱最终还是要落账。
--       三甲的做法是「临床先救治 → 事后把费用处置掉」：由收费处或病区对这笔欠费
--       发起处置申请，医务科核临床合理性与患者身份（是否三无、是否绿色通道病种），
--       财务科核金额与账务口径（挂账 / 救助基金 / 院内减免），两级签完才把这笔欠费
--       从「患者欠费」里摘出来。审批动作在统一待办处理，不跳业务路由。
-- 落账方式：核销不动支付流水、不动日结班结（挂账不是收到钱）。核销额记在本表
--       apply_amount，欠费口径（arrearsView / 欠费榜）在计算时扣掉 status=3 已核销的金额。
--       —— 这是唯一能让「核销」真正改变欠费额、进而解除停费闸门的方式，
--          同时不污染资金流水与收银员班结。
-- 流程：ARREARS_DISPOSAL  START → APPROVE_MEDICAL(医务科管理员 role:10036)
--       → APPROVE_FINANCE(财务科负责人 role:10058) → END，节点时限 24 小时。
-- 幂等：建表用 IF NOT EXISTS；流程/节点/菜单/授权全部按主键判存在再插。
-- =====================================================================

SET NAMES utf8mb4;

-- 1) 欠费处置申请单
CREATE TABLE IF NOT EXISTS `biz_arrears_disposal` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `disposal_no` varchar(40) NOT NULL COMMENT '处置申请号',
  `admission_id` bigint NOT NULL DEFAULT '0' COMMENT '入院ID',
  `admission_no` varchar(40) COMMENT '住院号（快照）',
  `patient_id` bigint COMMENT '患者ID',
  `patient_no` varchar(40) COMMENT '患者号（快照）',
  `patient_name` varchar(50) COMMENT '患者姓名（快照）',
  `dept_name` varchar(100) COMMENT '科室名称（快照）',
  `green_channel` varchar(20) COMMENT '绿色通道（胸痛中心/卒中中心/创伤中心；申请时快照）',
  `arrears_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '申请时欠费额（快照）',
  `apply_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '申请处置金额',
  `disposal_type` tinyint NOT NULL DEFAULT '1' COMMENT '处置方式（1-挂账待追缴 2-疾病应急救助基金 3-院内减免）',
  `reason` varchar(500) NOT NULL DEFAULT '' COMMENT '申请理由',
  `apply_status` tinyint NOT NULL DEFAULT '1' COMMENT '申请状态（1-待审批 2-待核销 3-已核销 4-已驳回 5-已作废）',
  `apply_by` varchar(64) COMMENT '申请人',
  `apply_time` datetime COMMENT '申请时间',
  `audit_by` varchar(64) COMMENT '审批人',
  `audit_time` datetime COMMENT '审批时间',
  `audit_opinion` varchar(500) COMMENT '审批意见',
  `write_off_by` varchar(64) COMMENT '核销人',
  `write_off_time` datetime COMMENT '核销时间',
  `cancel_by` varchar(64) COMMENT '作废人',
  `cancel_time` datetime COMMENT '作废时间',
  `cancel_reason` varchar(200) COMMENT '作废原因',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_disposal_no` (`disposal_no`),
  KEY `idx_disposal_admission` (`admission_id`),
  KEY `idx_disposal_status` (`apply_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='欠费处置申请单';

-- 2) 流程定义
INSERT INTO `sys_flow_definition` (`id`, `flow_code`, `flow_name`, `flow_desc`, `status`, `version`, `model_json`,
                                    `create_by`, `create_by_id`, `create_time`, `update_by`, `update_by_id`, `update_time`)
SELECT 296430000000000011, 'ARREARS_DISPOSAL', '欠费处置审批',
       '在院欠费处置申请：医务科核临床合理性与患者身份（role:10036）→ 财务科负责人核金额与账务口径（role:10058）→ 结束。审批动作在统一待办处理。',
       1, 1, '{"nodes":["START","APPROVE_MEDICAL","APPROVE_FINANCE","END"]}', 'sql599', 1, '2026-12-21 11:00:00', 'sql599', 1, '2026-12-21 11:00:00'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_definition` WHERE `flow_code` = 'ARREARS_DISPOSAL');

-- 3) 流程节点（审批节点时限 24 小时）
INSERT INTO `sys_flow_node` (`id`, `definition_id`, `node_code`, `node_name`, `node_type`, `permission_flag`, `node_ratio`,
                             `ai_action`, `ai_capability_key`, `ai_template_name`, `ai_input_json`, `coordinate`, `sort_no`, `timeout_hours`)
SELECT 296431000000000071, 296430000000000011, 'START', '开始', 0, NULL, NULL, NULL, NULL, NULL, NULL, '60,157', 1, NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_node` WHERE `id` = 296431000000000071);

INSERT INTO `sys_flow_node` (`id`, `definition_id`, `node_code`, `node_name`, `node_type`, `permission_flag`, `node_ratio`,
                             `ai_action`, `ai_capability_key`, `ai_template_name`, `ai_input_json`, `coordinate`, `sort_no`, `timeout_hours`)
SELECT 296431000000000072, 296430000000000011, 'APPROVE_MEDICAL', '医务科审核', 1, 'role:10036', '0', NULL, NULL, NULL, NULL, '234,141', 2, 24
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_node` WHERE `id` = 296431000000000072);

INSERT INTO `sys_flow_node` (`id`, `definition_id`, `node_code`, `node_name`, `node_type`, `permission_flag`, `node_ratio`,
                             `ai_action`, `ai_capability_key`, `ai_template_name`, `ai_input_json`, `coordinate`, `sort_no`, `timeout_hours`)
SELECT 296431000000000073, 296430000000000011, 'APPROVE_FINANCE', '财务科审批', 1, 'role:10058', '0', NULL, NULL, NULL, NULL, '520,141', 3, 24
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_node` WHERE `id` = 296431000000000073);

INSERT INTO `sys_flow_node` (`id`, `definition_id`, `node_code`, `node_name`, `node_type`, `permission_flag`, `node_ratio`,
                             `ai_action`, `ai_capability_key`, `ai_template_name`, `ai_input_json`, `coordinate`, `sort_no`, `timeout_hours`)
SELECT 296431000000000074, 296430000000000011, 'END', '结束', 2, NULL, NULL, NULL, NULL, NULL, NULL, '806,157', 4, NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_node` WHERE `id` = 296431000000000074);

-- 3.1) 节点连线（漏这一段，起流程会报「节点「开始」没有可用出口」）
--      ARREARS_DISPOSAL 不按金额分档：救助基金/挂账/减免都要过医务科和财务科两道，故三条都是无条件 PASS 连线
INSERT INTO `sys_flow_skip` (`id`, `definition_id`, `now_node_code`, `next_node_code`, `skip_type`, `condition_expr`, `sort_no`)
SELECT 296432000000000064, 296430000000000011, 'START', 'APPROVE_MEDICAL', 'PASS', NULL, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_skip` WHERE `definition_id` = 296430000000000011 AND `now_node_code` = 'START');

INSERT INTO `sys_flow_skip` (`id`, `definition_id`, `now_node_code`, `next_node_code`, `skip_type`, `condition_expr`, `sort_no`)
SELECT 296432000000000065, 296430000000000011, 'APPROVE_MEDICAL', 'APPROVE_FINANCE', 'PASS', NULL, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_skip` WHERE `definition_id` = 296430000000000011 AND `now_node_code` = 'APPROVE_MEDICAL');

INSERT INTO `sys_flow_skip` (`id`, `definition_id`, `now_node_code`, `next_node_code`, `skip_type`, `condition_expr`, `sort_no`)
SELECT 296432000000000066, 296430000000000011, 'APPROVE_FINANCE', 'END', 'PASS', NULL, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_skip` WHERE `definition_id` = 296430000000000011 AND `now_node_code` = 'APPROVE_FINANCE');

-- 4) 按钮权限（挂在「欠费管控」菜单 313 下，is_visible=0：审批人不需要业务菜单）
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`,
                        `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`,
                        `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 9210000000000014101, '欠费管控-发起处置', 313, 2, 3, NULL, NULL, 'charge.arrearsDisposal:add', NULL,
       'charge:arrearsDisposal:add', 0, 0, 0, 0, 1,
       'sql599', '2026-12-21 11:00:00', 'sql599', '2026-12-21 11:00:00', 0, '发起欠费处置申请（挂账/救助基金/减免）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'charge:arrearsDisposal:add');

INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`,
                        `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`,
                        `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 9210000000000014102, '欠费管控-核销落账', 313, 3, 3, NULL, NULL, 'charge.arrearsDisposal:writeoff', NULL,
       'charge:arrearsDisposal:writeoff', 0, 0, 0, 0, 1,
       'sql599', '2026-12-21 11:00:00', 'sql599', '2026-12-21 11:00:00', 0, '审批通过后把欠费核销落账（摘出欠费口径）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'charge:arrearsDisposal:writeoff');

-- 5) 授权：发起授收费员/医务科管理员/财务科负责人；核销只授财务科负责人
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000006190001, 4, 9210000000000014101, 'sql599', '2026-12-21 11:00:00', 'sql599', '2026-12-21 11:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 4 AND `menu_id` = 9210000000000014101);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000006190002, 26, 9210000000000014101, 'sql599', '2026-12-21 11:00:00', 'sql599', '2026-12-21 11:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 26 AND `menu_id` = 9210000000000014101);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000006190003, 48, 9210000000000014101, 'sql599', '2026-12-21 11:00:00', 'sql599', '2026-12-21 11:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 48 AND `menu_id` = 9210000000000014101);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000006190004, 48, 9210000000000014102, 'sql599', '2026-12-21 11:00:00', 'sql599', '2026-12-21 11:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 48 AND `menu_id` = 9210000000000014102);

COMMIT;

-- =====================================================================
-- 回查（期望见注释）
-- =====================================================================
-- SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'biz_arrears_disposal';  -- 1
-- SELECT flow_code, flow_name, status FROM sys_flow_definition WHERE flow_code = 'ARREARS_DISPOSAL';                     -- 1 行，status=1
-- SELECT node_code, node_name, permission_flag, timeout_hours FROM sys_flow_node
--  WHERE definition_id = 296430000000000011 ORDER BY sort_no;                                                            -- 4 行：START/NULL、APPROVE_MEDICAL/role:10036/24、APPROVE_FINANCE/role:10058/24、END
-- SELECT permission, is_visible FROM sys_menu WHERE permission LIKE 'charge:arrearsDisposal:%';                          -- 2 行，is_visible=0
-- SELECT r.role_name, m.permission FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE m.permission LIKE 'charge:arrearsDisposal:%';                                                                  -- 4 行
-- SELECT now_node_code, next_node_code, skip_type FROM sys_flow_skip
--  WHERE definition_id = 296430000000000011 ORDER BY sort_no;                                                           -- 3 行，全 PASS
