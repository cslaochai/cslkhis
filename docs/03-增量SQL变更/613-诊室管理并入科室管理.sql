-- 613 诊室管理并入科室管理（侧栏撤掉「诊室管理」入口）
-- 背景：诊室是科室自己的房间（sys_clinic_room.dept_id 一对多，单科室 0–8 间）。单开一个「诊室管理」
--       菜单，等于维护某个科室的房间要先跑到另一个菜单、再把科室选一遍。科室管理页已把该科室的诊室
--       列表挂在科室下，「维护诊室」直接带 deptId 落地到维护页。
-- 做法（沿用 416 室间质评 / 516 处方公示 / 3800000000000000101 设备租借 的先例）：
--       页面菜单 802 置 is_visible=0 退出侧栏，菜单行与权限码 org:clinicRoom:list/add/delete 全保留，
--       所以 /system/clinicRoom 仍是唯一维护页，只是不再从侧栏进。菜单行不能删：删了按钮码
--       2116/2117 跟着失效，门诊办连新增/删除诊室都做不了。
-- 连带：门诊办管理员 25 原来只授了 800 + 802，撤掉 802 后「组织与资源」会剩一个空目录，
--       补授 801 科室管理（只读——2114/2115 的 org:dept:add/delete 没授，保存与删除按钮 v-perm 自动隐藏），
--       诊室维护权仍在 2116/2117 上。

UPDATE sys_menu
   SET is_visible = 0
 WHERE id = 802
   AND is_visible = 1;

-- sys_role_menu.id 是雪花主键、无自增（MyBatis-Plus 侧生成），增量里必须显式给，
-- 取值沿用 610/612 的 `9223000000006<编号>0001` 约定。
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000006130001, 25, 801, 'sql613', NOW(), 'sql613', NOW(), 0, 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 25 AND menu_id = 801);
