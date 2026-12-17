-- 546-急诊分诊护士权限归位：撤患者中心菜单、患者标签权限拆「字典维护 / 给患者打标」、分诊台内联打标
-- 背景：急诊分诊护士（role_id 44）菜单里挂着整个患者中心（701/703/704/705），但她既不该看 360 视图/健康档案，
--       也不该维护全院标签字典；她需要的是：门户里的「急诊值班表」+ 门急诊的「急诊分诊工作台」，并在分诊台卡片上
--       看到患者标签、顺手打标（三无、绿通、传染病等分诊判别信息）。
-- 改动：
--   1) 标签权限拆两码：patient:tag:dict:add/delete 维护标签字典（2109/2110 原地改名）；
--      patient:tag:mark:add/delete 给患者挂/摘标签（新增按钮 5450000000000000101/102，挂急诊分诊工作台 205 下）。
--   2) 标签字典维护只留给 系统管理员(1)、门诊办管理员(25)、医务科管理员(26)；
--      门诊分诊护士(9) 与 急诊分诊护士(44) 收回 704/2109/2110。
--   3) 打标码授给会用到标签弹框的岗位：1 系统管理员、2 医生、3 护士、8 急诊医生、9 门诊分诊护士、44 急诊分诊护士。
--   4) 急诊分诊护士(44) 收回：700 患者中心、701 患者管理、703 患者 360 视图、704 患者标签、705 健康档案、
--      2109/2110 标签按钮、2111/2112 健康档案按钮、2945 排班值守中心（29605 已移入门户后为空壳）、
--      4210000000000000102 调度-新建派单（与分诊无关）。
--      「急诊值班表」29605 已在门户 100 下，SysMenuServiceImpl.mergeWithPortalEntries 会给全院角色自动并入门户子菜单，无需逐角色授。
-- 影响：sys_menu 改 2 行 + 增 2 行；sys_role_menu 删 role 44 约 11 行、删 role 9 3 行；按 NOT EXISTS 补授 23 行（幂等）。

-- 1) 2109/2110 原地改为字典码（menu_key 不动，避免连带断引用）
UPDATE sys_menu SET permission = 'patient:tag:dict:add', update_by = 'sql546', update_time = NOW()
WHERE id = 2109;

UPDATE sys_menu SET permission = 'patient:tag:dict:delete', update_by = 'sql546', update_time = NOW()
WHERE id = 2110;

-- 2) 新增打标按钮（menu_type=3 按钮，挂 205 急诊分诊工作台）
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
SELECT 5450000000000000101, '患者标签-打标', 205, 5, 3, NULL, NULL, 'opd.emergency:tagMarkAdd', NULL, 'patient:tag:mark:add',
       0, 1, 1, 0, 1, 'sql546', NOW(), 'sql546', NOW(), 0, '给患者挂标签（分诊台/急诊医生站内联）', 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 5450000000000000101 OR permission = 'patient:tag:mark:add');

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
SELECT 5450000000000000102, '患者标签-移除标记', 205, 6, 3, NULL, NULL, 'opd.emergency:tagMarkDelete', NULL, 'patient:tag:mark:delete',
       0, 1, 1, 0, 1, 'sql546', NOW(), 'sql546', NOW(), 0, '摘掉患者身上的标签（分诊台/急诊医生站内联）', 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 5450000000000000102 OR permission = 'patient:tag:mark:delete');

-- 3) 角色收回
--    role 44 急诊分诊护士：整个患者中心 + 排班值守中心空目录 + 机器人派单
DELETE FROM sys_role_menu
WHERE role_id = 44
  AND menu_id IN (700, 701, 703, 704, 705, 2109, 2110, 2111, 2112, 2945, 4210000000000000102);

--    role 9 门诊分诊护士：收回标签字典维护（打标码第 4 步照授）
DELETE FROM sys_role_menu
WHERE role_id = 9
  AND menu_id IN (704, 2109, 2110);

-- 4) 角色补授（幂等；id 用 92230000000005460xx 专属段）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT g.id, g.role_id, g.menu_id, 'sql546', NOW(), 'sql546', NOW(), 0, 0
FROM (
  -- 标签字典维护：系统管理员(1) 补齐按钮，门诊办(25)/医务科(26) 授患者中心目录 + 标签页 + 两按钮
  SELECT 9223000000000546001 AS id, 1 AS role_id, 704 AS menu_id UNION ALL
  SELECT 9223000000000546002, 1, 2109 UNION ALL
  SELECT 9223000000000546003, 1, 2110 UNION ALL
  SELECT 9223000000000546004, 25, 700 UNION ALL
  SELECT 9223000000000546005, 25, 704 UNION ALL
  SELECT 9223000000000546006, 25, 2109 UNION ALL
  SELECT 9223000000000546007, 25, 2110 UNION ALL
  SELECT 9223000000000546008, 26, 700 UNION ALL
  SELECT 9223000000000546009, 26, 704 UNION ALL
  SELECT 9223000000000546010, 26, 2109 UNION ALL
  SELECT 9223000000000546011, 26, 2110 UNION ALL
  -- 给患者打标：1/2/3/8/9/44 各两枚
  SELECT 9223000000000546012, 1, 5450000000000000101 UNION ALL
  SELECT 9223000000000546013, 1, 5450000000000000102 UNION ALL
  SELECT 9223000000000546014, 2, 5450000000000000101 UNION ALL
  SELECT 9223000000000546015, 2, 5450000000000000102 UNION ALL
  SELECT 9223000000000546016, 3, 5450000000000000101 UNION ALL
  SELECT 9223000000000546017, 3, 5450000000000000102 UNION ALL
  SELECT 9223000000000546018, 8, 5450000000000000101 UNION ALL
  SELECT 9223000000000546019, 8, 5450000000000000102 UNION ALL
  SELECT 9223000000000546020, 9, 5450000000000000101 UNION ALL
  SELECT 9223000000000546021, 9, 5450000000000000102 UNION ALL
  SELECT 9223000000000546022, 44, 5450000000000000101 UNION ALL
  SELECT 9223000000000546023, 44, 5450000000000000102
) g
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = g.role_id AND rm.menu_id = g.menu_id);

-- 回查
-- SELECT id, menu_name, parent_id, permission FROM sys_menu WHERE id IN (2109, 2110, 5450000000000000101, 5450000000000000102);
-- SELECT role_id, menu_id FROM sys_role_menu WHERE role_id = 44 ORDER BY menu_id;
-- SELECT role_id, menu_id FROM sys_role_menu WHERE menu_id IN (704, 2109, 2110, 5450000000000000101, 5450000000000000102) ORDER BY menu_id, role_id;