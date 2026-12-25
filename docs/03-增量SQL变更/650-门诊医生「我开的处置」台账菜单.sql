-- 650-门诊医生「我开的处置」台账菜单
-- 背景：649 把处置开单收口到门诊医生站，但入口只是医生站里「接诊中」患者旁边的按钮——
--       患者一结诊离队，医生就再也进不去，看不到自己开过哪些处置、做到第几次。
--       本单补一个只读台账菜单，按开单日期回溯（含已结诊、已取消的疗程）。
-- 权限：opd:treatmentApply:myList，授 1 系统管理员 / 2 医生 / 27 科主任（与 649 开处置同口径）。
-- 数据范围：后端 listPageMyApplies 强制 doctorId = 当前登录员工，前端不提供医生/科室筛选。
-- 只读：打卡、改期、计费核销仍在门诊治疗室（菜单 206，仅 role 1/47）。

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by,
                      update_time, del_flag, remark, create_by_id, update_by_id)
VALUES (9210000000000078001, '我开的处置', 200, 8, 2, '/my-treatment-applies', 'treatment/MyTreatmentAppliesView',
        'opd.myTreatmentApplies', 'Tickets', 'opd:treatmentApply:myList', 0, 1, 1, 1, 1,
        'sql650', now(), 'sql650', now(), 0, '门诊医生回看本人开出的处置单（含已结诊患者），只读', 1, 1)
ON DUPLICATE KEY UPDATE menu_name    = VALUES(menu_name),
                        parent_id    = VALUES(parent_id),
                        sort_order   = VALUES(sort_order),
                        menu_type    = VALUES(menu_type),
                        path         = VALUES(path),
                        component    = VALUES(component),
                        menu_key     = VALUES(menu_key),
                        permission   = VALUES(permission),
                        is_visible   = VALUES(is_visible),
                        status       = VALUES(status),
                        del_flag     = 0,
                        remark       = VALUES(remark),
                        update_by    = 'sql650',
                        update_time  = now();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id,
                           update_by_id)
VALUES (9210000000000078011, 1, 9210000000000078001, 'sql650', now(), 'sql650', now(), 1, 1),
       (9210000000000078012, 2, 9210000000000078001, 'sql650', now(), 'sql650', now(), 1, 1),
       (9210000000000078013, 27, 9210000000000078001, 'sql650', now(), 'sql650', now(), 1, 1)
ON DUPLICATE KEY UPDATE update_by = 'sql650', update_time = now();
