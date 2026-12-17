-- 502 退费申请审批接入工作流
--
-- 目标：退费申请提交即进流程，审核动作统一在「统一待办」处理，
--       退费页不再提供通过/驳回按钮（/charge/refund/auditApply 已下线，只保留「执行退费」「作废」）。
--
-- 审批链（一级 + 金额分档）：
--   START → APPROVE_CASHIER（收费处复核：role:10015 或签）
--         → GW_AMOUNT（refundAmount > 1000）→ APPROVE_VP（院领导：role:10029）→ END
--         → GW_AMOUNT（DEFAULT）────────────────────────────────────→ END
--
-- 为什么是收费处复核 + 大额院领导：
--   真实医院退费由「收费员发起、收费处/财务复核、超授权额度上报院领导」三段组成。
--   院内窗口退费（退药、重复收费、检查取消）单价多在几百元，全部上院领会把待办堆爆；
--   1000 元以上通常连带检查/治疗套餐或医保结算，需要管理岗拍板。门槛写在本文件，
--   调额只改一条 condition_expr，不动业务代码。
--
-- 内控：引擎禁止「发起人审批自己发起的实例」，发起人不会看到自己单据的通过按钮，
--       同组另外 2 名收费员（role 10015 在岗 3 人）可审，不会因单人卡死。
-- 结果：实例 APPROVED → 申请单 2-审核通过（之后收费处才能点「执行退费」）；
--       实例 REJECTED → 3-审核驳回，驳回意见落 audit_remark；
--       申请人作废 → 引擎侧终止实例，待办里的挂单一起消失。
-- 幂等：定义按 id / flow_code 判重，节点与连线按 definition_id 判重，可重复执行。

SET NAMES utf8mb4;
START TRANSACTION;

-- 1. 流程定义
INSERT INTO `sys_flow_definition`
(`id`, `flow_code`, `flow_name`, `flow_desc`, `status`, `version`, `model_json`,
 `create_by`, `create_by_id`, `create_time`, `update_by`, `update_by_id`, `update_time`)
SELECT 296430000000000005, 'REFUND_APPLY', '退费申请审批',
       '收费员发起退费后由收费处复核（role 10015 或签），金额超过 1000 元加院领导审批。审批动作在统一待办处理。',
       1, 1, '{"nodes":["START","APPROVE_CASHIER","GW_AMOUNT","APPROVE_VP","END"]}',
       'sql502', 1, NOW(), 'sql502', 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_definition`
                   WHERE `id` = 296430000000000005 OR `flow_code` = 'REFUND_APPLY');

-- 2. 节点（0-开始 1-审批 2-结束 4-网关；node_ratio=0 表示或签）
INSERT INTO `sys_flow_node`
(`id`, `definition_id`, `node_code`, `node_name`, `node_type`, `permission_flag`, `node_ratio`,
 `ai_action`, `ai_capability_key`, `ai_template_name`, `ai_input_json`, `coordinate`, `sort_no`)
SELECT * FROM (
    SELECT 296431000000000041 AS id, 296430000000000005 AS definition_id,
           'START' AS node_code, '开始' AS node_name, 0 AS node_type,
           NULL AS permission_flag, NULL AS node_ratio,
           NULL AS ai_action, NULL AS ai_capability_key, NULL AS ai_template_name,
           NULL AS ai_input_json, '0,0' AS coordinate, 1 AS sort_no
    UNION ALL
    SELECT 296431000000000042, 296430000000000005, 'APPROVE_CASHIER', '收费处复核', 1,
           'role:10015', '0', NULL, NULL, NULL, NULL, '200,0', 2
    UNION ALL
    SELECT 296431000000000043, 296430000000000005, 'GW_AMOUNT', '金额分档', 4,
           NULL, NULL, NULL, NULL, NULL, NULL, '400,0', 3
    UNION ALL
    SELECT 296431000000000044, 296430000000000005, 'APPROVE_VP', '院领导审批（大额）', 1,
           'role:10029', '0', NULL, NULL, NULL, NULL, '600,0', 4
    UNION ALL
    SELECT 296431000000000045, 296430000000000005, 'END', '结束', 2,
           NULL, NULL, NULL, NULL, NULL, NULL, '800,0', 5
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_node` WHERE `definition_id` = 296430000000000005);

-- 3. 流转线（condition_expr 读 variable_json 的 refundAmount）
INSERT INTO `sys_flow_skip`
(`id`, `definition_id`, `now_node_code`, `next_node_code`, `skip_type`, `condition_expr`, `sort_no`)
SELECT * FROM (
    SELECT 296432000000000041 AS id, 296430000000000005 AS definition_id,
           'START' AS now_node_code, 'APPROVE_CASHIER' AS next_node_code,
           'PASS' AS skip_type, NULL AS condition_expr, 1 AS sort_no
    UNION ALL
    SELECT 296432000000000042, 296430000000000005, 'APPROVE_CASHIER', 'GW_AMOUNT', 'PASS', NULL, 1
    UNION ALL
    SELECT 296432000000000043, 296430000000000005, 'GW_AMOUNT', 'APPROVE_VP', 'COND', 'refundAmount > 1000', 1
    UNION ALL
    SELECT 296432000000000044, 296430000000000005, 'GW_AMOUNT', 'END', 'COND', 'DEFAULT', 2
    UNION ALL
    SELECT 296432000000000045, 296430000000000005, 'APPROVE_VP', 'END', 'PASS', NULL, 1
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_skip` WHERE `definition_id` = 296430000000000005);

COMMIT;

-- 回查（应为 1 定义 / 5 节点 / 5 连线）
-- SELECT * FROM sys_flow_definition WHERE flow_code = 'REFUND_APPLY';
-- SELECT node_code, node_name, node_type, permission_flag FROM sys_flow_node WHERE definition_id = 296430000000000005 ORDER BY sort_no;
-- SELECT now_node_code, next_node_code, skip_type, condition_expr FROM sys_flow_skip WHERE definition_id = 296430000000000005 ORDER BY sort_no;