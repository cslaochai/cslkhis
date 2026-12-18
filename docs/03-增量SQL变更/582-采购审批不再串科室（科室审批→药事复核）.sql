-- 582 采购订单审批串到急诊科主任
-- 现象：周海永（急诊内科·科主任 10037）收件箱出现「待办催办：采购订单审批 6 张单 · 21 小时」，
--       统一待办里 9 条「科室审批（科主任）」在等他，而这 6 张单全是药库（瞿建国）发起的药品采购，
--       与急诊内科毫无关系；同批催办同时发给了林艳玲（急诊外科）、吴洁慧（急诊儿科）。
-- 根因：PURCHASE_ORDER 的 APPROVE_DEPT 节点 permission_flag = 'role:10037'，
--       而 sys_role 10037「科主任」在库里只有急诊三个科的主任 —— 全院唯一的"科主任池"。
--       引擎 canHandle/receiversOf 只认 user:/role: 两种表达式（FlowRuntimeServiceImpl#canHandle），
--       没有科室维度，于是"任何科主任"都能审"任何品类的采购单"。
-- 口径修正：药品采购的专业复核归口是**药事**，不是临床科主任（与 DRUG_INBOUND「药事复核（药师）」同一批人）：
--       APPROVE_DEPT: role:10037 → role:10016@@role:10024（药剂师 + 临床药师），节点更名「药事复核（药师）」。
--       发起人是药库管理员（10047），不在该集合内，不会自审。
-- 待决（本次未做）：耗材(biz_type=2)/设备(biz_type=3) 采购若走同一流程，应按品类分流到物资库管员(10048)/
--       设备与供应室管理员(10049)。当前库里仅 1 张设备单且已审完，77 张药品单，先按药品归口收口。

-- ① 节点审批人：科主任池 → 药事复核（药剂师 + 临床药师）
UPDATE `sys_flow_node`
SET `permission_flag` = 'role:10016@@role:10024',
    `node_name`       = '药事复核（药师）'
WHERE `node_code` = 'APPROVE_DEPT'
  AND `definition_id` = (SELECT id FROM `sys_flow_definition` WHERE `flow_code` = 'PURCHASE_ORDER' LIMIT 1);

-- ② 存量未办任务：表达式与节点名同步（引擎按表达式实时判定；node_name 是建单快照，不同步的话
--    药师待办里还写着「科室审批（科主任）」，等于把错的说法留在对的收件人那里）
UPDATE `biz_flow_task`
SET `assignee_expr` = 'role:10016@@role:10024',
    `node_name`     = '药事复核（药师）',
    `update_time`   = NOW()
WHERE `flow_code` = 'PURCHASE_ORDER'
  AND `node_code` = 'APPROVE_DEPT'
  AND `task_status` = 'PENDING';

-- ③ 清掉已经串到急诊科主任的催办通知（通知型消息，内容本身就是错的投递，保留等于留个假提醒）
DELETE
FROM `sys_message`
WHERE `title` LIKE '待办催办：采购订单审批%'
  AND `receiver_id` IN ('9301', '9302', '9303');

-- 回查（期望：节点 permission_flag 已是 role:10016@@role:10024；9 条 PENDING 任务表达式一致；三条催办 0 行）
-- SELECT n.node_name, n.permission_flag FROM sys_flow_node n
--   JOIN sys_flow_definition d ON d.id = n.definition_id
--  WHERE d.flow_code = 'PURCHASE_ORDER' AND n.node_code = 'APPROVE_DEPT';
-- SELECT assignee_expr, COUNT(*) FROM biz_flow_task
--  WHERE flow_code = 'PURCHASE_ORDER' AND node_code = 'APPROVE_DEPT' AND task_status = 'PENDING' GROUP BY assignee_expr;
-- SELECT COUNT(*) FROM sys_message WHERE title LIKE '待办催办：采购订单审批%' AND receiver_id IN ('9301','9302','9303');
