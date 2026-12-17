-- 504 病案借阅/复印审批接入工作流
--
-- 目标：借阅/复印申请提交即进流程，审核动作统一在「统一待办」处理；
--       借阅页不再提供审核按钮（/charge/archiveBorrow/audit 已下线，只保留「归还」「删除」「补发审批」）。
--
-- 审批链（一级）：
--   START → APPROVE_ARCHIVIST（病案质控员复核：role:10026 或签） → END
--
-- 为什么是病案质控员：病案室条线里唯一持有借阅审核权（emr:archiveBorrow:edit）的就是病案质控员（role 10026，在岗 6 人）。
--   引擎禁止「发起人审批自己发起的实例」，同组其余 5 人任一可审，不会卡死。
--   （医生当前没有借阅申请权限，申请入口仍在病案室；后续若开放医生端申请，同一条流程直接复用。）
-- 结果：实例 APPROVED → 借阅单 2-已借出（记 lend_time）/ 复印单 5-已复印；
--       实例 REJECTED → 4-已拒绝，驳回意见落 audit_remark；
--       申请人删除待审核单 → 引擎侧终止实例，待办里的挂单一起消失。
-- 幂等：定义按 id / flow_code 判重，节点与连线按 definition_id 判重，可重复执行。

SET NAMES utf8mb4;
START TRANSACTION;

-- 1. 流程定义
INSERT INTO `sys_flow_definition`
(`id`, `flow_code`, `flow_name`, `flow_desc`, `status`, `version`, `model_json`,
 `create_by`, `create_by_id`, `create_time`, `update_by`, `update_by_id`, `update_time`)
SELECT 296430000000000006, 'ARCHIVE_BORROW', '病案借阅复印审批',
       '借阅/复印申请提交后由病案质控员复核（role 10026 或签），通过后借阅单转已借出、复印单转已复印。审批动作在统一待办处理。',
       1, 1, '{"nodes":["START","APPROVE_ARCHIVIST","END"]}',
       'sql504', 1, NOW(), 'sql504', 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_definition`
                   WHERE `id` = 296430000000000006 OR `flow_code` = 'ARCHIVE_BORROW');

-- 2. 节点（0-开始 1-审批 2-结束；node_ratio=0 表示或签）
INSERT INTO `sys_flow_node`
(`id`, `definition_id`, `node_code`, `node_name`, `node_type`, `permission_flag`, `node_ratio`,
 `ai_action`, `ai_capability_key`, `ai_template_name`, `ai_input_json`, `coordinate`, `sort_no`)
SELECT * FROM (
    SELECT 296431000000000046 AS id, 296430000000000006 AS definition_id,
           'START' AS node_code, '开始' AS node_name, 0 AS node_type,
           NULL AS permission_flag, NULL AS node_ratio,
           NULL AS ai_action, NULL AS ai_capability_key, NULL AS ai_template_name,
           NULL AS ai_input_json, '0,0' AS coordinate, 1 AS sort_no
    UNION ALL
    SELECT 296431000000000047, 296430000000000006, 'APPROVE_ARCHIVIST', '病案室复核', 1,
           'role:10026', '0', NULL, NULL, NULL, NULL, '200,0', 2
    UNION ALL
    SELECT 296431000000000048, 296430000000000006, 'END', '结束', 2,
           NULL, NULL, NULL, NULL, NULL, NULL, '400,0', 3
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_node` WHERE `definition_id` = 296430000000000006);

-- 3. 流转线
INSERT INTO `sys_flow_skip`
(`id`, `definition_id`, `now_node_code`, `next_node_code`, `skip_type`, `condition_expr`, `sort_no`)
SELECT * FROM (
    SELECT 296432000000000046 AS id, 296430000000000006 AS definition_id,
           'START' AS now_node_code, 'APPROVE_ARCHIVIST' AS next_node_code,
           'PASS' AS skip_type, NULL AS condition_expr, 1 AS sort_no
    UNION ALL
    SELECT 296432000000000047, 296430000000000006, 'APPROVE_ARCHIVIST', 'END', 'PASS', NULL, 1
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_skip` WHERE `definition_id` = 296430000000000006);

COMMIT;

-- 回查（应为 1 定义 / 3 节点 / 2 连线）
-- SELECT * FROM sys_flow_definition WHERE flow_code = 'ARCHIVE_BORROW';
-- SELECT node_code, node_name, node_type, permission_flag FROM sys_flow_node WHERE definition_id = 296430000000000006 ORDER BY sort_no;
-- SELECT now_node_code, next_node_code, skip_type, condition_expr FROM sys_flow_skip WHERE definition_id = 296430000000000006 ORDER BY sort_no;