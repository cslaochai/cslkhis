-- 621-急诊交班台账独立成菜单
--
-- 现状（改前）：交班台账塞在 607「专项质控」页签里，但
--   ① 归属不对：专项质控是临床路径/单病种的专项质量工具，交班台账是「交接班制度」（十八项核心制度之一）的落实凭证；
--   ② 权限不对：台账接口 handoverListPage 按 qc:clinicalPath:list 放行 —— 谁有临床路径权限谁就能看交班，而真正的读者
--      （医务科/科主任）看到的却是一个跟质控混在一起的页签。
--
-- 改后：独立菜单挂在 29700「医疗质量与病案」下，权限码 opd:emergency:handoverLedger:list；
--      台账接口同步改认这个码（EmergencyController#handoverListPage/#handoverGetDetailById）。
-- 不授给当班医生：医生站只保留「交班」动作（opd:emergency:handover），台账是监管视角。

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, create_by_id, update_by_id)
VALUES (29664, '急诊交班台账', 29700, 12, 2, '/emergency-handover', 'emergency/EmergencyHandoverLedgerView',
        'emg.handoverLedger', 'Tickets', 'opd:emergency:handoverLedger:list',
        0, 0, 1, 1, 1, 'admin', NOW(), 'admin', NOW(), 0, 1, 1)
ON DUPLICATE KEY UPDATE menu_name    = VALUES(menu_name),
                        parent_id    = VALUES(parent_id),
                        sort_order   = VALUES(sort_order),
                        path         = VALUES(path),
                        component    = VALUES(component),
                        permission   = VALUES(permission),
                        is_visible   = VALUES(is_visible),
                        update_time  = NOW();

-- 授权：系统管理员 / 病案质控员 / 医务科管理员 / 科主任
INSERT IGNORE INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES (2966400000000000001, 1, 29664, 'admin', NOW(), 'admin', NOW(), 1, 1),
       (2966400000000000002, 15, 29664, 'admin', NOW(), 'admin', NOW(), 1, 1),
       (2966400000000000003, 26, 29664, 'admin', NOW(), 'admin', NOW(), 1, 1),
       (2966400000000000004, 27, 29664, 'admin', NOW(), 'admin', NOW(), 1, 1);