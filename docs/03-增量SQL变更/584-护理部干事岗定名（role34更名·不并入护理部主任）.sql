-- 584-护理部干事岗定名（role 34 更名，权限与岗位归属不动）
-- 起因：583 把 34 收成「护理岗名册 + 岗位调配」7 条授权后，要回答「这个岗在真实医院归谁」。
-- 结论：34 不并入 29 护理部主任，只更名定岗为「护理部干事（分管人力）」。三条依据：
--   1) 29 已有真人陈梦玉（E618001，护理部，主岗 2015 起）。再把沈秀莹挂 29 = 同一科两个护理部主任，
--      sys_employee_post 唯一键 uk_emp_role_dept 不拦（emp 不同），数据上查不出来，编制上说不通；
--   2) 29 的授权含 2945 排班值守中心 / 331 护理排班 / 2938 排班总览 / 29700 总值班——把调配岗并过去，
--      等于把 583 刚撤掉的排班页原样还回来，和「调配员不看排班」直接冲突；
--   3) 三甲医院护理部就是两级：主任审批统筹、干事经手调配（人力/质控干事）。调配天天点「岗位调配」，
--      这个动作在干事手里，不在主任手里（操作与审批分离）。
-- 口径：
--   ① 仅改 sys_role 34 的 role_name / remark，status 保持 1、role_code 10044 保持不变
--      （role_code 是登录 currentRole、权限缓存 his:perm:role:*、EmployeeDispatchScope 的稳定标识）；
--   ② 岗位归属不动：沈秀莹（E537002）本就挂在护理部 19580078，主岗，无需改 sys_employee_post；
--   ③ 授权不动：仍为 583 收口后的 7 条（100/101/800/803/8934000000000000001/29654/29642）；
--   ④ 前端演示账号标签同步更名（LoginView 能力文案 + credAccounts 角色名）。
-- 影响：sys_role 1 行。执行后清 his:perm:role:*，沈秀莹重登。

SET NAMES utf8mb4;

START TRANSACTION;

UPDATE sys_role
SET role_name   = '护理部干事',
    remark      = '护理部人力干事岗（原护理调配员）：按需把在册护士调配到岗（岗位归属与生效日期维护，org:employee:post）；排班与审核归护士长(10)/科护士长(30)/护理部主任(29)；不新增编辑员工档案、不改变科室编制。',
    update_by   = 'sql584',
    update_time = NOW()
WHERE id = 34
  AND role_code = '10044';

COMMIT;

-- 回查
-- SELECT id, role_code, role_name, status, remark FROM sys_role WHERE id = 34;
-- 期望：10044 / 护理部干事 / 1；
-- SELECT rm.menu_id FROM sys_role_menu rm WHERE rm.role_id = 34 ORDER BY rm.menu_id;
-- 期望：100 / 101 / 800 / 803 / 29642 / 29654 / 8934000000000000001，共 7 行（与 583 一致，未变）；
-- SELECT ep.employee_id, e.name, ep.role_id, ep.dept_id, ep.is_primary FROM sys_employee_post ep
--   JOIN sys_employee e ON e.id = ep.employee_id WHERE ep.role_id = 34;
-- 期望：沈秀莹 / 34 / 19580078（护理部）/ 1，仅 1 行。
