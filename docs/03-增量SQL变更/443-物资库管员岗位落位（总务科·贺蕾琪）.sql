-- ============================================================
-- 443-物资库管员岗位落位（总务科·贺蕾琪）
-- 日期：2026-11-29
-- 背景：442 已给 role 38（10048 物资库管员）补齐页面 + 按钮授权（901/2921/2123/2124），
--       但该角色自 341 建出后一直没有任何员工挂岗，物资耗材写操作实际无人可用。
-- 处理：给总务科 贺蕾琪（heleiqi / 员工 897001454）追加一条非主岗位：
--       employee_id=897001454, role_id=38, dept_id=19580084(总务科), is_primary=0。
--       —— 物资仓储归总务后勤，她原主岗位是 23（10033 行政人员），不接触临床数据；
--          非主岗位写法不破坏「每人恰一条 is_primary=1」硬不变量（主岗位仍是行政人员）。
-- 生效：岗位 status 由 expire_date 现算，本行 expire_date 为空 = 在职；effective_date 取当天。
-- 落地后：清 his:perm:role:10048 与 his:user:identity:heleiqi，
--          账号首次登录后在顶栏「切换岗位」选 物资库管员@总务科。
-- 回滚：见同目录 443-回滚.sql（只删这一行）。
-- ============================================================

INSERT INTO sys_employee_post
    (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
     create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT (SELECT IFNULL(MAX(id), 0) + 1 FROM sys_employee_post),
       897001454, 38, 19580084, 0, CURDATE(), NULL,
       'sql443', NOW(), 'sql443', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x
                  WHERE x.employee_id = 897001454 AND x.role_id = 38 AND x.dept_id = 19580084)
  AND EXISTS (SELECT 1 FROM sys_role r WHERE r.id = 38 AND r.role_code = '10048' AND r.del_flag = 0 AND r.status = 1)
  AND EXISTS (SELECT 1 FROM sys_employee e WHERE e.id = 897001454 AND e.del_flag = 0 AND e.status = 1)
  AND EXISTS (SELECT 1 FROM sys_department d WHERE d.id = 19580084 AND d.del_flag = 0);

-- 回查（可单独执行）
-- SELECT p.id, e.emp_name, r.role_name, d.dept_name, p.is_primary, p.effective_date, p.expire_date
-- FROM sys_employee_post p JOIN sys_employee e ON e.id = p.employee_id
-- JOIN sys_role r ON r.id = p.role_id JOIN sys_department d ON d.id = p.dept_id
-- WHERE p.employee_id = 897001454 ORDER BY p.is_primary DESC;
