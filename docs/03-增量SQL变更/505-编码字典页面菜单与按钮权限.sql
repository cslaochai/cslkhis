-- ----------------------------
-- 505 编码字典（ICD-9-CM-3 手术操作 / ICD-10 诊断）页面与按钮权限
--
-- 背景：两张码表此前只有下拉查询接口（/system/icd9cm3/selectList、/system/icd10/selectList），
--       没有维护入口。手术申请单选不到术式、诊断下拉缺码时只能手工改库。
-- 本文件只加菜单与按钮权限，不动码表数据。
-- 菜单：1140 编码字典（system:icd:list）挂在系统管理 1100 下
-- 按钮：1141 编码字典-新增/修改（system:icd:add）、1142 编码字典-删除（system:icd:delete）
--      新增与修改共用 :add（后端同一 xxxUpsert），不另造 :edit 码
--
-- 守卫：主键 OR menu_key OR permission 三键判重；id 基数取本文件专属段 1140~1142。
-- 跑完回查：
--   SELECT id, menu_name, permission FROM sys_menu WHERE id IN (1140,1141,1142);
-- 授权后必须清权限缓存（his:perm:role:* TTL 10min），否则新菜单点击被守卫弹回首页。
-- ----------------------------
SET NAMES utf8mb4;

-- 1) 页面菜单
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 1140, '编码字典', 1100, 39, 2, '/system/icd-code', 'system/IcdCodeView', 'system.icd', 'Collection', 'system:icd:list', 0, 0, 1, 1, 1, 'system', now(), 'system', now(), 0,
       'ICD-9-CM-3 手术操作码与 ICD-10 诊断码的查询与维护；手术申请、诊断下拉的取数源', 0, 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu`
                  WHERE `id` = 1140
                     OR `menu_key` = 'system.icd'
                     OR `permission` = 'system:icd:list');

-- 2) 按钮：新增/修改
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 1141, '编码字典-新增/修改', 1140, 1, 3, NULL, NULL, 'system.icd:add', NULL, 'system:icd:add', 0, 0, 1, 1, 1, 'system', now(), 'system', now(), 0,
       '新增与修改共用（后端同一 xxxUpsert），删掉的 :edit 码不要复活', 0, 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu`
                  WHERE `id` = 1141
                     OR `menu_key` = 'system.icd:add'
                     OR `permission` = 'system:icd:add');

-- 3) 按钮：删除
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 1142, '编码字典-删除', 1140, 3, 3, NULL, NULL, 'system.icd:delete', NULL, 'system:icd:delete', 0, 0, 1, 1, 1, 'system', now(), 'system', now(), 0,
       '术式码物理删（uk_op_code 不含 del_flag），诊断码逻辑删', 0, 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu`
                  WHERE `id` = 1142
                     OR `menu_key` = 'system.icd:delete'
                     OR `permission` = 'system:icd:delete');

-- 4) 授权：凡已授「字典管理」(1104) 的角色，自动获本页与按钮（接线当下行为中性）
-- 主键取专属段 9223 000 000 000 000 000 + role_id*10 + 1/2/3，多角色批量插也不会撞号
-- （9223e18 < bigint 上限 9223372036854775807，上一版用 9225e18 会 Out of range）
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000000000 + rm.role_id * 10 + 1, rm.role_id, 1140, 'system', now(), 'system', now(), 0, 0
FROM `sys_role_menu` rm
WHERE rm.menu_id = 1104
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` x WHERE x.role_id = rm.role_id AND x.menu_id = 1140);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000000000 + rm.role_id * 10 + 2, rm.role_id, 1141, 'system', now(), 'system', now(), 0, 0
FROM `sys_role_menu` rm
WHERE rm.menu_id = 1104
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` x WHERE x.role_id = rm.role_id AND x.menu_id = 1141);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000000000 + rm.role_id * 10 + 3, rm.role_id, 1142, 'system', now(), 'system', now(), 0, 0
FROM `sys_role_menu` rm
WHERE rm.menu_id = 1104
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` x WHERE x.role_id = rm.role_id AND x.menu_id = 1142);
