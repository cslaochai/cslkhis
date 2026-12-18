-- 585-节点改名后回填运行中快照（采购「科室审批（科主任）」→「药事复核（药师）」）
--
-- 背景：582 把 PURCHASE_ORDER 的 APPROVE_DEPT 改成了药事复核（药师），只回填了 biz_flow_task.node_name，
--       biz_flow_instance.node_name 仍是创建时的快照。待办处置框的审批路径按实例快照显示"当前节点"，
--       于是药师打开自己的单子，上面写着「科室审批（科主任）」——审批人看着像是别人的单。
--
-- 口径：节点名/审批人改了，凡是还在跑的实例都要回填；已终结的实例是历史留档，保持当时的名字不动。

UPDATE biz_flow_instance i
    JOIN sys_flow_definition d ON d.flow_code = i.flow_code
    JOIN sys_flow_node n ON n.definition_id = d.id AND n.node_code = i.node_code
SET i.node_name = n.node_name
WHERE i.flow_status = 'RUNNING'
  AND i.node_name <> n.node_name;

-- 兜一遍待办行（582 已同步 9 条，这条防以后再改名漏掉任务行）
UPDATE biz_flow_task t
    JOIN sys_flow_definition d ON d.flow_code = t.flow_code
    JOIN sys_flow_node n ON n.definition_id = d.id AND n.node_code = t.node_code
SET t.node_name = n.node_name
WHERE t.task_status = 'PENDING'
  AND t.node_name <> n.node_name;

-- 预期影响：9 行实例 + 0 行任务（任务 582 已对齐）
