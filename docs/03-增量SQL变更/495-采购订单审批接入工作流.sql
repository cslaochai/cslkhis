-- 495 采购订单审批接入工作流
--
-- 目标：药品 / 耗材 / 设备采购订单「下单即发起审批」，审批动作统一进「统一待办」，
--       采购订单页不再提供通过 / 驳回按钮（/purchase/audit 接口已下线）。
--
-- 审批链（两级，金额分档）：
--   START → APPROVE_DEPT（科主任 role:10037）
--         → GW_AMOUNT（金额网关）
--              ├─ totalAmount > 50000 → APPROVE_VP（院领导 role:10029）→ END
--              └─ DEFAULT            → END
--   ≤5 万：科主任审完即通过；>5 万：加一道院领导。
--
-- 内控：引擎层禁止「发起人审批自己发起的实例」，所以下单人永远看不到自己单子的待办通过按钮。
-- 幂等：定义按 id / flow_code 判重，节点与连线按 definition_id 判重，可重复执行。

SET NAMES utf8mb4;
START TRANSACTION;

-- 1. 流程定义
INSERT INTO `sys_flow_definition`
(`id`, `flow_code`, `flow_name`, `flow_desc`, `status`, `version`, `model_json`,
 `create_by`, `create_by_id`, `create_time`, `update_by`, `update_by_id`, `update_time`)
SELECT 296430000000000003, 'PURCHASE_ORDER', '采购订单审批',
       '药品、耗材、设备采购订单的审批：科室审批（科主任）→ 金额 5 万以上加院领导。审批动作在统一待办处理。',
       1, 1, '{"nodes":["START","APPROVE_DEPT","GW_AMOUNT","APPROVE_VP","END"]}',
       'sql495', 1, NOW(), 'sql495', 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_definition`
                   WHERE `id` = 296430000000000003 OR `flow_code` = 'PURCHASE_ORDER');

-- 2. 节点（0-开始 1-审批 2-结束 3-自动 4-网关；node_ratio=0 表示或签）
INSERT INTO `sys_flow_node`
(`id`, `definition_id`, `node_code`, `node_name`, `node_type`, `permission_flag`, `node_ratio`,
 `ai_action`, `ai_capability_key`, `ai_template_name`, `ai_input_json`, `coordinate`, `sort_no`)
SELECT * FROM (
    SELECT 296431000000000021 AS id, 296430000000000003 AS definition_id,
           'START' AS node_code, '开始' AS node_name, 0 AS node_type,
           NULL AS permission_flag, NULL AS node_ratio,
           NULL AS ai_action, NULL AS ai_capability_key, NULL AS ai_template_name,
           NULL AS ai_input_json, '0,0' AS coordinate, 1 AS sort_no
    UNION ALL
    SELECT 296431000000000022, 296430000000000003, 'APPROVE_DEPT', '科室审批（科主任）', 1,
           'role:10037', '0', NULL, NULL, NULL, NULL, '200,0', 2
    UNION ALL
    SELECT 296431000000000023, 296430000000000003, 'GW_AMOUNT', '金额分档', 4,
           NULL, NULL, NULL, NULL, NULL, NULL, '400,0', 3
    UNION ALL
    SELECT 296431000000000024, 296430000000000003, 'APPROVE_VP', '院领导审批', 1,
           'role:10029', '0', NULL, NULL, NULL, NULL, '600,0', 4
    UNION ALL
    SELECT 296431000000000025, 296430000000000003, 'END', '结束', 2,
           NULL, NULL, NULL, NULL, NULL, NULL, '800,0', 5
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_node` WHERE `definition_id` = 296430000000000003);

-- 3. 流转线（PASS-正常 COND-条件；DEFAULT 为兜底分支，sort_no 小的先匹配）
INSERT INTO `sys_flow_skip`
(`id`, `definition_id`, `now_node_code`, `next_node_code`, `skip_type`, `condition_expr`, `sort_no`)
SELECT * FROM (
    SELECT 296432000000000021 AS id, 296430000000000003 AS definition_id,
           'START' AS now_node_code, 'APPROVE_DEPT' AS next_node_code,
           'PASS' AS skip_type, NULL AS condition_expr, 1 AS sort_no
    UNION ALL
    SELECT 296432000000000022, 296430000000000003, 'APPROVE_DEPT', 'GW_AMOUNT', 'PASS', NULL, 1
    UNION ALL
    SELECT 296432000000000023, 296430000000000003, 'GW_AMOUNT', 'APPROVE_VP', 'COND', 'totalAmount > 50000', 1
    UNION ALL
    SELECT 296432000000000024, 296430000000000003, 'GW_AMOUNT', 'END', 'COND', 'DEFAULT', 2
    UNION ALL
    SELECT 296432000000000025, 296430000000000003, 'APPROVE_VP', 'END', 'PASS', NULL, 1
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_skip` WHERE `definition_id` = 296430000000000003);

COMMIT;

-- 回查（应为 1 定义 / 5 节点 / 5 连线）
-- SELECT * FROM sys_flow_definition WHERE flow_code = 'PURCHASE_ORDER';
-- SELECT node_code, node_name, node_type, permission_flag FROM sys_flow_node WHERE definition_id = 296430000000000003 ORDER BY sort_no;
-- SELECT now_node_code, next_node_code, skip_type, condition_expr FROM sys_flow_skip WHERE definition_id = 296430000000000003 ORDER BY now_node_code, sort_no;