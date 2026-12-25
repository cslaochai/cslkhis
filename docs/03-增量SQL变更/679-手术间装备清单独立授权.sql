-- 679 手术间装备清单独立授权（归口手术室护士 / 设备与供应室管理员）
--
-- 起因：装备清单按钮没有权限码，操作列对任何能进「手术间管理」的账号都显示；
--       保存接口又复用了「手术申请」的 ipd:surgery:add —— 系统管理员、医师、麻醉医师都能改清单，
--       与业务归口（设备科定应配档位、手术室填实有台账编码）不符。
-- 做法：新增按钮码 ipd:surgery:roomEquipment，只授 手术室护士(10042) 与 设备与供应室管理员(10049)；
--       这两个岗位原先没有「手术间管理」页面菜单，一并补授。
--       系统管理员继续保留页面（只读看手术间清单），不授该按钮码；医师/麻醉医师的 ipd:surgery:add 不变（那是开手术申请用的）。

SET NAMES utf8mb4;

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
VALUES (8930000000000000002, '手术间管理-装备清单', 8930000000000000001, 1, 3, NULL, NULL,
        'ipd.surgery.roomEquipment', NULL, 'ipd:surgery:roomEquipment',
        0, 0, 1, 0, 1, 'sql679', NOW(), 'sql679', NOW(), 0,
        '手术间装备清单维护：设备科定应配档位，手术室填实有台账编码', 1, 1)
ON DUPLICATE KEY UPDATE menu_name   = VALUES(menu_name),
                        parent_id   = VALUES(parent_id),
                        permission  = VALUES(permission),
                        status      = 1,
                        del_flag    = 0,
                        update_by   = 'sql679',
                        update_time = NOW();

-- 手术室护士：页面 + 装备清单按钮
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000679001, r.id, 8930000000000000001, 'sql679', NOW(), 'sql679', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10042'
ON DUPLICATE KEY UPDATE update_by = 'sql679', update_time = NOW();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000679002, r.id, 8930000000000000002, 'sql679', NOW(), 'sql679', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10042'
ON DUPLICATE KEY UPDATE update_by = 'sql679', update_time = NOW();

-- 设备与供应室管理员：页面 + 装备清单按钮
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000679003, r.id, 8930000000000000001, 'sql679', NOW(), 'sql679', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10049'
ON DUPLICATE KEY UPDATE update_by = 'sql679', update_time = NOW();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000679004, r.id, 8930000000000000002, 'sql679', NOW(), 'sql679', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10049'
ON DUPLICATE KEY UPDATE update_by = 'sql679', update_time = NOW();
