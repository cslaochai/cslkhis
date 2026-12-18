-- 581-门诊分诊与护理管理岗补齐.sql
-- 背景：分诊护士 1 人/科 排不了 A/P 两班；急诊三科无护士长、无科室排班员；
--       4 个科室挂着 2 名护士长（排班员岗位又被追挂了一条护士长）；前台导诊全院仅 1 人。
-- 口径：① 门诊科室（急诊/ICU/体检除外）门诊分诊护士补到 2 人，新增 41 个账号，主岗即分诊；
--       ② 前台导诊 1→4；③ 急诊三科由资深急诊护士兼护士长，并兼科室排班员；
--       ④ 重症/肿瘤内/肿瘤外/安宁疗护各补 1 名科室排班员（本科护士长兼）；
--       ⑤ 免去 4 个科室重复的护士长岗，保留其科室排班员岗。
-- 幂等：新增段按 id 判重（NOT EXISTS），可重复执行。

SET NAMES utf8mb4;

-- ① 新增员工（分诊 41 + 导诊 3）
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096001, 'E99400001', '王佳怡', 2, 2, '1991-02-02', '2019-07-01', '430104199102021011', '13977000001', 'wangjiayi@cslk-his.local', 19580003, '呼吸内科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·呼吸内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096001);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095001, 'wangjiayi', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '王佳怡', 8999000000000096001, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·呼吸内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095001);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200001, 8999000000000096001, 9, 19580003, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200001);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096002, 'E99400002', '李思雨', 2, 2, '1992-03-03', '2020-07-01', '430104199203031022', '13977000002', 'lisiyu@cslk-his.local', 19580004, '消化内科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·消化内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096002);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095002, 'lisiyu', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '李思雨', 8999000000000096002, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·消化内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095002);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200002, 8999000000000096002, 9, 19580004, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200002);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096003, 'E99400003', '张雅静', 2, 2, '1993-04-04', '2021-07-01', '430104199304041033', '13977000003', 'zhangyajing@cslk-his.local', 19580006, '神经内科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·神经内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096003);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095003, 'zhangyajing', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '张雅静', 8999000000000096003, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·神经内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095003);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200003, 8999000000000096003, 9, 19580006, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200003);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096004, 'E99400004', '刘梦瑶', 2, 2, '1994-05-05', '2022-07-01', '430104199405051044', '13977000004', 'liumengyao@cslk-his.local', 19580007, '内分泌科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·内分泌科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096004);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095004, 'liumengyao', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '刘梦瑶', 8999000000000096004, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·内分泌科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095004);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200004, 8999000000000096004, 9, 19580007, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200004);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096005, 'E99400005', '陈诗涵', 2, 2, '1995-06-06', '2023-07-01', '430104199506061055', '13977000005', 'chenshihan@cslk-his.local', 19580008, '肾内科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·肾内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096005);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095005, 'chenshihan', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '陈诗涵', 8999000000000096005, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·肾内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095005);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200005, 8999000000000096005, 9, 19580008, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200005);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096006, 'E99400006', '杨雨欣', 2, 2, '1996-07-07', '2018-07-01', '430104199607071066', '13977000006', 'yangyuxin@cslk-his.local', 19580009, '血液内科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·血液内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096006);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095006, 'yangyuxin', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '杨雨欣', 8999000000000096006, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·血液内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095006);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200006, 8999000000000096006, 9, 19580009, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200006);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096007, 'E99400007', '黄丽娜', 2, 2, '1997-08-08', '2019-07-01', '430104199708081077', '13977000007', 'huanglina@cslk-his.local', 19580010, '风湿免疫科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·风湿免疫科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096007);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095007, 'huanglina', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '黄丽娜', 8999000000000096007, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·风湿免疫科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095007);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200007, 8999000000000096007, 9, 19580010, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200007);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096008, 'E99400008', '赵雪梅', 2, 2, '1990-09-09', '2020-07-01', '430104199009091088', '13977000008', 'zhaoxuemei@cslk-his.local', 19580011, '老年病科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·老年病科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096008);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095008, 'zhaoxuemei', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '赵雪梅', 8999000000000096008, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·老年病科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095008);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200008, 8999000000000096008, 9, 19580011, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200008);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096009, 'E99400009', '吴春燕', 2, 2, '1991-10-10', '2021-07-01', '430104199110101099', '13977000009', 'wuchunyan@cslk-his.local', 19580013, '普通外科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·普通外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096009);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095009, 'wuchunyan', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '吴春燕', 8999000000000096009, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·普通外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095009);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200009, 8999000000000096009, 9, 19580013, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200009);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096010, 'E99400010', '周文静', 2, 2, '1992-11-11', '2022-07-01', '43010419921111110X', '13977000010', 'zhouwenjing@cslk-his.local', 19580014, '骨科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·骨科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096010);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095010, 'zhouwenjing', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '周文静', 8999000000000096010, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·骨科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095010);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200010, 8999000000000096010, 9, 19580014, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200010);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096011, 'E99400011', '徐慧敏', 2, 2, '1993-12-12', '2023-07-01', '430104199312121110', '13977000011', 'xuhuimin@cslk-his.local', 19580015, '神经外科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·神经外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096011);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095011, 'xuhuimin', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '徐慧敏', 8999000000000096011, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·神经外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095011);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200011, 8999000000000096011, 9, 19580015, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200011);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096012, 'E99400012', '孙丹丹', 2, 2, '1994-01-13', '2018-07-01', '430104199401131121', '13977000012', 'sundandan@cslk-his.local', 19580016, '心胸外科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·心胸外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096012);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095012, 'sundandan', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '孙丹丹', 8999000000000096012, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·心胸外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095012);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200012, 8999000000000096012, 9, 19580016, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200012);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096013, 'E99400013', '马婷婷', 2, 2, '1995-02-14', '2019-07-01', '430104199502141132', '13977000013', 'matingting@cslk-his.local', 19580017, '泌尿外科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·泌尿外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096013);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095013, 'matingting', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '马婷婷', 8999000000000096013, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·泌尿外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095013);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200013, 8999000000000096013, 9, 19580017, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200013);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096014, 'E99400014', '朱露露', 2, 2, '1996-03-15', '2020-07-01', '430104199603151143', '13977000014', 'zhululu@cslk-his.local', 19580018, '烧伤整形外科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·烧伤整形外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096014);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095014, 'zhululu', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '朱露露', 8999000000000096014, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·烧伤整形外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095014);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200014, 8999000000000096014, 9, 19580018, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200014);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096015, 'E99400015', '胡萍萍', 2, 2, '1997-04-16', '2021-07-01', '430104199704161154', '13977000015', 'hupingping@cslk-his.local', 19580019, '血管外科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·血管外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096015);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095015, 'hupingping', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '胡萍萍', 8999000000000096015, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·血管外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095015);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200015, 8999000000000096015, 9, 19580019, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200015);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096016, 'E99400016', '郭晓芳', 2, 2, '1990-05-17', '2022-07-01', '430104199005171165', '13977000016', 'guoxiaofang@cslk-his.local', 19580020, '肝胆外科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·肝胆外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096016);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095016, 'guoxiaofang', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '郭晓芳', 8999000000000096016, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·肝胆外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095016);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200016, 8999000000000096016, 9, 19580020, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200016);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096017, 'E99400017', '何秀英', 2, 2, '1991-06-18', '2023-07-01', '430104199106181176', '13977000017', 'hexiuying@cslk-his.local', 19580022, '妇科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·妇科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096017);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095017, 'hexiuying', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '何秀英', 8999000000000096017, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·妇科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095017);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200017, 8999000000000096017, 9, 19580022, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200017);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096018, 'E99400018', '高桂英', 2, 2, '1992-07-19', '2018-07-01', '430104199207191187', '13977000018', 'gaoguiying@cslk-his.local', 19580023, '产科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·产科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096018);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095018, 'gaoguiying', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '高桂英', 8999000000000096018, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·产科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095018);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200018, 8999000000000096018, 9, 19580023, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200018);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096019, 'E99400019', '林玉兰', 2, 2, '1993-08-20', '2019-07-01', '430104199308201198', '13977000019', 'linyulan@cslk-his.local', 19580024, '生殖医学中心', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·生殖医学中心门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096019);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095019, 'linyulan', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '林玉兰', 8999000000000096019, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·生殖医学中心门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095019);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200019, 8999000000000096019, 9, 19580024, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200019);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096020, 'E99400020', '罗红梅', 2, 2, '1994-09-21', '2020-07-01', '430104199409211209', '13977000020', 'luohongmei@cslk-his.local', 19580026, '小儿内科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·小儿内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096020);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095020, 'luohongmei', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '罗红梅', 8999000000000096020, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·小儿内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095020);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200020, 8999000000000096020, 9, 19580026, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200020);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096021, 'E99400021', '郑冬梅', 2, 2, '1995-10-22', '2021-07-01', '43010419951022121X', '13977000021', 'zhengdongmei@cslk-his.local', 19580027, '小儿外科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·小儿外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096021);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095021, 'zhengdongmei', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '郑冬梅', 8999000000000096021, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·小儿外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095021);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200021, 8999000000000096021, 9, 19580027, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200021);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096022, 'E99400022', '梁小丽', 2, 2, '1996-11-23', '2022-07-01', '430104199611231220', '13977000022', 'liangxiaoli@cslk-his.local', 19580028, '新生儿科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·新生儿科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096022);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095022, 'liangxiaoli', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '梁小丽', 8999000000000096022, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·新生儿科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095022);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200022, 8999000000000096022, 9, 19580028, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200022);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096023, 'E99400023', '谢亚楠', 2, 2, '1997-12-24', '2023-07-01', '430104199712241231', '13977000023', 'xieyanan@cslk-his.local', 19580030, '眼科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·眼科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096023);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095023, 'xieyanan', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '谢亚楠', 8999000000000096023, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·眼科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095023);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200023, 8999000000000096023, 9, 19580030, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200023);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096024, 'E99400024', '宋静怡', 2, 2, '1990-01-25', '2018-07-01', '430104199001251242', '13977000024', 'songjingyi@cslk-his.local', 19580031, '耳鼻喉科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·耳鼻喉科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096024);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095024, 'songjingyi', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '宋静怡', 8999000000000096024, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·耳鼻喉科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095024);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200024, 8999000000000096024, 9, 19580031, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200024);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096025, 'E99400025', '唐可欣', 2, 2, '1991-02-26', '2019-07-01', '430104199102261253', '13977000025', 'tangkexin@cslk-his.local', 19580032, '口腔科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·口腔科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096025);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095025, 'tangkexin', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '唐可欣', 8999000000000096025, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·口腔科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095025);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200025, 8999000000000096025, 9, 19580032, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200025);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096026, 'E99400026', '许欣然', 2, 2, '1992-03-27', '2020-07-01', '430104199203271264', '13977000026', 'xuxinran@cslk-his.local', 19580033, '皮肤科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·皮肤科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096026);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095026, 'xuxinran', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '许欣然', 8999000000000096026, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·皮肤科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095026);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200026, 8999000000000096026, 9, 19580033, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200026);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096027, 'E99400027', '韩雨桐', 2, 2, '1993-04-01', '2021-07-01', '430104199304011275', '13977000027', 'hanyutong@cslk-his.local', 19580053, '中医内科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·中医内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096027);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095027, 'hanyutong', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '韩雨桐', 8999000000000096027, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·中医内科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095027);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200027, 8999000000000096027, 9, 19580053, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200027);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096028, 'E99400028', '冯若彤', 2, 2, '1994-05-02', '2022-07-01', '430104199405021286', '13977000028', 'fengruotong@cslk-his.local', 19580054, '中医骨伤科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·中医骨伤科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096028);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095028, 'fengruotong', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '冯若彤', 8999000000000096028, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·中医骨伤科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095028);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200028, 8999000000000096028, 9, 19580054, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200028);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096029, 'E99400029', '邓心怡', 2, 2, '1995-06-03', '2023-07-01', '430104199506031297', '13977000029', 'dengxinyi@cslk-his.local', 19580055, '针灸推拿科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·针灸推拿科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096029);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095029, 'dengxinyi', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '邓心怡', 8999000000000096029, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·针灸推拿科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095029);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200029, 8999000000000096029, 9, 19580055, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200029);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096030, 'E99400030', '曹梦琪', 2, 2, '1996-07-04', '2018-07-01', '430104199607041308', '13977000030', 'caomengqi@cslk-his.local', 19580056, '中医妇科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·中医妇科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096030);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095030, 'caomengqi', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '曹梦琪', 8999000000000096030, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·中医妇科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095030);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200030, 8999000000000096030, 9, 19580056, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200030);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096031, 'E99400031', '彭思琪', 2, 2, '1997-08-05', '2019-07-01', '430104199708051319', '13977000031', 'pengsiqi@cslk-his.local', 19580057, '中医儿科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·中医儿科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096031);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095031, 'pengsiqi', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '彭思琪', 8999000000000096031, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·中医儿科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095031);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200031, 8999000000000096031, 9, 19580057, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200031);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096032, 'E99400032', '曾佳琪', 2, 2, '1990-09-06', '2020-07-01', '43010419900906132X', '13977000032', 'zengjiaqi@cslk-his.local', 19580064, '精神科门诊', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·精神科门诊门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096032);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095032, 'zengjiaqi', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '曾佳琪', 8999000000000096032, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·精神科门诊门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095032);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200032, 8999000000000096032, 9, 19580064, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200032);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096033, 'E99400033', '肖雅琪', 2, 2, '1991-10-07', '2021-07-01', '430104199110071330', '13977000033', 'xiaoyaqi@cslk-his.local', 19580065, '临床心理科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·临床心理科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096033);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095033, 'xiaoyaqi', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '肖雅琪', 8999000000000096033, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·临床心理科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095033);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200033, 8999000000000096033, 9, 19580065, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200033);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096034, 'E99400034', '田梓萱', 2, 2, '1992-11-08', '2022-07-01', '430104199211081341', '13977000034', 'tianzixuan@cslk-his.local', 19580066, '睡眠医学中心', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·睡眠医学中心门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096034);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095034, 'tianzixuan', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '田梓萱', 8999000000000096034, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·睡眠医学中心门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095034);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200034, 8999000000000096034, 9, 19580066, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200034);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096035, 'E99400035', '董一诺', 2, 2, '1993-12-09', '2023-07-01', '430104199312091352', '13977000035', 'dongyinuo@cslk-his.local', 19580070, '肝病科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·肝病科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096035);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095035, 'dongyinuo', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '董一诺', 8999000000000096035, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·肝病科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095035);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200035, 8999000000000096035, 9, 19580070, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200035);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096036, 'E99400036', '袁语嫣', 2, 2, '1994-01-10', '2018-07-01', '430104199401101363', '13977000036', 'yuanyuyan@cslk-his.local', 19580086, '全科医学科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·全科医学科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096036);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095036, 'yuanyuyan', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '袁语嫣', 8999000000000096036, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·全科医学科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095036);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200036, 8999000000000096036, 9, 19580086, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200036);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096037, 'E99400037', '潘萌萌', 2, 2, '1995-02-11', '2019-07-01', '430104199502111374', '13977000037', 'panmengmeng@cslk-his.local', 19580087, '甲乳外科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·甲乳外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096037);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095037, 'panmengmeng', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '潘萌萌', 8999000000000096037, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·甲乳外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095037);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200037, 8999000000000096037, 9, 19580087, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200037);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096038, 'E99400038', '于悦悦', 2, 2, '1996-03-12', '2020-07-01', '430104199603121385', '13977000038', 'yuyueyue@cslk-his.local', 19580088, '肛肠外科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·肛肠外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096038);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095038, 'yuyueyue', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '于悦悦', 8999000000000096038, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·肛肠外科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095038);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200038, 8999000000000096038, 9, 19580088, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200038);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096039, 'E99400039', '蒋欣欣', 2, 2, '1997-04-13', '2021-07-01', '430104199704131396', '13977000039', 'jiangxinxin@cslk-his.local', 19580089, '产前诊断中心', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·产前诊断中心门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096039);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095039, 'jiangxinxin', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '蒋欣欣', 8999000000000096039, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·产前诊断中心门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095039);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200039, 8999000000000096039, 9, 19580089, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200039);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096040, 'E99400040', '蔡雨婷', 2, 2, '1990-05-14', '2022-07-01', '430104199005141407', '13977000040', 'caiyuting@cslk-his.local', 19580090, '儿童保健科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·儿童保健科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096040);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095040, 'caiyuting', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '蔡雨婷', 8999000000000096040, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·儿童保健科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095040);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200040, 8999000000000096040, 9, 19580090, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200040);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096041, 'E99400041', '余佳慧', 2, 2, '1991-06-15', '2023-07-01', '430104199106151418', '13977000041', 'yujiahui@cslk-his.local', 19580091, '医疗美容科', '203', '门诊分诊、预检分级', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·医疗美容科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096041);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095041, 'yujiahui', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '余佳慧', 8999000000000096041, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·医疗美容科门诊分诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095041);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200041, 8999000000000096041, 9, 19580091, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200041);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096042, 'E99400042', '杜晓燕', 2, 2, '1992-07-16', '2018-07-01', '430104199207161429', '13977000042', 'duxiaoyan@cslk-his.local', 19580096, '门诊部', '203', '就诊引导、导诊咨询', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·前台导诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096042);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095042, 'duxiaoyan', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '杜晓燕', 8999000000000096042, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·前台导诊（第2人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095042);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200042, 8999000000000096042, 7, 19580096, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200042);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096043, 'E99400043', '叶青', 2, 2, '1993-08-17', '2019-07-01', '43010419930817143X', '13977000043', 'yeqing@cslk-his.local', 19580096, '门诊部', '203', '就诊引导、导诊咨询', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·前台导诊（第3人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096043);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095043, 'yeqing', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '叶青', 8999000000000096043, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·前台导诊（第3人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095043);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200043, 8999000000000096043, 7, 19580096, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200043);

INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email, dept_id, dept_name, title, specialty, education, status, employment_status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000096044, 'E99400044', '汪玲', 2, 2, '1994-09-18', '2020-07-01', '430104199409181440', '13977000044', 'wangling@cslk-his.local', 19580096, '门诊部', '203', '就诊引导、导诊咨询', '3', 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·前台导诊（第4人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee x WHERE x.id = 8999000000000096044);
INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status, create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 8999000000000095044, 'wangling', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '汪玲', 8999000000000096044, 1, 1, 'sql581', NOW(), 'sql581', NOW(), 0, '仿真造数·前台导诊（第4人）', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user x WHERE x.id = 8999000000000095044);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200044, 8999000000000096044, 7, 19580096, 1, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.id = 8999000000000200044);

-- ② 急诊三科护士长（兼岗，保留原住院护士主岗）
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200901, 8999000000000095362, 10, 19580048, 0, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.employee_id=8999000000000095362 AND x.role_id=10 AND x.dept_id=19580048);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200902, 8999000000000095356, 10, 19580049, 0, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.employee_id=8999000000000095356 AND x.role_id=10 AND x.dept_id=19580049);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200903, 8999000000000095535, 10, 19580051, 0, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.employee_id=8999000000000095535 AND x.role_id=10 AND x.dept_id=19580051);

-- ③ 科室排班员补 7 科（本科护士长/急诊护士长兼岗）
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200951, 8999000000000095362, 28, 19580048, 0, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.employee_id=8999000000000095362 AND x.role_id=28 AND x.dept_id=19580048);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200952, 8999000000000095356, 28, 19580049, 0, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.employee_id=8999000000000095356 AND x.role_id=28 AND x.dept_id=19580049);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200953, 8999000000000095535, 28, 19580051, 0, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.employee_id=8999000000000095535 AND x.role_id=28 AND x.dept_id=19580051);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200954, 897001411, 28, 19580050, 0, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.employee_id=897001411 AND x.role_id=28 AND x.dept_id=19580050);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200955, 897001271, 28, 19580059, 0, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.employee_id=897001271 AND x.role_id=28 AND x.dept_id=19580059);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200956, 897001278, 28, 19580060, 0, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.employee_id=897001278 AND x.role_id=28 AND x.dept_id=19580060);
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000200957, 897001285, 28, 19580062, 0, '2026-12-18', 'sql581', NOW(), 'sql581', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post x WHERE x.employee_id=897001285 AND x.role_id=28 AND x.dept_id=19580062);

-- ④ 免去 4 个科室重复的护士长岗（人还在，科室排班员岗保留）
DELETE FROM sys_employee_post WHERE id IN (897002005, 897002019, 897002012, 897002082);

-- ⑤ 心内同时挂着王永邦（主）与邱立峰（兼）两名科室排班员，只保留主岗那一人
DELETE FROM sys_employee_post WHERE id = 9210000000000001271;

-- 回查
SELECT d.dept_name, COUNT(DISTINCT CASE WHEN r.role_code='10020' THEN p.employee_id END) 分诊,
       COUNT(DISTINCT CASE WHEN r.role_code='10021' THEN p.employee_id END) 护士长,
       COUNT(DISTINCT CASE WHEN r.role_code='10038' THEN p.employee_id END) 排班员
FROM sys_department d LEFT JOIN sys_employee_post p ON p.dept_id=d.id LEFT JOIN sys_role r ON r.id=p.role_id
WHERE FIND_IN_SET('1', d.dept_type) AND d.node_type=2 GROUP BY d.id, d.dept_name ORDER BY d.dept_name;
