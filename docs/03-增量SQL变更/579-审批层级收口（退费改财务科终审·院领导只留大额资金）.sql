-- 579 审批层级收口：退费改「收费处 → 财务科」终审，院领导只留大额资金；体检套餐让利阈值从 100 元提到 2000 元
-- 背景：REFUND_APPLY 原来「退费金额 > 1000 就加院领导」，日常几百、几千的退费全压到院长一个人身上；
--       真正该院长拍板的是大额资金（与采购同档 5 万），不是逐笔退费。
-- 变更后：REFUND_APPLY        START → APPROVE_CASHIER(role:10015) → APPROVE_FINANCE(role:10058) → GW_AMOUNT
--                              →(refundAmount >= 50000) APPROVE_VP(role:10029) → END；DEFAULT 直接 END
--        CHECKUP_PACKAGE_PRICE START → APPROVE_PRICE(role:10058) → GW_CHANGE
--                              →(isNew == 1) / (discountAmount > 2000) APPROVE_VP → END；DEFAULT 直接 END
-- 不动 PURCHASE_ORDER（totalAmount > 50000）与 PRICE_CHANGE_APPROVAL（approvalLevel > 1 = 超 5% 幅度）：
-- 采购是大额资金支出，价格是全院的价表口径，这两处院领导该签。
SET NAMES utf8mb4;

-- ① 退费：院领导节点语义降级为「单笔 ≥5 万」，位置后移到财务科之后
UPDATE `sys_flow_node`
SET `node_name` = '院领导审批（单笔≥5万）', `coordinate` = '800,0', `sort_no` = 5
WHERE `id` = 296431000000000044;

UPDATE `sys_flow_node`
SET `coordinate` = '600,0', `sort_no` = 4
WHERE `id` = 296431000000000043;

UPDATE `sys_flow_node`
SET `coordinate` = '1000,0', `sort_no` = 6
WHERE `id` = 296431000000000045;

UPDATE `sys_flow_node`
SET `coordinate` = '100,0', `sort_no` = 2
WHERE `id` = 296431000000000042;

-- ② 退费：新增财务科审批节点（role:10058 财务科负责人，或签）
INSERT INTO `sys_flow_node` (`id`, `definition_id`, `node_code`, `node_name`, `node_type`, `permission_flag`,
                             `node_ratio`, `ai_action`, `ai_capability_key`, `ai_template_name`, `ai_input_json`,
                             `coordinate`, `sort_no`)
SELECT 296431000000000062, 296430000000000005, 'APPROVE_FINANCE', '财务科审批', 1, 'role:10058',
       '0', NULL, NULL, NULL, NULL, '300,0', 3
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_node` WHERE `id` = 296431000000000062
                   OR (`definition_id` = 296430000000000005 AND `node_code` = 'APPROVE_FINANCE'));

-- ③ 退费：连线重排。收费处复核后先到财务科，再进金额分档；分档阈值 1000 → 50000
UPDATE `sys_flow_skip`
SET `next_node_code` = 'APPROVE_FINANCE'
WHERE `id` = 296432000000000042;

INSERT INTO `sys_flow_skip` (`id`, `definition_id`, `now_node_code`, `next_node_code`, `skip_type`,
                             `condition_expr`, `sort_no`)
SELECT 296432000000000061, 296430000000000005, 'APPROVE_FINANCE', 'GW_AMOUNT', 'PASS', NULL, 1
WHERE NOT EXISTS (SELECT 1 FROM `sys_flow_skip` WHERE `id` = 296432000000000061);

UPDATE `sys_flow_skip`
SET `condition_expr` = 'refundAmount >= 50000'
WHERE `id` = 296432000000000043;

-- ④ 体检套餐：让利额阈值 100 → 2000（新套餐仍要院领导把关）
UPDATE `sys_flow_skip`
SET `condition_expr` = 'discountAmount > 2000'
WHERE `id` = 296432000000000051;

-- ⑥ 审批人看单码补齐：凡是会出现在流程节点上的岗位，都要能在统一待办里点开单据
--    （workflow:biz:read 是 578 建的隐藏按钮码，此前只授了院领导；财务科审批接进退费链后，
--     财务科负责人点「单据」会 403，所以按 sys_flow_node.permission_flag 里的岗位逐个补齐。）
--    角色：4 收费员(10015) / 5 药剂师(10016) / 13 临床药师(10024) / 15 病案质控员(10026)
--         27 科主任(10037) / 39 设备与供应室管理员(10049) / 48 财务科负责人(10058)；18 院领导已由 578 授过
INSERT INTO `sys_role_menu`
(`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 5790000000000000100 + t.role_id, t.role_id, 5780000000000000001, 'sql579', NOW(), 'sql579', NOW(), 0, 0
FROM (SELECT 4 AS role_id UNION ALL SELECT 5 UNION ALL SELECT 13 UNION ALL SELECT 15
      UNION ALL SELECT 27 UNION ALL SELECT 39 UNION ALL SELECT 48) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm
                   WHERE rm.`role_id` = t.role_id AND rm.`menu_id` = 5780000000000000001)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm2 WHERE rm2.`id` = 5790000000000000100 + t.role_id);

UPDATE `sys_role`
SET `remark`     = '财务归口：退费、调价、体检套餐定价的初审在此岗位完成（统一待办内审单、审完即终审；单笔退款≥5万、让利>2000、调价超5%才上院领导）。',
    `update_by`  = 'sql579',
    `update_time`= NOW()
WHERE `id` = 48;

-- 回查（期望 7 行：role 4/5/13/15/27/39/48 各有 5780000000000000001）
-- SELECT role_id, menu_id FROM sys_role_menu WHERE menu_id = 5780000000000000001 ORDER BY role_id;

UPDATE `sys_flow_definition`
SET `flow_desc`     = '收费员发起退费后由收费处复核（role 10015 或签）→ 财务科负责人审批（role 10058）→ 单笔退款 ≥5 万元追加院领导审批（role 10029）。审批动作在统一待办处理。',
    `model_json`    = '{"nodes":["START","APPROVE_CASHIER","APPROVE_FINANCE","GW_AMOUNT","APPROVE_VP","END"]}',
    `update_by`     = 'sql579',
    `update_by_id`  = 1,
    `update_time`   = '2026-12-18 12:40:00'
WHERE `flow_code` = 'REFUND_APPLY';

UPDATE `sys_flow_definition`
SET `flow_desc`     = '体检套餐定价审核：财务科负责人初审（role:10058）→ 分档网关（新套餐 或 让利额>2000 元加院领导 role:10029）→ 结束。审批动作在统一待办处理。',
    `update_by`     = 'sql579',
    `update_by_id`  = 1,
    `update_time`   = '2026-12-18 12:40:00'
WHERE `flow_code` = 'CHECKUP_PACKAGE_PRICE';
