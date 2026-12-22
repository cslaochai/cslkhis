-- ============================================================================
-- 615 收费员补「结算账单查询」「支付流水」读权限（有写无读，收费台工作台半瘫）
-- ----------------------------------------------------------------------------
-- 现象：门诊输液仿真（cssimlab InfusionRunner）「缴药费」这一步永远缴不上——
--       日志里 settle 报「该就诊下没有待结算的费用」，库里药费账单 bill_status 一直是 1(待支付)、
--       paid_amount 0、没有一条 biz_payment_txn。
--       真实前端收费台（CashierView.loadWorkbench）同一症状：
--       GET /charge/settlementBill/listPage 403 → 「未收齐账单」那一列整片空白，
--       收费员只能收挂号费（走 pay），开方自动出账的药费单完全看不到、收不了。
--
-- 根因：权限倒挂——子菜单给了、父菜单没给。
--   · role 4 收费员 有 2364 finance:bill:edit（结算/作废），却没有 2363 finance:bill:list（结算账单查询）；
--   · 有 2366 finance:payTxn:edit（支付流水-冲正），却没有 2365 finance:payTxn:list（支付流水页）。
--   而 /charge/settlementBill/listPage 的 @PreAuthorize 正是 finance:bill:list，
--   收费台工作台要靠它列出「本次就诊已出账未收齐的账单」（billStatusList 1/2/6）才能点收款。
--   收挂号费不受影响（pay 只认 finance:cashier:list），所以问题一直藏在「药费收不上来」这一层。
--
-- 本次补齐（只补读权，不动写权）：
--   1) role 4 → 2363 finance:bill:list   收费台必须能查自己窗口的账单
--   2) role 4 → 2365 finance:payTxn:list 已有「支付流水-冲正」却不能看流水页，属同一类倒挂，一并补齐
--
-- 不动的：finance:bill:edit 保持（结算/作废本身就归收费窗口）；
--         账单台账的跨窗口全量视角仍归财务科（role 15/39 等），收费员只在自己的收费台里看。
--
-- 执行后必须刷新权限缓存：POST /api/system/role/refreshAllPermissionCache（admin）
-- 幂等：WHERE NOT EXISTS。
-- ============================================================================

START TRANSACTION;

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time)
SELECT 9223000000006150001, 4, 2363, 'sql615', 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 4 AND menu_id = 2363);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time)
SELECT 9223000000006150002, 4, 2365, 'sql615', 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 4 AND menu_id = 2365);

COMMIT;

-- 回查：应返回 2 行
-- SELECT rm.role_id, r.role_name, rm.menu_id, m.permission
-- FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id JOIN sys_menu m ON m.id = rm.menu_id
-- WHERE rm.id BETWEEN 9223000000006150001 AND 9223000000006150002 ORDER BY rm.id;
