-- 660-门诊医生「我的就诊」台账菜单 + 质控退回整改档位
-- 背景（2026-12-24 实测）：
--   1) 医生开完诊疗后没有「今天我看过哪些人」的入口。204 就诊总览归门诊办看全科室运转、207 门诊日志归防保看上报，
--      医生（role 2）两个菜单都没有，结诊后想回看处置单/病历/处方只能靠记忆翻医生站队列。
--   2) 病历被三级质控退回后，退回只改了流转单，病历本身仍是「已提交」只读 —— 医生没有任何可改的地方。
-- 本单落两件事：
--   a) record_status 增加 5-待整改：质控退回时门诊病历经「已提交(2)」转「待整改(5)」，医生改完提交回 2。
--      已归档(3) 病历不回退档位，改写一律走病历更正申请（医务批准后回写），守住归档不可改的合规底线。
--   b) 新增菜单「我的就诊」：path /my-visits，perm opd:myVisit:list，授 1 系统管理员 / 2 医师 / 27 科主任。
--      数据范围由 MyVisitServiceImpl 强制 doctorId = 当前登录员工，页面不提供医生/科室筛选。

-- ---------- a) 病历状态列注释补 5-待整改 ----------
ALTER TABLE biz_medical_record
    MODIFY COLUMN record_status TINYINT NULL COMMENT '病历状态（1-草稿 2-已提交 3-已归档 4-已作废 5-待整改）';

-- ---------- b) 菜单 ----------
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by,
                      update_time, del_flag, remark, create_by_id, update_by_id)
VALUES (9210000000000079001, '我的就诊', 200, 7, 2, '/my-visits', 'my-visits/MyVisitsView',
        'opd.myVisits', 'Tickets', 'opd:myVisit:list', 0, 1, 1, 1, 1,
        'sql660', now(), 'sql660', now(), 0, '门诊医生当天本人接诊患者回看（病历/我开的处置/整改与更正入口）', 1, 1)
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
                        update_by    = 'sql660',
                        update_time  = now();

-- 授 role 1 系统管理员 / 2 医师 / 27 科主任；门诊部(25)不分给本页 —— 他们走 204 就诊总览看全科室
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id,
                           update_by_id)
VALUES (9210000000000079011, 1, 9210000000000079001, 'sql660', now(), 'sql660', now(), 1, 1),
       (9210000000000079012, 2, 9210000000000079001, 'sql660', now(), 'sql660', now(), 1, 1),
       (9210000000000079013, 27, 9210000000000079001, 'sql660', now(), 'sql660', now(), 1, 1)
ON DUPLICATE KEY UPDATE update_by = 'sql660', update_time = now();
