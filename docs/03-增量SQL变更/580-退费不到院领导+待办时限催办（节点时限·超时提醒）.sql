-- 580 退费不再上院领导 + 待办时限与超时催办
--
-- ① 退费：用户口径「退费到财务科批完就完，别让院长天天签字」。
--    REFUND_APPLY 收成 START → APPROVE_CASHIER(role:10015) → APPROVE_FINANCE(role:10058) → END，
--    删掉金额分档 GW_AMOUNT 与 APPROVE_VP 两个节点（579 建的 ≥5 万一档一并撤掉）。
--    历史实例不受影响（它们已走完；删节点只影响新建实例的路由）。
-- ② 待办时限：引擎原先没有「时限」概念，待办列表那一列永远是「无时限」，
--    挂住的单没人知道挂了多久（导出现状：9 张采购单挂了 44 小时、12 张入库单挂了 27 小时）。
--    新增 sys_flow_node.timeout_hours（节点处理时限，小时）与 biz_flow_task.due_time / remind_time。
-- ③ 存量在办待办回填 due_time 并打上 remind_time（视为已提醒），避免上线瞬间把历史积压一次性刷进收件箱。
SET NAMES utf8mb4;
START TRANSACTION;

-- ========== ① 退费流程收口到财务科 ==========
DELETE FROM `sys_flow_skip`
WHERE `definition_id` = 296430000000000005
  AND `now_node_code` IN ('GW_AMOUNT', 'APPROVE_VP');

DELETE FROM `sys_flow_node`
WHERE `definition_id` = 296430000000000005
  AND `node_code` IN ('GW_AMOUNT', 'APPROVE_VP');

-- 财务科审批 → 结束（579 里是 财务科 → 网关）
UPDATE `sys_flow_skip`
SET `next_node_code` = 'END'
WHERE `id` = 296432000000000061;

UPDATE `sys_flow_node`
SET `coordinate` = '400,0', `sort_no` = 3
WHERE `id` = 296431000000000062;

UPDATE `sys_flow_node`
SET `coordinate` = '600,0', `sort_no` = 4
WHERE `id` = 296431000000000045;

UPDATE `sys_flow_definition`
SET `flow_desc`     = '收费员发起退费后由收费处复核（role 10015 或签）→ 财务科负责人审批（role 10058）→ 结束。退费不到院领导，审批动作在统一待办处理。',
    `model_json`    = '{"nodes":["START","APPROVE_CASHIER","APPROVE_FINANCE","END"]}',
    `update_by`     = 'sql580',
    `update_by_id`  = 1,
    `update_time`   = NOW()
WHERE `flow_code` = 'REFUND_APPLY';

-- ========== ② 时限字段 ==========
ALTER TABLE `sys_flow_node`
    ADD COLUMN `timeout_hours` int NULL COMMENT '节点处理时限（小时），NULL-不限时' AFTER `sort_no`;

ALTER TABLE `biz_flow_task`
    ADD COLUMN `due_time` datetime NULL COMMENT '要求处理完成时间' AFTER `assignee_name`,
    ADD COLUMN `remind_time` datetime NULL COMMENT '最近一次超时提醒时间' AFTER `due_time`;

-- 审批节点统一 24 小时（科室/财务/药学白天一日内应处理完；院领导大额件同样 24 小时）
UPDATE `sys_flow_node` SET `timeout_hours` = 24 WHERE `node_type` = 1 AND `timeout_hours` IS NULL;

-- ========== ③ 存量在办待办回填 ==========
UPDATE `biz_flow_task` t
    JOIN `sys_flow_node` n ON n.`definition_id` = t.`definition_id` AND n.`node_code` = t.`node_code`
SET t.`due_time`    = DATE_ADD(t.`create_time`, INTERVAL n.`timeout_hours` HOUR),
    t.`remind_time` = NOW()
WHERE t.`task_status` = 'PENDING' AND t.`due_time` IS NULL AND n.`timeout_hours` IS NOT NULL;

COMMIT;

-- 回查
-- SELECT node_code, node_name, sort_no, timeout_hours FROM sys_flow_node WHERE definition_id = 296430000000000005 ORDER BY sort_no;
-- SELECT now_node_code, next_node_code, skip_type, condition_expr FROM sys_flow_skip WHERE definition_id = 296430000000000005 ORDER BY now_node_code;
-- SELECT flow_code, node_name, due_time, remind_time, TIMESTAMPDIFF(HOUR, due_time, NOW()) overdue FROM biz_flow_task WHERE task_status='PENDING';
