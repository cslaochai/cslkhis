-- 559 体检套餐定价审批改走工作流：财务科负责人初审 + 院领导分档复审
-- 背景：原手写状态机 + checkup:package:approve 单点审批（sql/486 挂院领导）不走流程引擎、不进统一待办；
--       现改为流程定义 CHECKUP_PACKAGE_PRICE，审批动作在「统一待办」处理，口径：
--       财务科负责人（role:10058）初审 → 新套餐 或 让利额(原价合计−套餐价) > 100 元 加院领导（role:10029）。
--       流程终态由 CheckupPackageFlowResultHandler 回写 sys_checkup_package.review_status / 审批痕迹。
-- 1) 新增角色「财务科负责人」（10058）；苏凤萍（财务科）兼任该岗位（保留原审计统计员主岗位）
-- 2) 新角色授权：门户/工作台/体检中心/体检套餐/体检价格定价/统一待办/工作流-待办处理/消息待办-修改
-- 3) 流程定义 + 5 节点 + 6 流转线（id 段：定义 296430000000000007，节点 296431000000000049-53，流转线 296432000000000048-53）
-- 回查：
--   SELECT id, role_code, role_name FROM sys_role WHERE id = 48;
--   SELECT * FROM sys_employee_post WHERE role_id = 48;
--   SELECT flow_code, flow_name, status FROM sys_flow_definition WHERE flow_code = 'CHECKUP_PACKAGE_PRICE';
--   SELECT node_code, node_name, node_type, permission_flag FROM sys_flow_node WHERE definition_id = 296430000000000007 ORDER BY sort_no;
--   SELECT now_node_code, next_node_code, skip_type, condition_expr, sort_no FROM sys_flow_skip WHERE definition_id = 296430000000000007 ORDER BY sort_no;
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO `sys_role` (`id`, `role_code`, `role_name`, `role_type`, `staff_type`, `data_scope`, `sort_order`, `status`, `sign_required`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 48, '10058', '财务科负责人', 1, 5, 1, 53, 1, 0, 'sql559', NOW(), 'sql559', NOW(), 0,
       '财务科物价审核岗：负责体检套餐等市场调节价项目的日常定价审核；不做建价与修改，超阈值事项转院领导审定。', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_role` WHERE `id` = 48 OR `role_code` = '10058');

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT t.id, 48, t.menu_id, 'sql559', NOW(), 'sql559', NOW(), 1, 1
FROM (
    SELECT 4870000000000000001 AS id, 100 AS menu_id
    UNION ALL SELECT 4870000000000000002, 101
    UNION ALL SELECT 4870000000000000003, 1400
    UNION ALL SELECT 4870000000000000004, 2930
    UNION ALL SELECT 4870000000000000005, 29901
    UNION ALL SELECT 4870000000000000006, 2001
    UNION ALL SELECT 4870000000000000007, 29654
    UNION ALL SELECT 4870000000000000008, 29642
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm WHERE rm.`role_id` = 48 AND rm.`menu_id` = t.menu_id);

INSERT INTO `sys_employee_post` (`id`, `employee_id`, `role_id`, `dept_id`, `is_primary`, `effective_date`, `expire_date`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000556003, 897001434, 48, 19580079, 0, '2026-01-01', NULL, 'sql559', NOW(), 'sql559', NOW(), 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001434 AND `role_id` = 48 AND `dept_id` = 19580079);

INSERT INTO `sys_flow_definition` (`id`, `flow_code`, `flow_name`, `flow_desc`, `status`, `version`, `model_json`, `create_by`, `create_by_id`, `create_time`, `update_by`, `update_by_id`, `update_time`)
SELECT 296430000000000007, 'CHECKUP_PACKAGE_PRICE', '体检套餐定价审批',
       '体检套餐定价审核：财务科负责人初审（role:10058）→ 分档网关（新套餐 或 让利额>100 元加院领导 role:10029）→ 结束。审批动作在统一待办处理。',
       1, 1, '{"nodes":["START","APPROVE_PRICE","GW_CHANGE","APPROVE_VP","END"]}', 'sql559', 1, NOW(), 'sql559', 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_definition` WHERE `flow_code` = 'CHECKUP_PACKAGE_PRICE');

INSERT INTO `sys_flow_node` (`id`, `definition_id`, `node_code`, `node_name`, `node_type`, `permission_flag`, `node_ratio`, `ai_action`, `ai_capability_key`, `ai_template_name`, `ai_input_json`, `coordinate`, `sort_no`)
SELECT t.id, 296430000000000007, t.node_code, t.node_name, t.node_type, t.permission_flag, t.node_ratio, NULL, NULL, NULL, NULL, t.coordinate, t.sort_no
FROM (
    SELECT 296431000000000049 AS id, 'START' AS node_code, '开始' AS node_name, 0 AS node_type, NULL AS permission_flag, NULL AS node_ratio, '0,0' AS coordinate, 1 AS sort_no
    UNION ALL SELECT 296431000000000050, 'APPROVE_PRICE', '财务科负责人审核', 1, 'role:10058', '0', '200,0', 2
    UNION ALL SELECT 296431000000000051, 'GW_CHANGE', '调价分档', 4, NULL, NULL, '400,0', 3
    UNION ALL SELECT 296431000000000052, 'APPROVE_VP', '院领导审批（新套餐/大额让利）', 1, 'role:10029', '0', '600,0', 4
    UNION ALL SELECT 296431000000000053, 'END', '结束', 2, NULL, NULL, '800,0', 5
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_node` n WHERE n.`id` = t.id);

INSERT INTO `sys_flow_skip` (`id`, `definition_id`, `now_node_code`, `next_node_code`, `skip_type`, `condition_expr`, `sort_no`)
SELECT t.id, 296430000000000007, t.now_node_code, t.next_node_code, t.skip_type, t.condition_expr, t.sort_no
FROM (
    SELECT 296432000000000048 AS id, 'START' AS now_node_code, 'APPROVE_PRICE' AS next_node_code, 'PASS' AS skip_type, NULL AS condition_expr, 1 AS sort_no
    UNION ALL SELECT 296432000000000049, 'APPROVE_PRICE', 'GW_CHANGE', 'PASS', NULL, 1
    UNION ALL SELECT 296432000000000050, 'GW_CHANGE', 'APPROVE_VP', 'COND', 'isNew == 1', 1
    UNION ALL SELECT 296432000000000051, 'GW_CHANGE', 'APPROVE_VP', 'COND', 'discountAmount > 100', 2
    UNION ALL SELECT 296432000000000052, 'GW_CHANGE', 'END', 'COND', 'DEFAULT', 3
    UNION ALL SELECT 296432000000000053, 'APPROVE_VP', 'END', 'PASS', NULL, 1
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_skip` s WHERE s.`id` = t.id);

COMMIT;