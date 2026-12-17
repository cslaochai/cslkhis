-- 552-护士角色拆分：住院护士 / 门诊输液护士 / 门诊治疗室护士
-- 背景：原「护士」(role 3) 一个角色同时挂了住院与门诊两个护理工作站（206 门诊治疗室 + 2012~2014、
--       2180 门诊输液站 + 2181/2182），住院护士登录也会看到门诊菜单；同一名护士可能今天在病区、
--       明天去门诊(输液科)，若只靠一个角色无法隔离菜单。
-- 方案：角色(role 3) 改名「住院护士」并收回门诊菜单；新增「门诊输液护士」(46) 与「门诊治疗室护士」(47)，
--       各授门户待办 + 排班查看 + 对应门诊工作站；护士到门诊时在「岗位」里多挂一行 门诊部(19580096)
--       的对应角色岗位，顶栏切换岗位即可（sys_employee_post 角色×科室多行模型不变）。
-- 说明：role_code 10014 保持不变（权限缓存 his:perm:role:10014 等按 role_code 走，不改码值）。
-- 影响：sys_role 改 1 行、增 2 行；sys_role_menu 删 role 3 共 8 行，增 role 46 12 行、role 47 13 行。
-- 执行后需清权限缓存：his:perm:role:*（或等 TTL 10 分钟）。

START TRANSACTION;

-- 1) 原护士 → 住院护士
UPDATE sys_role
SET role_name = '住院护士',
    remark = '病区住院护理执行岗：负责医嘱执行、入出院转科办理、病情观察与护理记录、输血执行、VTE防控、膳食医嘱执行；按所在病区收口。门诊输液归门诊输液护士(46)、门诊治疗室归门诊治疗室护士(47)。',
    update_by = 'sql552',
    update_time = NOW()
WHERE id = 3;

-- 2) 住院护士收回门诊菜单（200 门急诊目录、206 门诊治疗室及按钮、2180 门诊输液站及按钮）
DELETE FROM sys_role_menu
WHERE role_id = 3
  AND menu_id IN (200, 206, 2012, 2013, 2014, 2180, 2181, 2182);

-- 3) 新增两个门诊护理角色（data_scope=3 按所在科室收口，staff_type=2 护理，sign_required=1 执行需签名）
INSERT INTO sys_role
  (id, role_code, role_name, role_type, staff_type, data_scope, sort_order, status, sign_required,
   create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
VALUES
  (46, '10056', '门诊输液护士', 1, 2, 3, 51, 1, 1,
   'sql552', NOW(), 'sql552', NOW(), 0,
   '门诊输液站护理执行岗：负责输液座位维护、入座/皮试/输注操作与巡视；按所在科室收口；不接触患者中心与住院业务。', 1, 1),
  (47, '10057', '门诊治疗室护士', 1, 2, 3, 52, 1, 1,
   'sql552', NOW(), 'sql552', NOW(), 0,
   '门诊治疗室护理执行岗：负责处置单登记代录、疗程排期与今日治疗台打卡执行、治疗项目维护；按所在科室收口；不接触患者中心与住院业务。', 1, 1)
ON DUPLICATE KEY UPDATE
  role_name = VALUES(role_name), remark = VALUES(remark), update_by = 'sql552', update_time = NOW();

-- 4) 角色菜单授权：门户共同项（100 门户、101 工作台、102 消息中心、29654 统一待办、2001 消息待办-修改、29642 工作流-待办处理）
--    + 2945 排班值守中心、331 护理排班（看本人排班，只读）
-- 门诊输液护士(46)：200 门（急）诊管理、2180 门诊输液站、2181 座位维护、2182 入座/皮试/输注操作
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES
  (9223000000000552001, 46, 100, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552002, 46, 101, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552003, 46, 102, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552004, 46, 29654, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552005, 46, 2001, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552006, 46, 29642, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552007, 46, 2945, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552008, 46, 331, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552009, 46, 200, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552010, 46, 2180, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552011, 46, 2181, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552012, 46, 2182, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
-- 门诊治疗室护士(47)：200 门（急）诊管理、206 门诊治疗室、2012 新增、2013 修改、2014 删除
  (9223000000000552013, 47, 100, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552014, 47, 101, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552015, 47, 102, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552016, 47, 29654, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552017, 47, 2001, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552018, 47, 29642, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552019, 47, 2945, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552020, 47, 331, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552021, 47, 200, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552022, 47, 206, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552023, 47, 2012, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552024, 47, 2013, 'sql552', NOW(), 'sql552', NOW(), 1, 1),
  (9223000000000552025, 47, 2014, 'sql552', NOW(), 'sql552', NOW(), 1, 1)
ON DUPLICATE KEY UPDATE update_by = 'sql552', update_time = NOW();

COMMIT;

-- 回查
-- SELECT id, role_code, role_name, data_scope, sort_order, sign_required FROM sys_role WHERE id IN (3, 46, 47);
-- SELECT rm.role_id, m.id, m.menu_name FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id WHERE rm.role_id IN (3, 46, 47) AND (m.parent_id = 200 OR m.id = 200) ORDER BY rm.role_id, m.id;
-- 期望：role 3 无 200/206/2180 及其按钮；role 46 只有 2180 一家；role 47 只有 206 一家