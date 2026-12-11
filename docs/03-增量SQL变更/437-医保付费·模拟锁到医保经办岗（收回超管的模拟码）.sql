-- 437-医保付费·模拟锁到医保经办岗（收回超管的模拟码）
-- 背景：436 把「模拟」从查询码里拆出来，但模拟码仍只是普通按钮权限——任何角色在「角色管理」里勾一下就能跑。
--       2026-11-29 09:52 / 09:57，系统管理员(role_id=1) 被界面操作授了 9072/9074（create_by 为空，
--       id 走 redis 序列 9210000000000020312/13），于是超管进「医保付费」又能点「模拟 / 批量模拟」。
--       而模拟会写 biz_drg_sim_result / biz_dip_sim_result，出院结算还复用这批结果。
-- 本脚本：① 收回所有「非医保结算员(10027)」的模拟码（可重跑，幂等）；② 回查；③ 回滚段。
-- 配套代码：DrgSimController / DipSimController 的 simulate* 已改为
--       hasAuthority(权限码) and hasAnyAuthority('ROLE_10027')（com.his.charge.support.MedpayRoles），
--       此后即便有人再把模拟码勾给超管，接口仍 403 —— 数据收回是「现在能不能点」，岗位闸是「以后勾了也不生效」。
-- 执行后：清 his:perm:role:* 缓存（角色管理页「刷新权限缓存」按钮，或 redis 删键）。

START TRANSACTION;

-- ① 收回：模拟码只留给医保结算员
DELETE rm FROM sys_role_menu rm
    INNER JOIN sys_menu m ON m.id = rm.menu_id
    INNER JOIN sys_role r ON r.id = rm.role_id
WHERE m.permission IN ('report:drg:sim', 'report:dip:sim')
  AND r.role_code <> '10027';

-- 回查 1：现在还持模拟码的角色（预期只有 10027 医保结算员）
SELECT r.role_code, r.role_name, m.id AS menu_id, m.permission
FROM sys_role_menu rm
         JOIN sys_role r ON r.id = rm.role_id
         JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.permission IN ('report:drg:sim', 'report:dip:sim')
ORDER BY r.role_code, m.id;

-- 回查 2：系统管理员在本页的码（预期只剩 9071/9073/9075 三个只读页签）
SELECT m.id, m.menu_name, m.permission
FROM sys_role_menu rm
         JOIN sys_role r ON r.id = rm.role_id
         JOIN sys_menu m ON m.id = rm.menu_id
WHERE r.role_code = '10012'
  AND m.id IN (907, 9071, 9072, 9073, 9074, 9075)
ORDER BY m.id;

COMMIT;

-- 回滚（把模拟码还给系统管理员；仅本脚本回退用，不建议常态执行）：
-- INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
-- VALUES (9210000000000020312, 1, 9072, '', NOW(), '', NOW(), 0, 0),
--        (9210000000000020313, 1, 9074, '', NOW(), '', NOW(), 0, 0);
