-- =============================================================================
-- 602-调配岗补授「岗位调配」按钮码（role 34 护理部干事 / role 35 医务调配员）
-- =============================================================================
-- 起因：583 的步骤②是「原持 org:employee:add(2118) 的角色，补授新码 org:employee:post」，
--       但 dev 库在 583 执行前 34/35 都已没有 2118（历史一轮治理已把员工新增码撤掉），
--       于是 SELECT ... FROM sys_role_menu WHERE menu_id = 2118 结果为空，一行都没补，
--       34/35 落成「有员工管理页、却没有岗位调配按钮」——调配员唯一业务动作被锁死。
-- 口径：岗位调配是 34/35 的本职动作，直接按角色显式授码，不再从 2118 反推。
--       34 = 100/101/800/803/8934000000000000001/29642/29654（7 条）；
--       35 在原 9 条上 +1 条 = 10 条（排班页 2945/2938/29611 不动，等单独拍板）。
-- 幂等：INSERT 带 NOT EXISTS 判重，重放 0 行。
-- 执行后清 his:perm:role:10044 / 10045，沈秀莹等调配岗账号重登。
-- =============================================================================

SET NAMES utf8mb4;

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`,
                             `create_by_id`, `update_by_id`)
SELECT 8934000000000020000 + r.role_id, r.role_id, 8934000000000000001,
       'sql602', NOW(), 'sql602', NOW(), 1, 1
FROM (SELECT 34 AS role_id UNION ALL SELECT 35) r
WHERE NOT EXISTS (SELECT 1
                  FROM sys_role_menu x
                  WHERE x.role_id = r.role_id
                    AND x.menu_id = 8934000000000000001);

-- 回查
-- SELECT rm.role_id, r.role_name, rm.menu_id FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id
--  WHERE rm.menu_id = 8934000000000000001;
-- 期望：34 / 护理部干事、35 / 医务调配员 各一行
