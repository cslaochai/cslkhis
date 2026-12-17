-- 556-门诊输液护士岗位铺底（护士到门诊多挂一行 门诊部 岗位）
-- 背景：552 把原「护士(3)」拆成住院护士(3) / 门诊输液护士(46·10056) / 门诊治疗室护士(47·10057)，
--       并收回了 role 3 的门诊输液站(2180) 权限；但没有任何员工挂 10056 岗位，导致门诊输液站无人可用。
-- 方案：按 552 的口径，给心内科两名护士在「门诊部(19580096)」多挂一行 门诊输液护士(46) 岗位（is_primary=0，主岗位不动）。
-- 影响：sys_employee_post 增 2 行；执行后需清权限缓存 his:perm:role:*（或等 TTL）。

START TRANSACTION;

INSERT INTO sys_employee_post
  (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
   create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000556001, 896600000000000125, 46, 19580096, 0, '2026-01-01', NULL,
       'sql556', NOW(), 'sql556', NOW(), 1, 1
  FROM DUAL
 WHERE NOT EXISTS (
   SELECT 1 FROM sys_employee_post p
    WHERE p.id = 9223000000000556001
       OR (p.employee_id = 896600000000000125 AND p.role_id = 46 AND p.dept_id = 19580096)
 );

INSERT INTO sys_employee_post
  (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
   create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000556002, 897001020, 46, 19580096, 0, '2026-01-01', NULL,
       'sql556', NOW(), 'sql556', NOW(), 1, 1
  FROM DUAL
 WHERE NOT EXISTS (
   SELECT 1 FROM sys_employee_post p
    WHERE p.id = 9223000000000556002
       OR (p.employee_id = 897001020 AND p.role_id = 46 AND p.dept_id = 19580096)
 );

COMMIT;

-- 回查
-- SELECT p.id, e.emp_name, p.role_id, r.role_name, p.dept_id, p.is_primary FROM sys_employee_post p
--   JOIN sys_employee e ON e.id = p.employee_id JOIN sys_role r ON r.id = p.role_id
--  WHERE p.role_id = 46;
-- 期望：陆伟斌、康琴丹 各 1 行 46@19580096，且两人各自仍恰有 1 条 is_primary=1