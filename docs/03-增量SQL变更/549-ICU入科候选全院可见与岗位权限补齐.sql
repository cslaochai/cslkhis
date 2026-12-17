-- 549-ICU 入科可用性：候选患者全院可见 + ICU 岗位权限补齐
-- 现场：2026-12-17 用户反馈 ICU「没办法入科」。两处原因叠加：
--   1) /patient/icu/stay/admissions 候选人按岗位科室数据范围收口（deptScopeService.scopedDeptIds），
--      ICU 护士长/医生岗位 dept=19580050 只能看到 ICU 本科室患者，而本科室在院患者都已有在科记录被
--      NOT EXISTS 排除 → 入科弹框候选下拉为空。ICU 收治本就来自急诊、手术室、各普通/专科病区，
--      候选列表改为全院在院且无在科记录的患者（代码侧已改，写入侧仍按目标 ICU 床位校验科室权限）。
--   2) 权限铺底：ipd:icu:list/add/edit 只授给护士(3)/护士长(10)，ICU 医生(role 2) 打不开 ICU 页面；
--      系统管理员(role 1) 只有 icu:list / transfer:list，没有入出科登记与转科办理按钮（403）。
-- 权限归属口径：
--   - 医生(role 2) 补「ICU 专科监护」页(314) + 入科/出科登记(2169) + 监护记录单(2170)；
--     非 ICU 科室医生受数据范围收口（看不到别科 ICU 床位），写入由目标病区科室校验拦下。
--   - 系统管理员(role 1) 补 ICU 入出科登记(2169) + 监护记录单(2170) + 转科新增/修改/删除(2030/2031/2032)。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE id IN (5490000000000000001,5490000000000000002,5490000000000000003,
--                                          5490000000000000004,5490000000000000005,5490000000000000006,
--                                          5490000000000000007,5490000000000000008);
-- 执行后需清权限缓存：redis-cli -h 192.168.88.132 DEL his:perm:role:10012 his:perm:role:10013

SET NAMES utf8mb4;

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT * FROM (
    SELECT 5490000000000000001 AS id, 2 AS role_id, 314 AS menu_id, '超级管理员' AS create_by, NOW() AS create_time, '超级管理员' AS update_by, NOW() AS update_time, 1 AS create_by_id, 1 AS update_by_id
    UNION ALL SELECT 5490000000000000002, 2, 2169, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5490000000000000003, 2, 2170, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5490000000000000004, 1, 2169, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5490000000000000005, 1, 2170, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5490000000000000006, 1, 2030, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5490000000000000007, 1, 2031, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5490000000000000008, 1, 2032, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
) t
WHERE NOT EXISTS (
        SELECT 1 FROM `sys_role_menu` x WHERE x.role_id = t.role_id AND x.menu_id = t.menu_id
    )
  AND NOT EXISTS (
        SELECT 1 FROM `sys_role_menu` y WHERE y.id = t.id
    )
  AND EXISTS (
        SELECT 1 FROM `sys_menu` m WHERE m.id = t.menu_id AND m.del_flag = 0 AND m.status = 1
    );

-- 回查：期望 8 行
-- SELECT role_id, menu_id FROM sys_role_menu WHERE id BETWEEN 5490000000000000001 AND 5490000000000000008 ORDER BY id;