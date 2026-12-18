-- 1) 护士长(10/10021) 更名「病区护士长」：点明是病区一级（上是片区科护士长 30/10040，再上是护理部主任 29/10039）
--    只改 role_name/remark，role_code 10021 不动 —— 后端 InpatientOpsRoleConst / PatientTeamRoles 全按 code 判权
UPDATE sys_role SET role_name='病区护士长', remark='病区护理管理岗（病区护士长）：一个护理单元一名，负责本病区护理排班、护理质控、床位与危重患者管理、护理安全事件处置；业务上向片区科护士长(30)汇报。', update_by='sql589', update_time=NOW()
  WHERE id=10 AND role_code='10021';

-- 2) 门诊分诊护士(9/10020) 更名「门诊护士」，并入 46 门诊输液护士 / 47 门诊治疗室护士 的菜单并集
--    46 与 47 菜单 9 项重合、各只差 3~4 项，本就是同一批门诊护士在输液站/治疗室之间轮岗，拆两个角色是重复
UPDATE sys_role SET role_name='门诊护士', remark='门诊护理岗：门诊预检分诊（分诊工作站/叫号改派/门诊日志/患者检索建档）+ 门诊输液站（座位维护、入座/皮试/输注与巡视）+ 门诊治疗室（处置单登记代录、疗程排期、今日治疗台）；按所在科室收口。急诊预检归急诊分诊护士(44)。', update_by='sql589', update_time=NOW()
  WHERE id=9 AND role_code='10020';

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
  SELECT 9223000000000556003, 9, 206, 'sql589', NOW(), 'sql589', NOW() FROM DUAL
  WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=9 AND menu_id=206);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
  SELECT 9223000000000556004, 9, 331, 'sql589', NOW(), 'sql589', NOW() FROM DUAL
  WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=9 AND menu_id=331);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
  SELECT 9223000000000556005, 9, 2012, 'sql589', NOW(), 'sql589', NOW() FROM DUAL
  WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=9 AND menu_id=2012);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
  SELECT 9223000000000556006, 9, 2013, 'sql589', NOW(), 'sql589', NOW() FROM DUAL
  WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=9 AND menu_id=2013);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
  SELECT 9223000000000556007, 9, 2014, 'sql589', NOW(), 'sql589', NOW() FROM DUAL
  WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=9 AND menu_id=2014);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
  SELECT 9223000000000556008, 9, 2180, 'sql589', NOW(), 'sql589', NOW() FROM DUAL
  WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=9 AND menu_id=2180);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
  SELECT 9223000000000556009, 9, 2181, 'sql589', NOW(), 'sql589', NOW() FROM DUAL
  WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=9 AND menu_id=2181);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
  SELECT 9223000000000556010, 9, 2182, 'sql589', NOW(), 'sql589', NOW() FROM DUAL
  WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=9 AND menu_id=2182);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
  SELECT 9223000000000556011, 9, 2945, 'sql589', NOW(), 'sql589', NOW() FROM DUAL
  WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=9 AND menu_id=2945);

-- 3) 16 名门诊部护士的岗位改指门诊护士(9)，本职不改、只换角色
UPDATE sys_employee_post SET role_id=9, update_by='sql589', update_time=NOW()
  WHERE role_id IN (46,47);

-- 4) 删 46/47 的角色菜单与角色本身（配置数据，物理删；uk_role_code 不含 del_flag，软删会占码）
DELETE FROM sys_role_menu WHERE role_id IN (46,47);
DELETE FROM sys_role WHERE role_code IN ('10056','10057');
