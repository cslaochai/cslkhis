-- 500 药品入库单审核接入工作流
--
-- 目标：入库单生成后「立即进流程」，审核动作统一在「统一待办」处理，
--       入库单页不再提供审核按钮（/drugInbound/audit 已下线，只保留「入库」与「取消」）。
--
-- 审批链（一级，或签）：
--   START → APPROVE_PHARMACIST（药事复核：药剂师 role:10016 或临床药师 role:10024）→ END
--
-- 为什么是药师复核：入库单由药库管理员制单，实物到货需要药学侧复核批号/效期/数量后才允许入库。
-- 系统当前没有「药剂科主任」角色，先用药剂师 / 临床药师或签（16 人在岗，不会因单人休假卡死）；
-- 后续补该角色时只改本文件 permission_flag，不动业务代码。
--
-- 内控：引擎禁止「发起人审批自己发起的实例」，药库管理员(10047)看不到自己制单的通过按钮。
-- 驳回：实例 REJECTED → 入库单置 4-已取消，cancel_reason 记「审批驳回：<意见>」，
--       制单人可在页面点「重新提交审批」把单据置回待审核并重开一轮。
-- 幂等：定义按 id / flow_code 判重，节点与连线按 definition_id 判重，可重复执行。

SET NAMES utf8mb4;
START TRANSACTION;

-- 1. 流程定义
INSERT INTO `sys_flow_definition`
(`id`, `flow_code`, `flow_name`, `flow_desc`, `status`, `version`, `model_json`,
 `create_by`, `create_by_id`, `create_time`, `update_by`, `update_by_id`, `update_time`)
SELECT 296430000000000004, 'DRUG_INBOUND', '药品入库审核',
       '药品入库单生成后由药学侧复核（药剂师 / 临床药师或签），审核通过才允许入库。审批动作在统一待办处理。',
       1, 1, '{"nodes":["START","APPROVE_PHARMACIST","END"]}',
       'sql500', 1, NOW(), 'sql500', 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_definition`
                   WHERE `id` = 296430000000000004 OR `flow_code` = 'DRUG_INBOUND');

-- 2. 节点（0-开始 1-审批 2-结束；node_ratio=0 表示或签）
INSERT INTO `sys_flow_node`
(`id`, `definition_id`, `node_code`, `node_name`, `node_type`, `permission_flag`, `node_ratio`,
 `ai_action`, `ai_capability_key`, `ai_template_name`, `ai_input_json`, `coordinate`, `sort_no`)
SELECT * FROM (
    SELECT 296431000000000031 AS id, 296430000000000004 AS definition_id,
           'START' AS node_code, '开始' AS node_name, 0 AS node_type,
           NULL AS permission_flag, NULL AS node_ratio,
           NULL AS ai_action, NULL AS ai_capability_key, NULL AS ai_template_name,
           NULL AS ai_input_json, '0,0' AS coordinate, 1 AS sort_no
    UNION ALL
    SELECT 296431000000000032, 296430000000000004, 'APPROVE_PHARMACIST', '药事复核（药师）', 1,
           'role:10016@@role:10024', '0', NULL, NULL, NULL, NULL, '200,0', 2
    UNION ALL
    SELECT 296431000000000033, 296430000000000004, 'END', '结束', 2,
           NULL, NULL, NULL, NULL, NULL, NULL, '400,0', 3
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_node` WHERE `definition_id` = 296430000000000004);

-- 3. 流转线
INSERT INTO `sys_flow_skip`
(`id`, `definition_id`, `now_node_code`, `next_node_code`, `skip_type`, `condition_expr`, `sort_no`)
SELECT * FROM (
    SELECT 296432000000000031 AS id, 296430000000000004 AS definition_id,
           'START' AS now_node_code, 'APPROVE_PHARMACIST' AS next_node_code,
           'PASS' AS skip_type, NULL AS condition_expr, 1 AS sort_no
    UNION ALL
    SELECT 296432000000000032, 296430000000000004, 'APPROVE_PHARMACIST', 'END', 'PASS', NULL, 1
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_skip` WHERE `definition_id` = 296430000000000004);

COMMIT;

-- 回查（应为 1 定义 / 3 节点 / 2 连线）
-- SELECT * FROM sys_flow_definition WHERE flow_code = 'DRUG_INBOUND';
-- SELECT node_code, node_name, node_type, permission_flag FROM sys_flow_node WHERE definition_id = 296430000000000004 ORDER BY sort_no;
-- SELECT now_node_code, next_node_code, skip_type FROM sys_flow_skip WHERE definition_id = 296430000000000004;