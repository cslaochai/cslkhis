-- 681 手术间主数据维护独立授权（归口手术室 / 设备与供应室）
--
-- 起因：/surgery-rooms 的 新增/编辑/停用/删除 复用了「手术申请」的 ipd:surgery:add / ipd:surgery:delete，
--       这两个码授给医师(10013)、急诊医师(10019)、麻醉医师(10041)——临床岗位顺手就能改手术间主数据
--       （房间编码、名称、位置、层流档位、启停），真正维护它的手术室与设备科反而改不了，责任归口是错的。
-- 做法：新增隐藏按钮码 ipd:surgery:roomMaintain，把 upsert / deleteById 两个接口与页面四个动作都收到它上面，
--       只授 手术室护士(10042) 与 设备与供应室管理员(10049)。
--       ipd:surgery:add / ipd:surgery:delete 保留给「手术申请单」新增/删除，不动医师现有开单能力。

SET NAMES utf8mb4;

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
VALUES (8930000000000000003, '手术间管理-手术间维护', 8930000000000000001, 2, 3, NULL, NULL,
        'ipd.surgery.roomMaintain', NULL, 'ipd:surgery:roomMaintain',
        0, 0, 1, 0, 1, 'sql681', NOW(), 'sql681', NOW(), 0,
        '手术间主数据维护：新增/编辑/停用/删除手术间', 1, 1)
ON DUPLICATE KEY UPDATE menu_name   = VALUES(menu_name),
                        parent_id   = VALUES(parent_id),
                        permission  = VALUES(permission),
                        status      = 1,
                        del_flag    = 0,
                        update_by   = 'sql681',
                        update_time = NOW();

-- 手术室护士：页面 + 手术间维护
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000681001, r.id, 8930000000000000001, 'sql681', NOW(), 'sql681', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10042'
ON DUPLICATE KEY UPDATE update_by = 'sql681', update_time = NOW();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000681002, r.id, 8930000000000000003, 'sql681', NOW(), 'sql681', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10042'
ON DUPLICATE KEY UPDATE update_by = 'sql681', update_time = NOW();

-- 设备与供应室管理员：页面 + 手术间维护
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000681003, r.id, 8930000000000000001, 'sql681', NOW(), 'sql681', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10049'
ON DUPLICATE KEY UPDATE update_by = 'sql681', update_time = NOW();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000681004, r.id, 8930000000000000003, 'sql681', NOW(), 'sql681', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10049'
ON DUPLICATE KEY UPDATE update_by = 'sql681', update_time = NOW();
