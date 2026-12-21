-- 618-收费员收回患者中心与财务台账归位
-- 依据：
--   1) sys_role.remark：收费员(4) = 挂号收费窗口岗（挂号/退号、门诊收费、住院结算、发票与退费受理、财务日结）；
--      551 号口径：患者中心是全院患者库检索类敏感模块，只给病案/门诊办/医务科/质控等档案岗；
--   2) 594 号口径：结算账单查询/支付流水/退费流水属财务对账台账，归财务科负责人(48)，
--      此前这三页只授给了收费员、48 一个都没有。
-- 本文件做三件事：
--   ① 收回收费员 患者中心(700)/患者管理(701) 及 新增(2105)/修改(2106) 按钮；
--   ② 把结算账单查询(2363)/支付流水(2365)/退费流水(2350) 授给财务科负责人(48)；
--   ③ 收费员不再持有这三张台账页。
-- 幂等：重复执行 0 行。

-- ① 收费员收回患者中心 / 患者管理（含新增·修改按钮）
DELETE FROM sys_role_menu WHERE role_id = 4 AND menu_id IN (700, 701, 2105, 2106);

-- ② 财务台账授给财务科负责人(48)
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9223000000006180001 + seq, 48, mid, 'sql618', NOW(), 'sql618', NOW()
FROM (SELECT 0 AS seq, 2363 AS mid UNION ALL SELECT 1, 2365 UNION ALL SELECT 2, 2350) t
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 48 AND rm.menu_id = t.mid);

-- ③ 收费员不再持有三张台账页
DELETE FROM sys_role_menu WHERE role_id = 4 AND menu_id IN (2363, 2365, 2350);
