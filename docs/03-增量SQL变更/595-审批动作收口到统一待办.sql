-- 595-审批动作收口到统一待办（撤审批人的业务菜单与页内审批按钮）
--
-- 背景：
--   系统已有流程引擎（9 条流程，节点带 permission_flag 与 24h 时限），但审批人同时持有业务单据页，
--   于是形成两个入口：业务页点「审批」、待办点「通过/驳回」。审批人为了审一张单得持有整块业务菜单，
--   院领导这类「只审不办」的角色没有菜单，只能从待办跳路由过去，被守卫判「不属于当前角色」弹回工作台。
--
-- 口径（本轮拍板）：
--   · 审批只有一条入口 = 统一待办；待办里看单、在弹框内批，**不跳业务路由**；
--   · 审批人不再持有「只为审单而存在」的业务页面；本职操作页（发药、发放、日结、发档案）照留；
--   · 页内审批按钮同步撤销，避免业务页成为第二个审批入口（同一状态两处可改 = 双写）；
--   · 只动 sys_role_menu，不动 sys_menu 结构、不动 URL、不动业务代码；
--   · 全部幂等（精确 DELETE by role_id + menu_id），可重复执行。
--
-- 前置（已在代码里落地，缺一条本文件就不能跑）：
--   ① 五个单据详情接口放行 workflow:biz:read —— RefundApplyController#getById、PriceController#floatDetail、
--      CheckupController#getPackage、DrugInboundController#getDetailById、ArchiveBorrowController#getDetailById、
--      IotDeviceRentalController#getDetailById；
--   ② workflow:biz:read（menu 5780000000000000001）已授 4/5/13/15/18/27/39/48，覆盖全部审批角色；
--   ③ 统一待办已内置 7 类单据的内联只读详情（无业务菜单也能取单、也能批）。
--
-- 回滚：
--   按下表逐条 INSERT 回 sys_role_menu（9 列，含 create_by_id/update_by_id，见 sys_role_menu.sql）：
--     48 → 1005 退费申请、1007 价格管理、29901 体检价格定价、1400 体检中心（父目录）
--     39 → 3800000000000000103 共享设备-审批
--
-- 执行后必须清权限缓存：his:perm:role:*（TTL 10 分钟）

-- ============ 一、财务科负责人(48)：三类审批单不再持有业务页，只在待办里看与批 ============
-- 1005 退费申请：发起在收费员，财务科只做终审 → 只走待办
-- 1007 价格管理：调价发起在物价员，财务科审浮动幅度 → 只走待办
-- 29901 体检价格定价：套餐价格审批 → 只走待办
DELETE FROM sys_role_menu WHERE role_id = 48 AND menu_id IN (1005, 1007, 29901);
-- 29901 撤走后「体检中心」目录下已无任何页面，留着就是侧栏空目录
DELETE FROM sys_role_menu WHERE role_id = 48 AND menu_id = 1400;
-- 保留（本职财务动作，不是审批）：1004 发票管理、1008 财务日结、2320 支付渠道对账、4101 收费与结算

-- ============ 二、设备与供应室管理员(39)：撤页内「审批」按钮 ============
-- 业务页保留（发放/归还/验收/目录维护是设备科日常），但审批只能从待办点，页内不再有第二个入口
DELETE FROM sys_role_menu WHERE role_id = 39 AND menu_id = 3800000000000000103;

-- ============ 三、自查：审批角色不应再有「只为审单而存在」的页面 ============
-- 期望 0 行；有行说明还有审批人握着业务单据页，回 594/595 补撤
-- SELECT r.role_name, m.menu_name, m.path
--   FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.role_id IN (18, 48) AND m.menu_type = 2 AND m.id IN (505, 1005, 1007, 29901);