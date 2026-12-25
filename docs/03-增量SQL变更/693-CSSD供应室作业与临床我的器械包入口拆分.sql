-- 693 CSSD 消毒供应：供应室作业台 与 临床「我的器械包」入口拆分（方案 B）
--
-- 背景：903「器械包追溯」是供应室流转 + 临床申请签收的混合页，手术室护士(10042)/
--       护士长(10021) 因申请签收持有 list 菜单，进入后看到全院台账；而 role32 data_scope=1
--       （手术跨科协作）不能用通用数据范围收口。后端已在 CssdServiceImpl 按职能 + 科室收口，
--       本脚本只做菜单信息架构：
--         1) 903 更名为「消毒供应作业」，定位供应室/管理员入口；
--         2) 门户 100 下新增「我的器械包」(/cssd-my, nurse/CssdWorkspace, apply)，授临床三角色；
--         3) 收回 10021/10042 对 903 的菜单授权；9076(asset:cssd:apply) 按钮授权保留不动。
--       住院护士 10014 原本无 903，走护士站内嵌工作区，本次仅补门户统一入口。
-- 幂等：菜单/授权固定 id + ON DUPLICATE；收回用 DELETE，可重复执行。
-- 生效：相关账号退出重登（菜单树登录加载）；权限缓存 his:perm:role:<roleCode> 必要时删除。

SET NAMES utf8mb4;

-- 1) 903 定位为供应室作业台（path/component/权限码/按钮挂载均不变）
UPDATE sys_menu
SET menu_name = '消毒供应作业',
    update_by = 'sql693',
    update_time = NOW()
WHERE id = 903
  AND del_flag = 0;

-- 2) 门户新增临床「我的器械包」菜单（复用护士站 CssdWorkspace，列表走 myListPage 科室收口）
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
VALUES (8930000000000000693, '我的器械包', 100, 7, 2, '/cssd-my', 'nurse/CssdWorkspace', 'portal.cssdMy', 'Box',
        'asset:cssd:apply',
        0, 0, 1, 1, 1, 'sql693', NOW(), 'sql693', NOW(), 0,
        '临床科室器械申领/签收/追溯，按当前岗位科室收口；供应室回收流转在医技医辅-消毒供应作业', 1, 1)
ON DUPLICATE KEY UPDATE menu_name   = VALUES(menu_name),
                        parent_id   = VALUES(parent_id),
                        sort_order  = VALUES(sort_order),
                        path        = VALUES(path),
                        component   = VALUES(component),
                        menu_key    = VALUES(menu_key),
                        icon        = VALUES(icon),
                        permission  = VALUES(permission),
                        is_visible  = 1,
                        status      = 1,
                        del_flag    = 0,
                        update_by   = 'sql693',
                        update_time = NOW();

-- 3) 门户菜单授权：住院护士 10014 / 病区护士长 10021 / 手术室护士 10042 / 系统管理员 10012（应急查看）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000693001, r.id, 8930000000000000693, 'sql693', NOW(), 'sql693', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10014'
ON DUPLICATE KEY UPDATE update_by = 'sql693', update_time = NOW();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000693002, r.id, 8930000000000000693, 'sql693', NOW(), 'sql693', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10021'
ON DUPLICATE KEY UPDATE update_by = 'sql693', update_time = NOW();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000693003, r.id, 8930000000000000693, 'sql693', NOW(), 'sql693', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10042'
ON DUPLICATE KEY UPDATE update_by = 'sql693', update_time = NOW();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000693004, r.id, 8930000000000000693, 'sql693', NOW(), 'sql693', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10012'
ON DUPLICATE KEY UPDATE update_by = 'sql693', update_time = NOW();

-- 4) 收回临床护士长/手术室护士对供应室作业菜单 903 的授权。
--    只删 903 页面菜单（连带 list 菜单码聚合）；9076 apply 按钮行与授权保留，申请/签收/详情不受影响。
DELETE FROM sys_role_menu
WHERE menu_id = 903
  AND role_id IN (SELECT id FROM sys_role WHERE role_code IN ('10021', '10042'));

-- 回滚（需要时手动执行）：
-- INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
-- SELECT 9223000000000693102, r.id, 903, 'rollback693', NOW(), 'rollback693', NOW(), 1, 1
-- FROM sys_role r WHERE r.role_code = '10021'
-- ON DUPLICATE KEY UPDATE update_time = NOW();
-- INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
-- SELECT 9223000000000693103, r.id, 903, 'rollback693', NOW(), 'rollback693', NOW(), 1, 1
-- FROM sys_role r WHERE r.role_code = '10042'
-- ON DUPLICATE KEY UPDATE update_time = NOW();
-- DELETE FROM sys_role_menu WHERE menu_id = 8930000000000000693;
-- DELETE FROM sys_menu WHERE id = 8930000000000000693;
-- UPDATE sys_menu SET menu_name = '器械包追溯' WHERE id = 903;
