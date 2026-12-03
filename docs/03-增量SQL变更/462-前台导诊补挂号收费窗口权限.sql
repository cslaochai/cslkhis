-- ============================================================
-- 462 前台导诊(role7) 补「收费结算窗口」：对齐真实医院「挂号收费窗口」
-- ⚠ 本文件口径已被 466 推翻：真实医院一楼导诊台不挂号、不收费，
--   挂号与收费同窗归 role4 收费员。462 授予 role7 的 4101/1001 已由 466 收回。
--   保留本文件仅作变更留痕，不要重跑。
-- 日期：2026-12-03
-- 背景：真实医院一楼挂号窗口与收费窗口同窗，挂号时同窗收挂号费/诊查费。
--       role7 是院内唯一的挂号岗（role4 收费员没有挂号页 201/2002~2004），
--       但 344 摘了 2363、387 摘了 1001、401 回收了 1000/4101，
--       导致 role7 挂号成功后收款弹窗必 403（getDetailById / qrPay / pay 全断）。
-- 口径：
--   ① 补 4101「收费与结算」目录（menu 1001/2363 的父节点，parent_id=0，属根目录）+ 1001 收费结算窗口。
--   ② **不补 2363**：结算账单查询是全院账单台账，归收费员/医保；收款弹窗要的账单详情
--      改由 getDetailById 增加 finance:cashier:list 可达（见 SettlementBillController 注释），
--      不动台账页，避免把全院账单查询开给挂号窗口。
--   ③ 分诊护士(role9) 不加挂号写；加号属独立能力，不在本文件范围。
-- 前置：sys_role_menu 唯一键 uk_role_menu(role_id, menu_id) 不含 del_flag，重复执行用 ON DUPLICATE KEY 兜住。
-- 执行后必须清 Redis：DEL his:perm:role:10018（key 后缀是 role_code 不是 role_id）
-- 回滚：见文件末尾注释。
-- ============================================================

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES (9210000000000004621, 7, 4101, 'menu-govern-462', NOW(), 'menu-govern-462', NOW(), 1, 1)
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES (9210000000000004622, 7, 1001, 'menu-govern-462', NOW(), 'menu-govern-462', NOW(), 1, 1)
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 回查：应 2 行，permission 分别为 NULL（目录）/ finance:cashier:list
SELECT rm.menu_id, m.menu_name, m.menu_type, m.permission
FROM sys_role_menu rm
         JOIN sys_menu m ON m.id = rm.menu_id
WHERE rm.role_id = 7 AND rm.menu_id IN (4101, 1001)
ORDER BY rm.menu_id;

-- ---------- 回滚 ----------
-- DELETE FROM sys_role_menu WHERE role_id = 7 AND menu_id IN (4101, 1001);
-- 然后 DEL his:perm:role:10018
