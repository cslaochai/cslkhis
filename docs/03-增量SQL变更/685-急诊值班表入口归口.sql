-- 685-急诊值班表入口归口（顶栏图标，权限码按临床岗位补授）
-- 背景：急诊值班表从侧栏菜单改为顶栏图标弹框（可查询/打印）。
--   sys_menu 29605 继续承载权限码 schedule:erDuty:view，is_visible=0 不再出现在侧栏（684 已置）。
--   临床医生「今天谁值班」是随时要查的信息，按岗位补授该码：
--     10013 医师、10037 科主任（10019 急诊医师 / 10038 科室排班员 / 10054 急诊分诊护士 / 10012 系统管理员 原有保留）。
-- sys_role_menu.id 是雪花主键、无默认值，必须显式给；uk_role_menu(role_id,menu_id) 保证重复执行 0 行。
-- 幂等：NOT EXISTS 过滤 + 唯一键兜底。

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9223122300000000401, r.id, 29605, 'seed-685', 'seed-685'
FROM sys_role r
WHERE r.role_code = '10013'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = 29605);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9223122300000000402, r.id, 29605, 'seed-685', 'seed-685'
FROM sys_role r
WHERE r.role_code = '10037'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = 29605);
