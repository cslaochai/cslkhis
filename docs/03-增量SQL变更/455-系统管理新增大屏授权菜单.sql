-- 455 新增「系统管理 → 大屏授权」（岗位 × 屏 矩阵）
-- 背景：大屏目录（377…101）下已直列 11 块屏，但只有菜单授权一条路能控制谁看得见，
--       管理员要在一百多行菜单树里逐屏勾选，且容易漏掉目录导致整段不显示。
-- 本文件新增一个只作用于「大屏目录下这一小段菜单」的矩阵页面，授权仍落在 sys_role_menu。
--
-- 只给系统管理员铺底授权；其余岗位的网格由管理员在页面上勾。

-- 1) 页面菜单
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, del_flag)
VALUES (4550000000000000101, '大屏授权', 1100, 46, 2, '/system/board-auth', 'system/boardAuth/BoardAuthView',
        'system.boardauth', 'Monitor', 'system:boardauth:list', 0, 1, 1, 1,
        'admin', NOW(), 'admin', NOW(), 1, 1, 0);

-- 2) 按钮码：查看矩阵 / 保存勾选
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, del_flag)
VALUES (4550000000000000102, '大屏授权-查看', 4550000000000000101, 1, 3, NULL, NULL,
        'system.boardauth:list', NULL, 'system:boardauth:list', 0, 1, 0, 1,
        'admin', NOW(), 'admin', NOW(), 1, 1, 0);

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, del_flag)
VALUES (4550000000000000103, '大屏授权-保存', 4550000000000000101, 2, 3, NULL, NULL,
        'system.boardauth:save', NULL, 'system:boardauth:save', 0, 1, 0, 1,
        'admin', NOW(), 'admin', NOW(), 1, 1, 0);

-- 3) 管理员授权（role_id=1，10012）：1100 目录行已存在，这里只补三行
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time,
                           create_by_id, update_by_id)
VALUES (4550000000000010001, 1, 4550000000000000101, 'admin', NOW(), 'admin', NOW(), 1, 1),
       (4550000000000010002, 1, 4550000000000000102, 'admin', NOW(), 'admin', NOW(), 1, 1),
       (4550000000000010003, 1, 4550000000000000103, 'admin', NOW(), 'admin', NOW(), 1, 1);

-- 执行后：清 Redis his:perm:*（角色权限缓存 TTL 10 分钟），或管理员点一次「刷新全部缓存」。
