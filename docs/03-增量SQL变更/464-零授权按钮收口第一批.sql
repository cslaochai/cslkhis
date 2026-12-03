-- ============================================================
-- 464 零授权按钮收口（第一批，只补授、不新增页面）
-- 日期：2026-12-03
-- 依据：109 设计 §6。只处理「父页面已被该角色持有、按钮语义与该岗位真实职责一致」的三项。
--   ① 29608 护士工作站-床旁结算（nur:bedside:settle）→ role3 护士 / role10 护士长
--      （病区护士站做床旁结算，父页面 303 两角色都已持有）
--   ② 2011 急诊工作站-修改（opd:emergency:edit）→ role44 急诊分诊护士
--      2601 急诊工作站-交班清零（opd:emergency:handover）→ role44
--      （急诊分诊必须能改分级、能交班；父页面 205 已持有）
-- 其余零授权按钮（跨域、需先补页面或功能未上线）留给后续批次，不在此文件里顺手授。
-- 前置：sys_role_menu 唯一键 uk_role_menu(role_id, menu_id)。
-- 执行后清 Redis：his:perm:role:10014 / 10021 / 10054
-- 回滚：见文件末尾注释。
-- ============================================================

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES (9210000000000004641, 3, 29608, 'menu-govern-464', NOW(), 'menu-govern-464', NOW(), 1, 1),
       (9210000000000004642, 10, 29608, 'menu-govern-464', NOW(), 'menu-govern-464', NOW(), 1, 1),
       (9210000000000004643, 44, 2011, 'menu-govern-464', NOW(), 'menu-govern-464', NOW(), 1, 1),
       (9210000000000004644, 44, 2601, 'menu-govern-464', NOW(), 'menu-govern-464', NOW(), 1, 1)
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 回查：应 4 行
SELECT rm.role_id, rm.menu_id, m.menu_name, m.permission
FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id
WHERE rm.menu_id IN (29608, 2011, 2601) AND rm.role_id IN (3, 10, 44)
ORDER BY rm.role_id, rm.menu_id;

-- ---------- 回滚 ----------
-- DELETE FROM sys_role_menu WHERE menu_id IN (29608, 2011, 2601) AND role_id IN (3, 10, 44);
-- 然后 DEL his:perm:role:10014 / 10021 / 10054
