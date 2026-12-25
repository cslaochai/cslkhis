-- 653 医师退出「入出院管理」菜单
-- 真实分工：普通医师在「住院医生站」处理本人/本医疗组患者；入出院登记、床位与待收治住院证归住院处和护士站。
-- 500 已做过同一收口，本脚本幂等清理开发库中被角色授权界面/旧快照重新写回的授权。
-- 仅撤菜单 301（ipd:inpatient:list），保留 302 住院医生站、2016 住院修改等业务按钮权限。

DELETE rm
FROM sys_role_menu rm
         JOIN sys_role r ON r.id = rm.role_id
         JOIN sys_menu m ON m.id = rm.menu_id
WHERE r.role_code = '10013'
  AND m.id = 301;

-- 回查：应只剩系统管理员、病案质控员等住院管理/质控入口；医师保留 302。
-- SELECT r.role_code, m.id, m.menu_name, m.permission
-- FROM sys_role_menu rm
--          JOIN sys_role r ON r.id = rm.role_id
--          JOIN sys_menu m ON m.id = rm.menu_id
-- WHERE m.id IN (301, 302)
-- ORDER BY m.id, r.role_code;
