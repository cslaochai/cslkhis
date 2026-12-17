-- 556：手术清点记录随手术台次弹框打开（原独立菜单页 /operation-count 删除）。
-- 2924 由页面降为隐藏按钮，仅保留权限码 ipd:operationCount:list（手术总览台次行「器械清点」入口用它控权），
-- 三个按钮权限统一挂到手术排期页 306 下，避免出现孤儿菜单节点。
UPDATE sys_menu SET menu_type = 3, parent_id = 306, path = NULL, component = NULL, icon = NULL,
       is_visible = 0, update_by = 'sql556', update_time = NOW()
WHERE id = 2924;
UPDATE sys_menu SET parent_id = 306, update_by = 'sql556', update_time = NOW()
WHERE id IN (2926, 2927);

-- 系统管理员（role_id=1）补绑清点建单/登记两个按钮权限码（缺则补，已有跳过）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000556000 + ROW_NUMBER() OVER (ORDER BY m.id), 1, m.id, 'sql556', NOW(), 'sql556', NOW(), 1, 1
FROM sys_menu m
WHERE m.id IN (2926, 2927) AND m.del_flag = 0
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.id);
