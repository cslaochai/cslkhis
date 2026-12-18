-- 590 审批节点名去掉条件后缀
--
-- 审批节点名只写「谁审」，触发条件写在网关的流转线上。
-- 「院领导审批（新套餐/大额让利）」「院领导审批（超过 5% 幅度）」把条件抄进了节点名：
-- 阈值一改（580 号调过）名字就过期，画布上还让人以为这是个特殊审批人，
-- 实际两个流程的条件都在 GW_CHANGE / GW_LEVEL 的 COND 线上（isNew == 1、
-- discountAmount > 2000、approvalLevel > 1、DEFAULT），节点本身只是 role:10029 或签。

UPDATE sys_flow_node n
    JOIN sys_flow_definition d ON d.id = n.definition_id
SET n.node_name = '院领导审批'
WHERE d.flow_code IN ('CHECKUP_PACKAGE_PRICE', 'PRICE_CHANGE_APPROVAL')
  AND n.node_code = 'APPROVE_VP';

-- 585 口径：运行中实例与待办任务上的 node_name 是流转当时的快照，
-- 只改 sys_flow_node 会出现「审批人打开单据，标题还是旧名字」
UPDATE biz_flow_instance i
    JOIN sys_flow_definition d ON d.id = i.definition_id
    JOIN sys_flow_node n ON n.definition_id = d.id AND n.node_code = 'APPROVE_VP'
SET i.node_name = n.node_name
WHERE d.flow_code IN ('CHECKUP_PACKAGE_PRICE', 'PRICE_CHANGE_APPROVAL')
  AND i.flow_status = 'RUNNING';

UPDATE biz_flow_task t
    JOIN sys_flow_definition d ON d.id = t.definition_id
    JOIN sys_flow_node n ON n.definition_id = d.id AND n.node_code = 'APPROVE_VP'
SET t.node_name = n.node_name
WHERE d.flow_code IN ('CHECKUP_PACKAGE_PRICE', 'PRICE_CHANGE_APPROVAL')
  AND t.task_status = 'PENDING';
