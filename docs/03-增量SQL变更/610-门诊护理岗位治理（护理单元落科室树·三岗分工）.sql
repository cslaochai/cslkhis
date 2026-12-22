-- 610-门诊护理岗位治理（护理单元落科室树·分诊/输液/治疗三岗分工）
--
-- 背景：589 把 46 门诊输液护士 / 47 门诊治疗室护士 并进了 9 门诊护士，菜单取三者并集。
--       结果：门诊护士既拿到输液站/治疗室，也拿到护理排班(331)与全院患者管理(701)；
--       16 名门诊部护士在员工档案上归属「门诊部」这个行政节点，看不到执业护理单元。
--       国家卫健委《关于进一步加强医疗机构护理工作的通知》要求护理「从身份管理转为岗位管理、
--       在各护理单元内细化护士岗位」；三甲实践（北京朝阳医院门诊办下设含输液室/注射室的日间门诊、
--       北京儿童医院护理垂直管理下设独立输液室、某院门诊输液室 10 人 8 班次独立编制）都是
--       「独立护理单元 + 按岗分工」；护理排班权限一律「护士长排班、护理部审核、护士只查本人」。
--
-- 本脚本做四件事：
--   ① 门诊部下建「门诊输液室」「门诊治疗室」两个护理单元（科室树节点，非诊疗科室，不收治/不出诊/不挂号）
--   ② 重建 46 门诊输液护士(10056) / 47 门诊治疗室护士(10057)；9 收窄回「门诊分诊护士」
--   ③ 16 人按原补编来源改挂护理单元与岗位；员工主档科室同步
--   ④ 撤 9 的越权菜单（输液站/治疗室/护理排班/排班值守中心/患者管理）；三岗统一新增「我的排班」只读
--
-- 幂等：全部 WHERE NOT EXISTS / 带原值条件，重放不产生增量；不使用软删（uk 键不含 del_flag）
--
-- 影响：sys_department +2、sys_role +2、sys_employee_post 改 16 行、sys_employee 改 16 行、
--       sys_menu +1、sys_role_menu 增约 36 行删 11 行。执行后清权限缓存 his:perm:role:*（或等 TTL）。

START TRANSACTION;

-- ① 科室树：门诊部(19580096)下设两个护理单元
--    node_type=2（科室节点，保证科室树/排班单元候选可见）
--    dept_type=5（其他：非门诊/住院/医技/急诊/药房，不会被挂号、收治、开单科室下拉选中）
INSERT INTO sys_department
  (id, dept_code, dept_name, display_name, dept_type, subject_code, node_type, parent_id, belong_dept_id,
   sort_order, location, dept_desc, is_open, status, create_by, create_time, update_by, update_time,
   del_flag, remark, create_by_id, update_by_id)
SELECT 19580114, '1000141201', '门诊输液室', '门诊输液室', '5', NULL, '2', 19580096, NULL,
       1, '门诊楼2楼东区', '门诊静脉输液与皮试执行单元', 1, 1, 'sql610', NOW(), 'sql610', NOW(),
       0, '护理单元：门诊部下设，护士编制在本单元；不挂号、不收治。排班单元类型取「门诊科室」', 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_department WHERE id = 19580114 OR dept_code = '1000141201');

INSERT INTO sys_department
  (id, dept_code, dept_name, display_name, dept_type, subject_code, node_type, parent_id, belong_dept_id,
   sort_order, location, dept_desc, is_open, status, create_by, create_time, update_by, update_time,
   del_flag, remark, create_by_id, update_by_id)
SELECT 19580115, '1000141202', '门诊治疗室', '门诊治疗室', '5', NULL, '2', 19580096, NULL,
       2, '门诊楼2楼西区', '门诊处置、换药、注射与疗程治疗执行单元', 1, 1, 'sql610', NOW(), 'sql610', NOW(),
       0, '护理单元：门诊部下设，护士编制在本单元；不挂号、不收治。排班单元类型取「门诊科室」', 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_department WHERE id = 19580115 OR dept_code = '1000141202');

-- ② 角色：重建 46/47（589 已物理删），9 收窄为门诊分诊护士
INSERT INTO sys_role
  (id, role_code, role_name, role_type, staff_type, data_scope, sort_order, status, sign_required,
   create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 46, '10056', '门诊输液护士', 1, 2, 3, 46, 1, 0,
       'sql610', NOW(), 'sql610', NOW(), 0,
       '门诊输液岗：门诊输液站收单签到、分座、皮试、输注、巡视、结束与输液费核对。处方与开单归医生，本岗只执行；护理单元为门诊部下「门诊输液室」，护理专业上受护理部垂直管理。',
       1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE id = 46 OR role_code = '10056');

INSERT INTO sys_role
  (id, role_code, role_name, role_type, staff_type, data_scope, sort_order, status, sign_required,
   create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 47, '10057', '门诊治疗室护士', 1, 2, 3, 47, 1, 0,
       'sql610', NOW(), 'sql610', NOW(), 0,
       '门诊治疗室岗：处置单登记代录、疗程排期、今日治疗台打卡执行、换药与注射。开单归医生，本岗只执行；护理单元为门诊部下「门诊治疗室」，护理专业上受护理部垂直管理。',
       1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE id = 47 OR role_code = '10057');

UPDATE sys_role
   SET role_name = '门诊分诊护士',
       remark = '门诊预检分诊岗：分诊工作站（报到/叫号改派/加号）、门诊日志、候诊屏；按所在临床科室收口。门诊输液归门诊输液护士(46)，门诊治疗室归门诊治疗室护士(47)，急诊预检归急诊分诊护士(44)。',
       update_by = 'sql610', update_time = NOW()
 WHERE id = 9 AND role_code = '10020';

-- ③ 16 人按原补编来源改挂（remark 是 552/556 铺底时的唯一来源标记）
--    输液室 8 人 = 门诊输液站补编 6 + 一人一岗输液专职 2
UPDATE sys_employee_post p
  JOIN sys_employee e ON e.id = p.employee_id
   SET p.dept_id = 19580114, p.role_id = 46, p.update_by = 'sql610', p.update_time = NOW()
 WHERE p.role_id = 9 AND p.dept_id = 19580096
   AND (e.remark LIKE '门诊输液站补编%' OR e.remark LIKE '一人一岗改造：门诊部门诊输液护士专职%');

--    治疗室 8 人 = 门诊治疗室补编
UPDATE sys_employee_post p
  JOIN sys_employee e ON e.id = p.employee_id
   SET p.dept_id = 19580115, p.role_id = 47, p.update_by = 'sql610', p.update_time = NOW()
 WHERE p.role_id = 9 AND p.dept_id = 19580096
   AND e.remark LIKE '门诊治疗室补编%';

-- 员工主档科室同步（员工档案「所属科室」列读的是 sys_employee.dept_id/dept_name）
UPDATE sys_employee
   SET dept_id = 19580114, dept_name = '门诊输液室', update_by = 'sql610', update_time = NOW()
 WHERE id IN (SELECT employee_id FROM sys_employee_post WHERE role_id = 46 AND dept_id = 19580114);

UPDATE sys_employee
   SET dept_id = 19580115, dept_name = '门诊治疗室', update_by = 'sql610', update_time = NOW()
 WHERE id IN (SELECT employee_id FROM sys_employee_post WHERE role_id = 47 AND dept_id = 19580115);

-- ④ 菜单
-- ④-1 「我的排班」：三岗共用，只读本人班次；排班管理仍归护士长/护理部
INSERT INTO sys_menu
  (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
   is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
   del_flag, remark, create_by_id, update_by_id)
SELECT 9210000000000015001, '我的排班', 100, 5, 2, '/my-schedule', 'nurse/MyScheduleView',
       'nursing.schedule:self', 'Calendar', 'nursing:schedule:self',
       0, 0, 0, 1, 1, 'sql610', NOW(), 'sql610', NOW(),
       0, '护士本人班次只读（按登录人过滤，不能排他人的班）', 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 9210000000000015001 OR path = '/my-schedule');

-- ④-2 门诊分诊护士(9) 撤越权菜单：
--      206/2012/2013/2014 门诊治疗室、2180/2181/2182 门诊输液站（归 47/46）
--      331 护理排班 + 2945 排班值守中心（护士只查本人，管理归护士长/护理部）
--      700/701 患者中心/患者管理（全院台账，护士按护理单元收口，不再给检索浏览入口）
DELETE FROM sys_role_menu WHERE role_id = 9 AND menu_id IN (206, 2012, 2013, 2014, 2180, 2181, 2182, 331, 2945, 700, 701);

-- ④-3 门诊输液护士(46) 菜单：门户/工作台/消息/待办 + 门急诊目录 + 输液站 + 我的排班
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000006200005 + n.i, 46, n.menu_id, 'sql610', NOW(), 'sql610', NOW(), 1, 1
  FROM (SELECT 0 AS i, 100 AS menu_id
        UNION ALL SELECT 1, 101
        UNION ALL SELECT 2, 102
        UNION ALL SELECT 3, 29654
        UNION ALL SELECT 4, 29642
        UNION ALL SELECT 5, 2001
        UNION ALL SELECT 6, 200
        UNION ALL SELECT 7, 2180
        UNION ALL SELECT 8, 2181
        UNION ALL SELECT 9, 2182
        UNION ALL SELECT 10, 9210000000000015001) n
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 46 AND rm.menu_id = n.menu_id);

-- ④-4 门诊治疗室护士(47) 菜单：门户/工作台/消息/待办 + 门急诊目录 + 治疗室 + 我的排班
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000006200100 + n.i, 47, n.menu_id, 'sql610', NOW(), 'sql610', NOW(), 1, 1
  FROM (SELECT 0 AS i, 100 AS menu_id
        UNION ALL SELECT 1, 101
        UNION ALL SELECT 2, 102
        UNION ALL SELECT 3, 29654
        UNION ALL SELECT 4, 29642
        UNION ALL SELECT 5, 2001
        UNION ALL SELECT 6, 200
        UNION ALL SELECT 7, 206
        UNION ALL SELECT 8, 2012
        UNION ALL SELECT 9, 2013
        UNION ALL SELECT 10, 2014
        UNION ALL SELECT 11, 9210000000000015001) n
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 47 AND rm.menu_id = n.menu_id);

-- ④-5 门诊分诊护士(9) 补「我的排班」（撤掉 331 后的合法只读入口）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000006200200, 9, 9210000000000015001, 'sql610', NOW(), 'sql610', NOW(), 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 9 AND menu_id = 9210000000000015001);

COMMIT;

-- 回查
-- 1) 护理单元：期望 2 行，parent=19580096，dept_type=5
-- SELECT id,dept_code,dept_name,node_type,dept_type,parent_id FROM sys_department WHERE id IN (19580114,19580115);
-- 2) 岗位分布：期望 输液 8 @19580114/46、治疗 8 @19580115/47、门诊部 0
-- SELECT p.role_id,r.role_name,p.dept_id,d.dept_name,COUNT(*) n FROM sys_employee_post p
--   JOIN sys_role r ON r.id=p.role_id LEFT JOIN sys_department d ON d.id=p.dept_id
--  WHERE p.role_id IN (9,46,47) AND p.dept_id IN (19580096,19580114,19580115) GROUP BY 1,2,3,4;
-- 3) 员工主档：期望 16 人 dept_name 分别为 门诊输液室/门诊治疗室，无「门诊部」
-- SELECT dept_id,dept_name,COUNT(*) FROM sys_employee WHERE id IN
--   (SELECT employee_id FROM sys_employee_post WHERE role_id IN (46,47)) GROUP BY 1,2;
-- 4) 菜单：9 不再有 331/701/2945/2180/206；46 有 2180；47 有 206；三岗都有 /my-schedule
-- SELECT r.role_code,r.role_name,m.id,m.menu_name,m.path FROM sys_role_menu rm
--   JOIN sys_role r ON r.id=rm.role_id JOIN sys_menu m ON m.id=rm.menu_id
--  WHERE rm.role_id IN (9,46,47) ORDER BY r.role_code,m.parent_id,m.sort_order;
