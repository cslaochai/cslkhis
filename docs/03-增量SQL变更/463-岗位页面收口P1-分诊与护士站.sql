-- ============================================================
-- 463 岗位页面收口 P1：门诊分诊 / 挂号收费 / 护士长 越界页面收回，护士补排班查看
-- 日期：2026-12-03
-- 依据：docs/00-开发文档/109-岗位页面与权限重构设计-真实医院口径.md
-- 真实医院口径：
--   ① 分诊台不做病史回溯、不排急诊班、不派机器人；患者标签可新增（优先/优抚），删除归门诊办。
--   ② 挂号收费窗口不看候诊大屏；候诊屏归分诊台与门诊办。
--   ③ 病区护士长不看门诊/急诊/手术室公告屏（只保留病区护理大屏）。
--   ④ 护士要看自己的班表，补「护理排班」只读（目录 2945 + 页面 331）。
-- 前置：sys_role_menu 唯一键 uk_role_menu(role_id, menu_id) 不含 del_flag，本文件只删不加重复。
-- 执行后必须清 Redis：his:perm:role:10014 / 10018 / 10020 / 10021（后缀是 role_code）
-- 回滚：见文件末尾注释。
-- ============================================================

-- ---------- 1. 门诊分诊护士(role9)：收越界 ----------
-- 患者360(703)、健康档案(705)、急诊值班(29605)、急诊大屏(4530000000000000102)、
-- 机器人派单(4210000000000000102)、患者标签-删除(2110)
DELETE FROM sys_role_menu
WHERE role_id = 9
  AND menu_id IN (703, 705, 29605, 4530000000000000102, 4210000000000000102, 2110);

-- 29605 摘掉后「排班值守中心」目录(2945)对本角色已无子节点，一并回收
DELETE FROM sys_role_menu WHERE role_id = 9 AND menu_id = 2945;

-- ---------- 2. 前台导诊(role7)：收候诊屏与空目录 ----------
-- 门诊候诊屏(4530000000000000101)；该目录(3770000000000000101 监控大屏)随之无子节点，一并回收
DELETE FROM sys_role_menu
WHERE role_id = 7 AND menu_id IN (4530000000000000101, 3770000000000000101);

-- ---------- 3. 护士长(role10)：收门诊/急诊/手术室公告屏 ----------
-- 保留 3770000000000000101 监控大屏目（其下仍有 4500000000000000102 病区护理大屏）
DELETE FROM sys_role_menu
WHERE role_id = 10
  AND menu_id IN (4530000000000000101, 4530000000000000102, 4530000000000000103);

-- ---------- 4. 护士(role3)：补护理排班只读 ----------
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES (9210000000000004631, 3, 2945, 'menu-govern-463', NOW(), 'menu-govern-463', NOW(), 1, 1)
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES (9210000000000004632, 3, 331, 'menu-govern-463', NOW(), 'menu-govern-463', NOW(), 1, 1)
ON DUPLICATE KEY UPDATE update_time = NOW();

-- ---------- 回查 ----------
-- role9：应 0 行；role7：应 0 行；role10：应 0 行；role3：应 2 行
SELECT role_id, COUNT(*) AS remain
FROM sys_role_menu
WHERE (role_id = 9 AND menu_id IN (703, 705, 29605, 4530000000000000102, 4210000000000000102, 2110, 2945))
   OR (role_id = 7 AND menu_id IN (4530000000000000101, 3770000000000000101))
   OR (role_id = 10 AND menu_id IN (4530000000000000101, 4530000000000000102, 4530000000000000103))
   OR (role_id = 3 AND menu_id IN (2945, 331))
GROUP BY role_id;

-- ---------- 回滚 ----------
-- INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
-- VALUES (9210000000000004639, 9, 703, 'menu-govern-463-rollback', NOW(), 'menu-govern-463-rollback', NOW(), 1, 1),
--        (9210000000000004638, 9, 705, 'menu-govern-463-rollback', NOW(), 'menu-govern-463-rollback', NOW(), 1, 1),
--        (9210000000000004637, 9, 29605, 'menu-govern-463-rollback', NOW(), 'menu-govern-463-rollback', NOW(), 1, 1),
--        (9210000000000004636, 9, 4530000000000000102, 'menu-govern-463-rollback', NOW(), 'menu-govern-463-rollback', NOW(), 1, 1),
--        (9210000000000004635, 9, 4210000000000000102, 'menu-govern-463-rollback', NOW(), 'menu-govern-463-rollback', NOW(), 1, 1),
--        (9210000000000004634, 9, 2110, 'menu-govern-463-rollback', NOW(), 'menu-govern-463-rollback', NOW(), 1, 1),
--        (9210000000000004633, 9, 2945, 'menu-govern-463-rollback', NOW(), 'menu-govern-463-rollback', NOW(), 1, 1),
--        (9210000000000004630, 7, 4530000000000000101, 'menu-govern-463-rollback', NOW(), 'menu-govern-463-rollback', NOW(), 1, 1),
--        (9210000000000004629, 7, 3770000000000000101, 'menu-govern-463-rollback', NOW(), 'menu-govern-463-rollback', NOW(), 1, 1),
--        (9210000000000004628, 10, 4530000000000000101, 'menu-govern-463-rollback', NOW(), 'menu-govern-463-rollback', NOW(), 1, 1),
--        (9210000000000004627, 10, 4530000000000000102, 'menu-govern-463-rollback', NOW(), 'menu-govern-463-rollback', NOW(), 1, 1),
--        (9210000000000004626, 10, 4530000000000000103, 'menu-govern-463-rollback', NOW(), 'menu-govern-463-rollback', NOW(), 1, 1);
-- DELETE FROM sys_role_menu WHERE role_id = 3 AND menu_id IN (2945, 331);
-- 然后 DEL his:perm:role:10014 / 10018 / 10020 / 10021
