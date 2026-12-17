-- 565-主数据字典按真实医院归口重新授权
-- 背景：几类主数据字典的授权与真实医院归口有出入，按「谁定内容、谁负责」对齐：
--   1) 价格管理(1007)/浮动定价审批(9210000000000002147)：价格归财务科物价口——物价员(40)维护、
--      财务科负责人(48)经工作流初审（561）、院领导(18)终审。院办值班管理员(36) 是行政总值班岗，
--      不该看价格管理也不该持有审批码；财务科负责人(48) 缺价格管理查看入口。
--      → 删 36 的 1007/9210000000000002147；给 48 补父目录 4101（收费与结算）+ 1007 只读（不给 2146 修改）。
--   2) 编码字典(1140)：病案室编码员(14)全量维护，1/15/26 只读查码。手术室护士(32) 507 特意开的只读
--      与真实岗位不符（手术室不查 ICD 码表），且 29700 下 32 只有 1140 这一个子菜单。
--      → 删 32 的 1140 与空父目录 29700。
--   3) 检查项目字典(404)：放射诊断医师(20) 岗位职责写明「检查项目字典维护」，但只有查看没有写按钮。
--      → 给 20 补 2047 新增/修改、2048 删除（6 医技人员、12 检查技师 保留写）。
--   4) 检验项目字典(405)：归检验科，检验技师(11) 此前只有查看。
--      → 给 11 补 5490000000000000001 新增/修改、5490000000000000002 删除（6 医技人员 保留写）。
-- 未动（已符合）：耗材字典(2921)→38 物资库管员；医嘱基础/抗菌药物分级目录→13 临床药师；
--   医保付费测算(907/909/910)、医保政策配置(1006)、医保目录对照(1009)→16 医保结算员。
-- 幂等：删除按 (role_id, menu_id) 物理删；插入按 (role_id, menu_id) 判重。
-- 影响：sys_role_menu -4 / +4 行。执行后清权限缓存：his:perm:role:* + his:user:identity:*。

START TRANSACTION;

-- 1) 院办值班管理员(36) 收回价格管理查看与浮动定价审批
DELETE FROM sys_role_menu
 WHERE role_id = 36
   AND menu_id IN (1007, 9210000000000002147);

-- 2) 财务科负责人(48) 补「收费与结算」目录 + 「价格管理」只读
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5650000000000000001, 48, 4101, 'sql565', NOW(), 'sql565', NOW(), 0, 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 48 AND menu_id = 4101);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5650000000000000002, 48, 1007, 'sql565', NOW(), 'sql565', NOW(), 0, 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 48 AND menu_id = 1007);

-- 3) 手术室护士(32) 收回编码字典只读与空父目录
DELETE FROM sys_role_menu
 WHERE role_id = 32
   AND menu_id IN (1140, 29700);

-- 4) 放射诊断医师(20) 补检查项目字典写按钮
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5650000000000000003, 20, 2047, 'sql565', NOW(), 'sql565', NOW(), 0, 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 20 AND menu_id = 2047);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5650000000000000004, 20, 2048, 'sql565', NOW(), 'sql565', NOW(), 0, 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 20 AND menu_id = 2048);

-- 5) 检验技师(11) 补检验项目字典写按钮
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5650000000000000005, 11, 5490000000000000001, 'sql565', NOW(), 'sql565', NOW(), 0, 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 11 AND menu_id = 5490000000000000001);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5650000000000000006, 11, 5490000000000000002, 'sql565', NOW(), 'sql565', NOW(), 0, 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 11 AND menu_id = 5490000000000000002);

COMMIT;

-- 回查 1：36 已无 1007/9210000000000002147；48 有 4101/1007
-- SELECT role_id, menu_id FROM sys_role_menu WHERE (role_id = 36 AND menu_id IN (1007, 9210000000000002147))
--    OR (role_id = 48 AND menu_id IN (4101, 1007));
-- 回查 2：32 已无 1140/29700
-- SELECT role_id, menu_id FROM sys_role_menu WHERE role_id = 32 AND menu_id IN (1140, 29700);
-- 回查 3：检查/检验项目字典写按钮归属
-- SELECT m.permission, GROUP_CONCAT(rm.role_id ORDER BY rm.role_id) FROM sys_menu m
--   LEFT JOIN sys_role_menu rm ON rm.menu_id = m.id
--  WHERE m.permission IN ('medtech:inspectionItems:add','medtech:inspectionItems:delete',
--                         'medtech:laboratoryItems:add','medtech:laboratoryItems:delete')
--  GROUP BY m.permission;