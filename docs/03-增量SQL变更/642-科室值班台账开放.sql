-- =====================================================================================
-- 642-科室值班台账开放（科室排班员可排/科主任可看本科室值守）
--
-- 背景：值班排班页（/duty-roster，菜单 806「全院总值班」）此前只授给 4 个院级角色
--       （10012 系统管理员、10036 医务科管理员、10039 护理部主任、10046 院办值班管理员），
--       科室排班员（10038）与科主任（10037）连页面都进不去，访问 /duty-roster 被路由守卫弹回工作台
--       并提示「「全院总值班」不属于当前角色」。结果：科室自己的一线白/夜班只能报医务科代排。
--
-- 本次口径（对齐三甲医院实际）：科室医师值班的「位」属于科室，排班权归科室；
--       全院总值班（医疗/护理/行政/院领导带班）仍归口医务科/护理部/院办，科室只读不可改。
--       ① 10038 科室排班员：开放页面 + 登记/修改 + 临时换班（不含删除、不含审核发布）
--       ② 10037 科主任：只开页面（看本科室值班台账），不给任何写按钮
--       数据范围不靠授权表，靠角色的 data_scope=3（本部门）：
--       role 10037/10038 的 data_scope=3 → DeptScopeService.isScoped()=true，
--       后端 DutyRosterServiceImpl 只放/只出「点位 org_id ∈ 授权科室」的临床点位，
--       跨科室排班由 assertPostManageable 直接拦下；院级角色 data_scope=1，不受影响。
-- =====================================================================================

-- ① 授权前快照（回滚与审计用）
DROP TABLE IF EXISTS bak_role_menu_duty_20261223;
CREATE TABLE bak_role_menu_duty_20261223 AS
SELECT rm.* FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
WHERE r.role_code IN ('10037', '10038');

-- ② 科室排班员（role_id=28 / role_code 10038）：页面 + 登记修改 + 临时换班
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time, update_by, update_by_id, update_time)
SELECT 9223122300000000201, 28, 806, 'admin', 1, NOW(), '', 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 28 AND menu_id = 806);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time, update_by, update_by_id, update_time)
SELECT 9223122300000000202, 28, 2668, 'admin', 1, NOW(), '', 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 28 AND menu_id = 2668);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time, update_by, update_by_id, update_time)
SELECT 9223122300000000203, 28, 2670, 'admin', 1, NOW(), '', 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 28 AND menu_id = 2670);

-- ③ 科主任（role_id=27 / role_code 10037）：只开页面，只读（2668/2669/2670/2982 一概不给）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time, update_by, update_by_id, update_time)
SELECT 9223122300000000204, 27, 806, 'admin', 1, NOW(), '', 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 806);

-- ④ 父目录 2945「排班值守中心」两个角色本来就有，无需补；806 的父级链 = 2945 → 806，侧栏可直接渲染

-- ⑤ 权限缓存清理（改 role_menu 必须清，否则最长一个缓存周期内仍按旧集合判权）
--    redis-cli -a 123456 DEL his:perm:role:10037 his:perm:role:10038

-- ⑥ 授权后复核（应返回 4 行：10038×3、10037×1）
SELECT r.role_code, m.id AS menu_id, m.menu_name, m.permission
FROM sys_role r JOIN sys_role_menu rm ON rm.role_id = r.id JOIN sys_menu m ON m.id = rm.menu_id
WHERE r.role_code IN ('10037', '10038') AND m.id IN (806, 2668, 2670)
ORDER BY r.role_code, m.id;

-- ⑦ 数据范围口径复核：只有 10037/10038 是 data_scope=3（本部门），其余值班相关角色必须 =1
SELECT role_code, role_name, data_scope FROM sys_role
WHERE role_code IN ('10012', '10036', '10037', '10038', '10039', '10046') ORDER BY role_code;

-- ⑧ 回滚：删除本次新增的 4 行授权（幂等，重放为 0 行）
-- DELETE FROM sys_role_menu WHERE id IN (9223122300000000201, 9223122300000000202,
--                                        9223122300000000203, 9223122300000000204);
-- 或整表回滚：TRUNCATE sys_role_menu; INSERT INTO sys_role_menu SELECT * FROM bak_role_menu_duty_20261223;
-- 回滚后同样要清 Redis：DEL his:perm:role:10037 his:perm:role:10038
-- 注意：DutyRosterServiceImpl 的数据范围收口（narrowToAllowedDepts / assertPostManageable）是代码层，
--      回滚授权后自然不生效，不需要跟着改代码。
