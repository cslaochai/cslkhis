-- =====================================================================================
-- 486-体检套餐定价审批权由医务科改挂院领导（价格管理委员会口径）
--
-- 背景：458 把「体检套餐-定价审批」(checkup:package:approve) 授给了医务科管理员(role 26)。
--       这与《医疗机构内部价格行为管理规定》(国卫财务发〔2019〕118 号) 不符：
--         · 第十条(六)：市场调节价项目由价格管理部门做成本测算、提出价格建议，
--                      提请价格管理委员会讨论确定后执行；
--         · 第六条：价格管理委员会由分管院领导主持，价格管理、财务、医务、医保等负责人组成；
--         · 医务科的职责是技术准入与项目内涵合理性（第十条、宁夏医大总医院办法第十条），
--           不是定价终审人。
--       体检套餐属打包的市场调节价项目（湖南《市场调节价医疗服务价格项目定价指引(试行)》
--       湘医保函〔2026〕42 号 第五条/第六条：多部门参与的科室申请→成本测算→价格建议→论证审定→公示备案）。
--
-- 处置：审批岗由 role 26 医务科管理员 改为 role 18 院领导（承载"价格管理委员会审定"这一环）；
--       物价员(role 40) 提交、院领导(role 18) 审定的两权分离保持不变。
--       同时补 院领导 的「患者中心(700)」「体检套餐(2930)」页面节点，否则审批人进不去页面。
--
-- 幂等：先按 (role_id, menu_id) 删后插，NOT EXISTS 三道键守卫；可重复执行。
-- =====================================================================================

-- A. 收回医务科的定价审批按钮
DELETE FROM sys_role_menu WHERE role_id = 26 AND menu_id = 9210000000000012002;

-- B. 458 挂在医务科的三条授权（700 / 2930 / 审批按钮）整体改挂院领导
UPDATE sys_role_menu SET role_id = 18
 WHERE id IN (9210000000000012004, 9210000000000012005, 9210000000000012006)
   AND role_id = 26;

-- B2. 兜底：上面三行若已被手工删过，按 (role_id, menu_id) 补插
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9210000000000012004, 18, 700, '', NOW(), '', NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 9210000000000012004)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 18 AND menu_id = 700);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9210000000000012005, 18, 2930, '', NOW(), '', NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 9210000000000012005)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 18 AND menu_id = 2930);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9210000000000012006, 18, 9210000000000012002, '', NOW(), '', NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 9210000000000012006)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 18 AND menu_id = 9210000000000012002);

-- C. 权限缓存：his:perm:role:18 / his:perm:role:26 建议手动清一次，否则最长等 10 分钟 TTL

-- D. 回查
-- SELECT r.role_name, m.id, m.menu_name, m.permission FROM sys_role_menu rm
--   JOIN sys_role r ON r.id = rm.role_id JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.menu_id IN (700, 2930, 9210000000000012002) AND rm.role_id IN (18, 26) ORDER BY r.id;
-- 期望：role 18 三行（700 / 2930 / 定价审批），role 26 零行。