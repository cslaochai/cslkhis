-- 561 价格调整审批改走工作流：财务科负责人初审 + 院领导分档复审
-- 背景：价格管理调价单（药品/耗材/检查/检验/治疗）原由 finance:price:approve（院领导）在调价页直接审批，
--       财务科负责人（role 48 / 10058）无参与入口；现改为流程定义 PRICE_CHANGE_APPROVAL，
--       审批动作在「统一待办」处理，口径：财务科负责人（role:10058）初审 → 审批层级>1 加院领导（role:10029）终审。
--       流程终态由 PriceChangeFlowResultHandler 回写 biz_price_float_apply 状态、执行价与调价历史。
-- id 段：定义 296430000000000008，节点 296431000000000054-58，流转线 296432000000000054-59
-- 回查：
--   SELECT flow_code, flow_name, status FROM sys_flow_definition WHERE flow_code = 'PRICE_CHANGE_APPROVAL';
--   SELECT node_code, node_name, node_type, permission_flag FROM sys_flow_node WHERE definition_id = 296430000000000008 ORDER BY sort_no;
--   SELECT now_node_code, next_node_code, skip_type, condition_expr, sort_no FROM sys_flow_skip WHERE definition_id = 296430000000000008 ORDER BY sort_no;
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO `sys_flow_definition` (`id`, `flow_code`, `flow_name`, `flow_desc`, `status`, `version`, `model_json`, `create_by`, `create_by_id`, `create_time`, `update_by`, `update_by_id`, `update_time`)
SELECT 296430000000000008, 'PRICE_CHANGE_APPROVAL', '价格调整审批',
       '调价单审核：财务科负责人初审（role:10058）→ 分档网关（审批层级>1 加院领导 role:10029）→ 结束。审批动作在统一待办处理。',
       1, 1, '{"nodes":["START","APPROVE_FINANCE","GW_LEVEL","APPROVE_VP","END"]}', 'sql561', 1, NOW(), 'sql561', 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_definition` WHERE `id` = 296430000000000008 OR `flow_code` = 'PRICE_CHANGE_APPROVAL');

INSERT INTO `sys_flow_node` (`id`, `definition_id`, `node_code`, `node_name`, `node_type`, `permission_flag`, `node_ratio`, `ai_action`, `ai_capability_key`, `ai_template_name`, `ai_input_json`, `coordinate`, `sort_no`)
SELECT t.id, 296430000000000008, t.node_code, t.node_name, t.node_type, t.permission_flag, t.node_ratio, NULL, NULL, NULL, NULL, t.coordinate, t.sort_no
FROM (
    SELECT 296431000000000054 AS id, 'START' AS node_code, '开始' AS node_name, 0 AS node_type, NULL AS permission_flag, NULL AS node_ratio, '0,0' AS coordinate, 1 AS sort_no
    UNION ALL SELECT 296431000000000055, 'APPROVE_FINANCE', '财务科负责人初审', 1, 'role:10058', '0', '200,0', 2
    UNION ALL SELECT 296431000000000056, 'GW_LEVEL', '审批层级分档', 4, NULL, NULL, '400,0', 3
    UNION ALL SELECT 296431000000000057, 'APPROVE_VP', '院领导审批（超过 5% 幅度）', 1, 'role:10029', '0', '600,0', 4
    UNION ALL SELECT 296431000000000058, 'END', '结束', 2, NULL, NULL, '800,0', 5
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_node` n WHERE n.`id` = t.id OR (n.`definition_id` = 296430000000000008 AND n.`node_code` = t.node_code));

INSERT INTO `sys_flow_skip` (`id`, `definition_id`, `now_node_code`, `next_node_code`, `skip_type`, `condition_expr`, `sort_no`)
SELECT t.id, 296430000000000008, t.now_node_code, t.next_node_code, t.skip_type, t.condition_expr, t.sort_no
FROM (
    SELECT 296432000000000054 AS id, 'START' AS now_node_code, 'APPROVE_FINANCE' AS next_node_code, 'PASS' AS skip_type, NULL AS condition_expr, 1 AS sort_no
    UNION ALL SELECT 296432000000000055, 'APPROVE_FINANCE', 'GW_LEVEL', 'PASS', NULL, 1
    UNION ALL SELECT 296432000000000056, 'GW_LEVEL', 'APPROVE_VP', 'COND', 'approvalLevel > 1', 1
    UNION ALL SELECT 296432000000000057, 'GW_LEVEL', 'END', 'COND', 'DEFAULT', 2
    UNION ALL SELECT 296432000000000058, 'APPROVE_VP', 'END', 'PASS', NULL, 1
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_skip` s WHERE s.`id` = t.id OR (s.`definition_id` = 296430000000000008 AND s.`now_node_code` = t.now_node_code AND s.`next_node_code` = t.next_node_code AND s.`sort_no` = t.sort_no));

COMMIT;