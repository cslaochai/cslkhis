-- 568-手术排期权限与排台人员候选收口（收回手术室护士越岗授权 + 助手按员工ID落库）
-- 背景：520 把「手术排台」连同 add/edit/delete 一并授给 32 手术室护士，且 544 又把日间手术页 316
--       与安排/完成按钮授给它；同时手术排期的「详情」无按钮权限码，任何进页面的人都能点。
-- 本脚本：
--   1) 32 手术室护士收回：2024 新增(发起/修改申请)、2025 修改、2026 取消、111 手术排台、
--      102 排台定版、316 日间手术、302 安排手术、303 完成手术。保留 306 手术排期页 + 112 术前核对 /
--      113 开台 / 114 完成登记（临床执行岗）。
--   2) 新增按钮码 115 ipd:surgery:detail「手术详情」，授给 1/26/27/31/45（不含任何护理岗）。
--   3) biz_operation_apply 增 assistant_ids，助手由自由文本改为多选员工（ID 落库 + 姓名快照）。
-- 执行后需清权限缓存：his:perm:role:*（TTL 10 分钟）。

START TRANSACTION;

-- 1) 手术室护士收回越岗授权
DELETE FROM sys_role_menu
WHERE role_id = 32
  AND menu_id IN (
    2024, 2025, 2026,                 -- 发起/修改/取消手术申请
    8930000000000000111,              -- 手术排台（归 45 手术室调度）
    8930000000000000102,              -- 排台定版（归 45 手术室调度）
    316,                              -- 日间手术
    8930000000000000302,              -- 日间手术-安排手术
    8930000000000000303               -- 日间手术-完成手术
  );

-- 2) 手术详情按钮码（幂等守卫：id / menu_key / permission 三道判重）
INSERT INTO sys_menu
  (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
   is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
   del_flag, remark, create_by_id, update_by_id)
SELECT 8930000000000000115, '手术详情', 306, 7, 3, NULL, NULL, 'ipd.surgery.detail', NULL, 'ipd:surgery:detail',
       0, 0, 1, 1, 1, 'sql568', '2026-12-17 14:00:00', 'sql568', '2026-12-17 14:00:00',
       0, '查看手术申请详情（系统管理员/医务科/科主任/麻醉医师/手术室调度，不含护理岗）', 1, 1
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu
  WHERE id = 8930000000000000115 OR menu_key = 'ipd.surgery.detail' OR permission = 'ipd:surgery:detail'
);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000321, 1, 8930000000000000115, 'sql568', '2026-12-17 14:00:00', 'sql568', '2026-12-17 14:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 8930000000000000115)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000321);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000323, 26, 8930000000000000115, 'sql568', '2026-12-17 14:00:00', 'sql568', '2026-12-17 14:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 26 AND menu_id = 8930000000000000115)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000323);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000324, 27, 8930000000000000115, 'sql568', '2026-12-17 14:00:00', 'sql568', '2026-12-17 14:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 8930000000000000115)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000324);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000325, 31, 8930000000000000115, 'sql568', '2026-12-17 14:00:00', 'sql568', '2026-12-17 14:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 31 AND menu_id = 8930000000000000115)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000325);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000326, 45, 8930000000000000115, 'sql568', '2026-12-17 14:00:00', 'sql568', '2026-12-17 14:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 45 AND menu_id = 8930000000000000115)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000326);

-- 3) 助手按员工ID落库（姓名仍落 assistant_name 快照）
ALTER TABLE biz_operation_apply
  ADD COLUMN assistant_ids varchar(500) COMMENT '助手员工ID列表（逗号分隔）' AFTER surgeon_name;

UPDATE sys_menu
SET remark = '排台与改期（仅手术室调度）', update_by = 'sql568', update_time = NOW()
WHERE id = 8930000000000000111;

UPDATE sys_role
SET remark = '手术室护理执行岗：负责术前核对、手术开台、完成登记、三方核查、器械清点与医废处理；不排台、不发起/修改/取消手术申请、不看日间手术（排台与定版归 45 手术室调度/10 护士长）。',
    update_by = 'sql568', update_time = NOW()
WHERE id = 32;

COMMIT;

-- 回查（期望：role 32 剩余 16 行，且不含 2024/2025/2026/111/316/302/303；detail 码授 6 个角色）
-- SELECT rm.role_id, m.permission FROM sys_role_menu rm LEFT JOIN sys_menu m ON m.id = rm.menu_id
-- WHERE rm.role_id = 32 ORDER BY CAST(rm.menu_id AS UNSIGNED);
-- SELECT role_id FROM sys_role_menu WHERE menu_id = 8930000000000000115 ORDER BY role_id;