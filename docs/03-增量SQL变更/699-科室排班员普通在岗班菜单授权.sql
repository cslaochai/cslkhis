-- 699 科室排班员(10038) 补授普通在岗班菜单与写按钮
--
-- 起因：医生在岗班写班接口 /system/staffSchedule/staffScheduleUpsert 鉴权 staff:schedule:add，
--       但「员工排班」菜单(2935)的岗位出勤新增/修改/删除按钮(29351/52/53)在 sys_role_menu 漏配，
--       未授给任何业务角色；10038 科室排班员只挂了急诊排班(29611~29614)，普通在岗班 2935 系列拿不到写权，
--       仿真与真实录班都被后端 @PreAuthorize 拦成 403。
-- 归口：在岗班录入归 10038 科室排班员（备注：科室排班执行岗）；审核归 10037 科主任 / 10036 医务部主任，
--       录班岗不授审核按钮 29603。医务调配员(10045) 不录班、不审核，本次不给它排班写权。

SET NAMES utf8mb4;

-- 10038 科室排班员：员工排班菜单(list) + 岗位出勤新增/修改/删除
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223122300000006991, r.id, 2935, 'sql699', NOW(), 'sql699', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10038'
ON DUPLICATE KEY UPDATE update_by = 'sql699', update_time = NOW();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223122300000006992, r.id, 29351, 'sql699', NOW(), 'sql699', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10038'
ON DUPLICATE KEY UPDATE update_by = 'sql699', update_time = NOW();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223122300000006993, r.id, 29352, 'sql699', NOW(), 'sql699', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10038'
ON DUPLICATE KEY UPDATE update_by = 'sql699', update_time = NOW();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223122300000006994, r.id, 29353, 'sql699', NOW(), 'sql699', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10038'
ON DUPLICATE KEY UPDATE update_by = 'sql699', update_time = NOW();
