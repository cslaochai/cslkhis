-- 589 采购订单审批人收口：18 人抢签 → 药事复核责任岗
-- 现状：APPROVE_DEPT 配 role:10016@@role:10024 = 药剂师 16 人（发药/摆药/盘点岗）+ 临床药师 2 人，
--       且或签（node_ratio=0）只建 1 条待办，18 人都能看到、谁先签谁生效。
-- 依据：10016 职责为药房调剂，不承担采购审核；10024 临床药师职责为处方审核与合理用药，药事复核归口在此。
-- 运行中任务的 assignee_expr 是建单快照，必须一起回填，否则存量 9 张单还是 18 人可见（同 585 的口径）。
UPDATE sys_flow_node n
    JOIN sys_flow_definition d ON d.id = n.definition_id
SET n.permission_flag = 'role:10024'
WHERE d.flow_code = 'PURCHASE_ORDER'
  AND n.node_code = 'APPROVE_DEPT';

UPDATE biz_flow_task
SET assignee_expr = 'role:10024',
    update_time   = NOW()
WHERE flow_code = 'PURCHASE_ORDER'
  AND task_status = 'PENDING';
