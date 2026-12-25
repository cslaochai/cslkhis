-- 670-科主任会诊接诊权限.sql
-- 背景：科内会诊必须指定本科会诊医师（009 号收口「同科自接自」后），承接人按医院口径=本科科主任；
--       原先「科主任」角色（10037）只有 ipd:consultation:list（会诊管理菜单），没有「会诊管理-修改」，
--       科主任点接诊/出结论直接 403，科内会诊无法闭环。
-- 影响：仅补一个按钮码（会诊接诊/结论 = ipd:consultation:edit），不新增菜单、不改数据范围。
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id)
SELECT 6700000000000000001, r.id, m.id, 'admin', 0
FROM sys_role r, sys_menu m
WHERE r.role_code = '10037'
  AND m.permission = 'ipd:consultation:edit'
ON DUPLICATE KEY UPDATE update_time = now();
