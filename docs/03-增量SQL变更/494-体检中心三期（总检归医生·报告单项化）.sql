-- =============================================================================
-- 494 体检中心三期：总检权限归医生 · 报告明细到单项
-- 依赖：493（体检中心二期：登记结果二合一、体检价格定价 29901）
-- 执行：mysql -h192.168.88.132 -uxz_feng -p hn_biz_his < 494-....sql
--
-- 一、权限：总检结论是临床行为，只有医生能做
--   1) 新增按钮「体检登记-总检」checkup:record:conclude，挂 905 体检登记
--   2) 授予 医生(2) 与 门诊办管理员(25)；医生角色同时获得「体检中心」父目录与体检登记页
--   3) 系统管理员(1) 收回体检全部写权限，只保留三个菜单的查看（体检登记/套餐/定价）
--   4) 体检中心前台(43) 按岗位职责不接触总检，不授予
--
-- 二、结构：结果明细拆到单项（血常规 15 项、肝功能九项 9 项…），报告按组合分组
--   biz_checkup_result 增 group_name（组合名）与 unit（单位）
-- =============================================================================

SET NAMES utf8mb4;

-- §1 结果表：组合名与单位
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_checkup_result' AND COLUMN_NAME = 'group_name');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_checkup_result ADD COLUMN group_name varchar(100) NULL COMMENT ''组合/项目组名称（血常规、肝功能九项等）'' AFTER item_name',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_checkup_result' AND COLUMN_NAME = 'unit');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_checkup_result ADD COLUMN unit varchar(50) NULL COMMENT ''计量单位'' AFTER ref_standard',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- §2 总检按钮
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, menu_key, permission, icon, sort_order,
                      is_visible, status, create_by, create_time, update_by, update_time, del_flag, remark,
                      create_by_id, update_by_id)
SELECT 9210000000000013001, 905, '体检登记-总检', 3, '', '', 'checkup.record.conclude', 'checkup:record:conclude', '', 50,
       1, 1, 'sql494', NOW(), 'sql494', NOW(), 0, '总检结论与出报告，仅体检医师',
       1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 9210000000000013001)
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE permission = 'checkup:record:conclude' AND del_flag = 0);

-- §3 授权：医生看体检中心并能总检；门诊办管理员保留总检
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000049501, 2, 1400, 'sql494', NOW(), 'sql494', NOW(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 1400);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000049502, 2, 905, 'sql494', NOW(), 'sql494', NOW(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 905);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000049503, 2, 9210000000000013001, 'sql494', NOW(), 'sql494', NOW(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 9210000000000013001);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000049504, 25, 9210000000000013001, 'sql494', NOW(), 'sql494', NOW(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 25 AND menu_id = 9210000000000013001);
-- 医生要能走完整流程：登记、开始体检、录结果、总检
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000049505, 2, 2131, 'sql494', NOW(), 'sql494', NOW(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 2131);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000049506, 2, 2132, 'sql494', NOW(), 'sql494', NOW(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 2132);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000049507, 2, 9210000000000011001, 'sql494', NOW(), 'sql494', NOW(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 9210000000000011001);

-- §4 系统管理员收回体检写权限（只读：菜单 905/2930/29901 仍可见）
DELETE FROM sys_role_menu
WHERE role_id = 1
  AND menu_id IN (2131, 2132, 2133,
                  9210000000000011001, 9210000000000011002, 9210000000000011003,
                  9210000000000012001, 9210000000000012002);

-- §5 回查
SELECT * FROM (
  SELECT '菜单' AS kind, id AS a, menu_name AS b, permission AS c FROM sys_menu WHERE id = 9210000000000013001
  UNION ALL
  SELECT '授权', role_id, menu_id, '' FROM sys_role_menu WHERE menu_id = 9210000000000013001
) t ORDER BY kind, a;
SELECT role_id, COUNT(*) AS checkup_btn_cnt
FROM sys_role_menu
WHERE menu_id IN (SELECT id FROM sys_menu WHERE menu_type = 3 AND permission LIKE 'checkup:%')
GROUP BY role_id ORDER BY role_id;

-- §6 清权限缓存（应用侧 10 分钟 TTL；执行后可等 TTL 或手工清 Redis）
-- DEL his:perm:role:*  /  DEL his:user:identity:*