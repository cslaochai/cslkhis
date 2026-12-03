-- 466 前台导诊与挂号收费窗口权限纠正（2026-12-03）
-- 背景：462 把 role7 当成「挂号收费窗口」补了 4101/1001，口径错了。
--   真实医院：一楼导诊台只做咨询指引、自助机协助、轮椅/平车与便民服务、报告打印指引、
--   失物招领/投诉接待、患者建档与信息更正 —— 不挂号、不收费；
--   挂号与挂号费收取在「挂号收费窗口」同一个窗口完成（role4 收费员）。
-- 动作：
--   1) role7 收回：200 门（急）诊管理目录、201 挂号预约、2002/2003/2004 挂号增改删、1001 收费结算窗口、4101 收费与结算目录；
--   2) role4 补齐：201 + 2002/2003/2004（挂号收费同窗，收费权限本就有）；
--   3) role7 补 4530000000000000101 门诊候诊屏（只读，用于告知「前面还有几位」）+ 父目录 3770000000000000101；
--   4) 同步两个岗位的职责备注（sys_role.remark）。
-- id 段：本文件专用 9210000000000046601 ~ 606（sys_role_menu.id 无自增，必须显式给值）。
-- 回滚：见文件末尾 ROLLBACK 段。

SET NAMES utf8mb4;

-- 1) role7 收回挂号与收费（连带收走空目录「门（急）诊管理」200）
DELETE FROM sys_role_menu
WHERE role_id = 7
  AND menu_id IN (200, 201, 2002, 2003, 2004, 1001, 4101);

-- 2) role4 补挂号（父目录「门（急）诊管理」+ 页面 + 三个按钮）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046607, 4, 200, 'sql466', 'sql466' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 4 AND x.menu_id = 200);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046601, 4, 201, 'sql466', 'sql466' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 4 AND x.menu_id = 201);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046602, 4, 2002, 'sql466', 'sql466' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 4 AND x.menu_id = 2002);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046603, 4, 2003, 'sql466', 'sql466' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 4 AND x.menu_id = 2003);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046604, 4, 2004, 'sql466', 'sql466' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 4 AND x.menu_id = 2004);

-- 3) role7 补门诊候诊屏（页面 + 父目录「监控大屏」），只读看候诊人数
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046605, 7, 3770000000000000101, 'sql466', 'sql466' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 7 AND x.menu_id = 3770000000000000101);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046606, 7, 4530000000000000101, 'sql466', 'sql466' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 7 AND x.menu_id = 4530000000000000101);

-- 4) 岗位职责备注对齐真实口径
UPDATE sys_role
SET remark = '门诊服务台岗：就医咨询与指引、自助机协助、轮椅平车与便民服务、报告打印指引、失物招领与投诉接待、患者建档与信息更正；不挂号、不收费、不接触病历与医嘱。'
WHERE id = 7;

UPDATE sys_role
SET remark = '挂号收费窗口岗：挂号/退号与门诊收费同窗办理、住院预交与结算、发票与退费受理、财务日结；不修改价格与医保政策。'
WHERE id = 4;

-- ROLLBACK（如需恢复 466 前状态）：
-- DELETE FROM sys_role_menu WHERE role_id=4 AND menu_id IN (201,2002,2003,2004);
-- DELETE FROM sys_role_menu WHERE role_id=7 AND menu_id IN (3770000000000000101,4530000000000000101);
-- INSERT INTO sys_role_menu(id,role_id,menu_id)
--   SELECT 9210000000000046611+(ROW_NUMBER() OVER (ORDER BY x.id)), 7, x.id FROM sys_menu x
--   WHERE x.id IN (200,201,2002,2003,2004,1001,4101)
--     AND NOT EXISTS (SELECT 1 FROM sys_role_menu y WHERE y.role_id=7 AND y.menu_id=x.id);
