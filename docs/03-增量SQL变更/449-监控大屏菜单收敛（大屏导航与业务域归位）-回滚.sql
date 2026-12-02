-- ============================================================================
-- 449 回滚：菜单归位、病区床位安全页复挂
--
-- 注意：371 的病区床位安全页前端路由/组件已删，回滚菜单只恢复菜单项，页面需从 git 恢复
--       （source/front/src/views/iot/BedSafetyView.vue + router 的 iot-bed 段）。
-- 角色授权：本脚本只删 449 自己插入的行（id 44900000000000000xx 段）；
--           371 原有授权行在 449 里已删，需要时从 docs/02 铺底文件重放。
-- ============================================================================
SET NAMES utf8mb4;
START TRANSACTION;

-- 377 恢复成「监控大屏」目录
UPDATE sys_menu
   SET menu_type  = 1,
       menu_name  = '监控大屏',
       path       = '/monitor-wall',
       component  = NULL,
       menu_key   = 'monitor.wall',
       permission = '',
       sort_order = 15,
       status     = 1
 WHERE id = '3770000000000000101' AND del_flag = 0;

-- 各页回到监控大屏下（sort 按 377 建目录时的原值）
UPDATE sys_menu SET parent_id = '3770000000000000101', sort_order = 1
 WHERE id = '3590000000000000101' AND del_flag = 0;

UPDATE sys_menu SET parent_id = '3770000000000000101', sort_order = 3
 WHERE id = '3640000000000000101' AND del_flag = 0;

UPDATE sys_menu SET parent_id = '3770000000000000101', sort_order = 4
 WHERE id = '3680000000000000101' AND del_flag = 0;

UPDATE sys_menu SET parent_id = '3770000000000000101', sort_order = 5
 WHERE id = '3750000000000000101' AND del_flag = 0;

UPDATE sys_menu SET parent_id = '3770000000000000101', sort_order = 6
 WHERE id = '3570000000000000101' AND del_flag = 0;

UPDATE sys_menu SET parent_id = '3770000000000000101', sort_order = 7
 WHERE id = '3860000000000000101' AND del_flag = 0;

-- 病区床位安全复挂
UPDATE sys_menu SET del_flag = 0, status = 1
 WHERE id = '3710000000000000101';

-- 撤掉 449 补的授权
DELETE FROM sys_role_menu WHERE id BETWEEN 4490000000000000000 AND 4490000000000099999;

COMMIT;

-- 371 的原授权（护士 10014 / 护士长 10021 / 护理部主任 10039 / 科护士长 10040 / 管理员 10012）：
--   INSERT INTO sys_role_menu (id, role_id, menu_id, ...) SELECT ... WHERE NOT EXISTS ...
--   一般直接用 docs/02-铺底基础数据/01-系统基础（组织·用户·岗位·权限·参数·字典）/sys_role_menu.sql 重放
-- 清缓存：redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli DEL


