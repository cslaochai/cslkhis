-- 570 设备租借审批接入工作流
--
-- 目标：临床科室提交设备借用申请即进流程，审批动作统一在「统一待办」处理；
--       设备共享调配页不再提供通过/驳回按钮（/iot/deviceRental/approve 已下线，只保留「发放」「归还」「验收」「补发审批」）。
--
-- 审批链（一级）：
--   START → APPROVE_EQUIP（设备科审批：role:10049 设备与供应室管理员或签） → END
--
-- 为什么是设备与供应室管理员：共享池归设备科，申请人是临床护士/护士长（role 10014/10021/10040，只有 asset:deviceRental:apply），
--   审批权 asset:deviceRental:approve 里真正归口设备科的是 role 10049（在岗 7 人）。
--   引擎禁止「发起人审批自己发起的实例」，7 人或签不会卡死。
-- 结果：实例 APPROVED → 申请单 2-待发放（记 approve_by/approve_by_id/approve_time/approve_remark）；
--       实例 REJECTED → 7-已驳回（同上，approve_remark 为驳回意见）；
--       待审批单可「补发审批」重开一轮（引擎侧先终止在跑的旧实例，同一单不会挂两条待办）。
-- 幂等：定义按 id / flow_code 判重，节点与连线按 definition_id 判重，可重复执行。

SET NAMES utf8mb4;
START TRANSACTION;

-- 1. 流程定义
INSERT INTO `sys_flow_definition`
(`id`, `flow_code`, `flow_name`, `flow_desc`, `status`, `version`, `model_json`,
 `create_by`, `create_by_id`, `create_time`, `update_by`, `update_by_id`, `update_time`)
SELECT 296430000000000009, 'DEVICE_RENTAL', '设备租借审批',
       '临床科室提交设备借用申请后由设备科审批（role 10049 设备与供应室管理员或签），通过进入待发放、驳回进入已驳回。审批动作在统一待办处理。',
       1, 1, '{"nodes":["START","APPROVE_EQUIP","END"]}',
       'sql570', 1, NOW(), 'sql570', 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_definition`
                   WHERE `id` = 296430000000000009 OR `flow_code` = 'DEVICE_RENTAL');

-- 2. 节点（0-开始 1-审批 2-结束；node_ratio=0 表示或签）
INSERT INTO `sys_flow_node`
(`id`, `definition_id`, `node_code`, `node_name`, `node_type`, `permission_flag`, `node_ratio`,
 `ai_action`, `ai_capability_key`, `ai_template_name`, `ai_input_json`, `coordinate`, `sort_no`)
SELECT * FROM (
    SELECT 296431000000000059 AS id, 296430000000000009 AS definition_id,
           'START' AS node_code, '开始' AS node_name, 0 AS node_type,
           NULL AS permission_flag, NULL AS node_ratio,
           NULL AS ai_action, NULL AS ai_capability_key, NULL AS ai_template_name,
           NULL AS ai_input_json, '0,0' AS coordinate, 1 AS sort_no
    UNION ALL
    SELECT 296431000000000060, 296430000000000009, 'APPROVE_EQUIP', '设备科审批', 1,
           'role:10049', '0', NULL, NULL, NULL, NULL, '200,0', 2
    UNION ALL
    SELECT 296431000000000061, 296430000000000009, 'END', '结束', 2,
           NULL, NULL, NULL, NULL, NULL, NULL, '400,0', 3
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_node` WHERE `definition_id` = 296430000000000009);

-- 3. 流转线
INSERT INTO `sys_flow_skip`
(`id`, `definition_id`, `now_node_code`, `next_node_code`, `skip_type`, `condition_expr`, `sort_no`)
SELECT * FROM (
    SELECT 296432000000000059 AS id, 296430000000000009 AS definition_id,
           'START' AS now_node_code, 'APPROVE_EQUIP' AS next_node_code,
           'PASS' AS skip_type, NULL AS condition_expr, 1 AS sort_no
    UNION ALL
    SELECT 296432000000000060, 296430000000000009, 'APPROVE_EQUIP', 'END', 'PASS', NULL, 1
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_skip` WHERE `definition_id` = 296430000000000009);

COMMIT;

-- 回查（应为 1 定义 / 3 节点 / 2 连线）
-- SELECT * FROM sys_flow_definition WHERE flow_code = 'DEVICE_RENTAL';
-- SELECT node_code, node_name, node_type, permission_flag FROM sys_flow_node WHERE definition_id = 296430000000000009 ORDER BY sort_no;
-- SELECT now_node_code, next_node_code, skip_type, condition_expr FROM sys_flow_skip WHERE definition_id = 296430000000000009 ORDER BY sort_no;
