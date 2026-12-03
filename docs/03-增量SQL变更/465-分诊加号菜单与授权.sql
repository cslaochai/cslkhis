-- ============================================================
-- 465 分诊加号：菜单按钮 + 授权
-- 日期：2026-12-03
-- 依据：109 设计 §5/P3。加号 = 给当日班次追加 1 个号源并建挂号单；
--      分诊台只碰「号」，不收钱（费用到挂号收费窗口缴）。
-- 权限码 opd:triage:addNumber 只给门诊分诊护士(role9)；急诊分诊(role44)不参与门诊加号。
-- 前置：sys_menu 主键 bigint；本文件 id 段取 29655（已查为未占用，避开 2007=医生工作站-新增）。
-- 执行后清 Redis：his:perm:role:10020
-- 回滚：见文件末尾注释。
-- ============================================================

-- 首次执行曾按 2007 写入并误授 role9，2007 实为「医生工作站-新增」，此处先清掉误授（菜单未插入，无需删菜单）
DELETE FROM sys_role_menu WHERE role_id = 9 AND menu_id = 2007;

INSERT INTO sys_menu
(id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
 permission, is_frame, is_cache, open_type, is_visible, status,
 create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 29655, '分诊工作站-加号', 202, 3, 3, NULL, NULL, 'opd.triage:addNumber', NULL,
       'opd:triage:addNumber', 0, 1, 1, 0, 1,
       'menu-govern-465', NOW(), 'menu-govern-465', NOW(), 0, '当日班次加号（不收款）', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 29655 OR menu_key = 'opd.triage:addNumber'
                  OR permission = 'opd:triage:addNumber');

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000004652, 9, 29655, 'menu-govern-465', NOW(), 'menu-govern-465', NOW(), 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 9 AND menu_id = 29655);

-- 回查：菜单 1 行（分诊工作站-加号）+ role9 授权 1 行；role9 不得再持有 2007
SELECT id, menu_name, parent_id, menu_type, permission FROM sys_menu WHERE id = 29655;
SELECT role_id, menu_id FROM sys_role_menu WHERE role_id = 9 AND menu_id IN (2007, 29655);

-- ---------- 回滚 ----------
-- DELETE FROM sys_role_menu WHERE role_id = 9 AND menu_id = 29655;
-- DELETE FROM sys_menu WHERE id = 29655 AND menu_key = 'opd.triage:addNumber';
-- 然后 DEL his:perm:role:10020
