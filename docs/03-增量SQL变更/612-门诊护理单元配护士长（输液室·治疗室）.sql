-- =====================================================================================
-- 612 门诊护理单元配护士长（门诊输液室 19580114 / 门诊治疗室 19580115）
--
-- 背景：610 把门诊护理拆成三个护理单元（门诊输液室 19580114、门诊治疗室 19580115、
--       门诊部 19580096）+ 三个岗位（10020 分诊 / 10056 输液 / 10057 治疗室）。
--       但护理单元只有护士、没有护士长（病区护士长 10021 岗位 0 条），后果是：
--       ① 护理排班仿真对该单元写周表直接 403（铺班人必须是本单元的 10021）；
--       ② 真实业务里也没有人能在「护理排班」里给这两个单元排班——排班管理码
--          nursing:schedule:list 是护士长/护理部持有，护士本人只有"我的排班"只读。
--
-- 口径：护理单元必须有护士长（卫健委《关于进一步加强医疗机构护理工作的通知》2020
--       + 广东/山东护士岗位管理指导意见：按护理单元细化岗位）。
--       门诊输液室在真实医院是独立护理单元、配 1 名护士长（某院门诊输液室 10 人编制、
--       1 名护士长，8 个班次）；门诊治疗室同理。
--       这里各指定 1 名本单元在岗护士兼任（is_primary=0，不改变其默认登录角色，
--       因此不影响输液站/治疗室的业务菜单）。
--
-- 幂等：WHERE NOT EXISTS 按 (employee_id, role_id, dept_id) 判重，可重复执行。
-- =====================================================================================

START TRANSACTION;

-- 门诊输液室 19580114 护士长：石琦芸（E93600162，员 8999000000000095199）
INSERT INTO sys_employee_post
    (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
     grant_source, create_by, create_by_id, create_time)
SELECT 9223000000006120001, 8999000000000095199, 10, 19580114, 0, '2026-01-01', '2028-12-31',
       1, 'admin', 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post
                  WHERE employee_id = 8999000000000095199 AND role_id = 10 AND dept_id = 19580114);

-- 门诊治疗室 19580115 护士长：卢若（E93600168，员 8999000000000095205）
INSERT INTO sys_employee_post
    (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
     grant_source, create_by, create_by_id, create_time)
SELECT 9223000000006120002, 8999000000000095205, 10, 19580115, 0, '2026-01-01', '2028-12-31',
       1, 'admin', 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post
                  WHERE employee_id = 8999000000000095205 AND role_id = 10 AND dept_id = 19580115);

COMMIT;

-- ---- 回查（执行后应各 1 行）----
-- SELECT p.id, e.emp_name, p.role_id, p.dept_id, p.is_primary, p.expire_date
--   FROM sys_employee_post p JOIN sys_employee e ON e.id = p.employee_id
--  WHERE p.dept_id IN (19580114, 19580115) AND p.role_id = 10;
--
-- 注：直接改库后须调 POST /api/system/role/refreshAllPermissionCache 刷新角色权限缓存；
--     岗位本身在登录/切岗时实时读取，不需要额外刷新。
