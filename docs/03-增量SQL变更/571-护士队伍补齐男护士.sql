-- 571-护士队伍补齐男护士.sql
-- 背景：护理队伍 292 人仅 44 名男性（15%），其中 ICU、急诊内科、神经外科、康复医学科、精神科门诊、消毒供应中心
--       六类科室为 0 男护；这些科室搬抬、转运、约束、夜班强度都高，纯女护配置不符合三甲实际排班。
-- 口径：新增 23 名男护士，全部落在急危重症/手术室/骨科/精神科/康复/消毒供应/内科重症单元，
--       护理队伍男性占比 15% → 约 21%（67/315），不新增护士长等管理岗（管理岗走原岗晋升序列）。
-- 落库：sys_employee（员工）+ sys_employee_post（身份=岗位行，见 AGENTS §11）+ sys_user（登录账号）
--       + sys_employee_qualification（护士执业证，cert_type=3）。
-- id 段：员工 8999000000000095001–95023、账号 897003460–897003482、证件 2350000000000000901–0923、工号 E930009–E930031。
-- 幂等：每条均带 NOT EXISTS 守卫（emp_code / employee_id+dept+role / user_name / cert_no 判重）。
-- 验收：SELECT dept_name, SUM(gender=1) male, COUNT(*) FROM sys_employee
--        WHERE emp_type=2 AND del_flag=0 GROUP BY dept_name;

SET NAMES utf8mb4;

-- ---------- 陈子恒｜重症医学科(ICU)｜护士 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095001, 'E930009', '陈子恒', 2, 1, '1999-03-12', '2022-07-01', '430102199903125314', '15874152038', 'chenziheng@cslk-his.local',
  19580050, '重症医学科(ICU)', '105', '4', 0, 0.00, 1, 1, '男护士补充：重症医学科(ICU)（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930009');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095001, 8999000000000095001, 3, 19580050, 1, '2022-07-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095001 AND dept_id = 19580050 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003460, 'chenziheng', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '陈子恒', 8999000000000095001, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'chenziheng');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000901, 8999000000000095001, '3', '2023010253101', '1',
  DATE_ADD('2022-07-01', INTERVAL 1 YEAR), DATE_ADD('2022-07-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010253101');

-- ---------- 刘博文｜重症医学科(ICU)｜护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095002, 'E930010', '刘博文', 2, 1, '1994-09-05', '2017-07-10', '43010419940905332X', '13907318462', 'liubowen@cslk-his.local',
  19580050, '重症医学科(ICU)', '106', '3', 0, 0.00, 1, 1, '男护士补充：重症医学科(ICU)（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930010');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095002, 8999000000000095002, 3, 19580050, 1, '2017-07-10', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095002 AND dept_id = 19580050 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003461, 'liubowen', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '刘博文', 8999000000000095002, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'liubowen');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000902, 8999000000000095002, '3', '2023010433202', '1',
  DATE_ADD('2017-07-10', INTERVAL 1 YEAR), DATE_ADD('2017-07-10', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010433202');

-- ---------- 王浩宇｜重症医学科(ICU)｜护士 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095003, 'E930011', '王浩宇', 2, 1, '1998-11-21', '2021-07-15', '430111199811212150', '18670423519', 'wanghaoyu@cslk-his.local',
  19580050, '重症医学科(ICU)', '105', '4', 0, 0.00, 1, 1, '男护士补充：重症医学科(ICU)（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930011');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095003, 8999000000000095003, 3, 19580050, 1, '2021-07-15', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095003 AND dept_id = 19580050 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003462, 'wanghaoyu', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '王浩宇', 8999000000000095003, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'wanghaoyu');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000903, 8999000000000095003, '3', '2023011121503', '1',
  DATE_ADD('2021-07-15', INTERVAL 1 YEAR), DATE_ADD('2021-07-15', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023011121503');

-- ---------- 张启明｜急诊内科｜主管护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095004, 'E930012', '张启明', 2, 1, '1990-05-18', '2013-08-01', '430105199005181196', '13548720169', 'zhangqiming@cslk-his.local',
  19580048, '急诊内科', '203', '3', 0, 0.00, 1, 1, '男护士补充：急诊内科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930012');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095004, 8999000000000095004, 44, 19580048, 1, '2013-08-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095004 AND dept_id = 19580048 AND role_id = 44);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003463, 'zhangqiming', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '张启明', 8999000000000095004, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'zhangqiming');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000904, 8999000000000095004, '3', '2023010511904', '1',
  DATE_ADD('2013-08-01', INTERVAL 1 YEAR), DATE_ADD('2013-08-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010511904');

-- ---------- 李承霖｜急诊内科｜护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095005, 'E930013', '李承霖', 2, 1, '1993-02-14', '2016-07-01', '430103199302144372', '17673084125', 'lichenglin@cslk-his.local',
  19580048, '急诊内科', '106', '3', 0, 0.00, 1, 1, '男护士补充：急诊内科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930013');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095005, 8999000000000095005, 3, 19580048, 1, '2016-07-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095005 AND dept_id = 19580048 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003464, 'lichenglin', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '李承霖', 8999000000000095005, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'lichenglin');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000905, 8999000000000095005, '3', '2023010343705', '1',
  DATE_ADD('2016-07-01', INTERVAL 1 YEAR), DATE_ADD('2016-07-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010343705');

-- ---------- 周子昂｜急诊内科｜护士 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095006, 'E930014', '周子昂', 2, 1, '1997-06-30', '2020-07-15', '430112199706303583', '13874190236', 'zhouziang@cslk-his.local',
  19580048, '急诊内科', '105', '4', 0, 0.00, 1, 1, '男护士补充：急诊内科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930014');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095006, 8999000000000095006, 3, 19580048, 1, '2020-07-15', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095006 AND dept_id = 19580048 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003465, 'zhouziang', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '周子昂', 8999000000000095006, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'zhouziang');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000906, 8999000000000095006, '3', '2023011235806', '1',
  DATE_ADD('2020-07-15', INTERVAL 1 YEAR), DATE_ADD('2020-07-15', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023011235806');

-- ---------- 赵振宇｜急诊外科｜护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095007, 'E930015', '赵振宇', 2, 1, '1992-12-09', '2015-08-01', '430121199212092743', '18873045617', 'zhaozhenyu@cslk-his.local',
  19580049, '急诊外科', '106', '3', 0, 0.00, 1, 1, '男护士补充：急诊外科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930015');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095007, 8999000000000095007, 3, 19580049, 1, '2015-08-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095007 AND dept_id = 19580049 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003466, 'zhaozhenyu', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '赵振宇', 8999000000000095007, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'zhaozhenyu');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000907, 8999000000000095007, '3', '2023012127407', '1',
  DATE_ADD('2015-08-01', INTERVAL 1 YEAR), DATE_ADD('2015-08-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023012127407');

-- ---------- 徐嘉豪｜麻醉科｜主管护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095008, 'E930016', '徐嘉豪', 2, 1, '1988-04-25', '2011-07-01', '43010219880425663X', '18307411852', 'xujiahao@cslk-his.local',
  19580039, '麻醉科', '203', '3', 0, 0.00, 1, 1, '男护士补充：麻醉科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930016');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095008, 8999000000000095008, 32, 19580039, 1, '2011-07-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095008 AND dept_id = 19580039 AND role_id = 32);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003467, 'xujiahao', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '徐嘉豪', 8999000000000095008, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'xujiahao');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000908, 8999000000000095008, '3', '2023010266308', '1',
  DATE_ADD('2011-07-01', INTERVAL 1 YEAR), DATE_ADD('2011-07-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010266308');

-- ---------- 孙立群｜麻醉科｜护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095009, 'E930017', '孙立群', 2, 1, '1991-10-16', '2014-07-15', '430104199110164826', '15187362049', 'sunliqun@cslk-his.local',
  19580039, '麻醉科', '106', '3', 0, 0.00, 1, 1, '男护士补充：麻醉科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930017');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095009, 8999000000000095009, 32, 19580039, 1, '2014-07-15', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095009 AND dept_id = 19580039 AND role_id = 32);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003468, 'sunliqun', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '孙立群', 8999000000000095009, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'sunliqun');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000909, 8999000000000095009, '3', '2023010448209', '1',
  DATE_ADD('2014-07-15', INTERVAL 1 YEAR), DATE_ADD('2014-07-15', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010448209');

-- ---------- 郭鹏飞｜神经外科｜护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095010, 'E930018', '郭鹏飞', 2, 1, '1992-03-28', '2015-07-01', '430105199203281964', '15774261583', 'guopengfei@cslk-his.local',
  19580015, '神经外科', '106', '3', 0, 0.00, 1, 1, '男护士补充：神经外科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930018');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095010, 8999000000000095010, 3, 19580015, 1, '2015-07-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095010 AND dept_id = 19580015 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003469, 'guopengfei', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '郭鹏飞', 8999000000000095010, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'guopengfei');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000910, 8999000000000095010, '3', '2023010519610', '1',
  DATE_ADD('2015-07-01', INTERVAL 1 YEAR), DATE_ADD('2015-07-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010519610');

-- ---------- 何俊杰｜神经外科｜护士 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095011, 'E930019', '何俊杰', 2, 1, '1996-08-07', '2019-07-15', '430103199608073247', '18907315642', 'hejunjie@cslk-his.local',
  19580015, '神经外科', '105', '4', 0, 0.00, 1, 1, '男护士补充：神经外科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930019');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095011, 8999000000000095011, 3, 19580015, 1, '2019-07-15', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095011 AND dept_id = 19580015 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003470, 'hejunjie', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '何俊杰', 8999000000000095011, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'hejunjie');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000911, 8999000000000095011, '3', '2023010332411', '1',
  DATE_ADD('2019-07-15', INTERVAL 1 YEAR), DATE_ADD('2019-07-15', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010332411');

-- ---------- 朱天宇｜骨科｜护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095012, 'E930020', '朱天宇', 2, 1, '1991-01-19', '2014-07-10', '430111199101195878', '18274806231', 'zhutianyu@cslk-his.local',
  19580014, '骨科', '106', '3', 0, 0.00, 1, 1, '男护士补充：骨科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930020');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095012, 8999000000000095012, 3, 19580014, 1, '2014-07-10', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095012 AND dept_id = 19580014 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003471, 'zhutianyu', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '朱天宇', 8999000000000095012, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'zhutianyu');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000912, 8999000000000095012, '3', '2023011158712', '1',
  DATE_ADD('2014-07-10', INTERVAL 1 YEAR), DATE_ADD('2014-07-10', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023011158712');

-- ---------- 高伟东｜骨科｜护士 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095013, 'E930021', '高伟东', 2, 1, '1996-05-02', '2019-07-01', '430112199605022416', '19907341875', 'gaoweidong@cslk-his.local',
  19580014, '骨科', '105', '4', 0, 0.00, 1, 1, '男护士补充：骨科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930021');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095013, 8999000000000095013, 3, 19580014, 1, '2019-07-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095013 AND dept_id = 19580014 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003472, 'gaoweidong', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '高伟东', 8999000000000095013, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'gaoweidong');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000913, 8999000000000095013, '3', '2023011224113', '1',
  DATE_ADD('2019-07-01', INTERVAL 1 YEAR), DATE_ADD('2019-07-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023011224113');

-- ---------- 马骁｜康复医学科｜护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095014, 'E930022', '马骁', 2, 1, '1990-07-11', '2013-08-01', '430121199007114050', '13787460124', 'maxiao@cslk-his.local',
  19580041, '康复医学科', '106', '3', 0, 0.00, 1, 1, '男护士补充：康复医学科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930022');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095014, 8999000000000095014, 3, 19580041, 1, '2013-08-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095014 AND dept_id = 19580041 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003473, 'maxiao', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '马骁', 8999000000000095014, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'maxiao');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000914, 8999000000000095014, '3', '2023012140514', '1',
  DATE_ADD('2013-08-01', INTERVAL 1 YEAR), DATE_ADD('2013-08-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023012140514');

-- ---------- 黄志远｜康复医学科｜护士 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095015, 'E930023', '黄志远', 2, 1, '1995-09-23', '2018-07-15', '430102199509233384', '15074129368', 'huangzhiyuan@cslk-his.local',
  19580041, '康复医学科', '105', '4', 0, 0.00, 1, 1, '男护士补充：康复医学科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930023');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095015, 8999000000000095015, 3, 19580041, 1, '2018-07-15', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095015 AND dept_id = 19580041 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003474, 'huangzhiyuan', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '黄志远', 8999000000000095015, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'huangzhiyuan');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000915, 8999000000000095015, '3', '2023010233815', '1',
  DATE_ADD('2018-07-15', INTERVAL 1 YEAR), DATE_ADD('2018-07-15', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010233815');

-- ---------- 罗建峰｜精神科门诊｜主管护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095016, 'E930024', '罗建峰', 2, 1, '1987-06-04', '2010-07-01', '430104198706041523', '15273064187', 'luojianfeng@cslk-his.local',
  19580064, '精神科门诊', '203', '3', 0, 0.00, 1, 1, '男护士补充：精神科门诊（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930024');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095016, 8999000000000095016, 3, 19580064, 1, '2010-07-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095016 AND dept_id = 19580064 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003475, 'luojianfeng', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '罗建峰', 8999000000000095016, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'luojianfeng');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000916, 8999000000000095016, '3', '2023010415216', '1',
  DATE_ADD('2010-07-01', INTERVAL 1 YEAR), DATE_ADD('2010-07-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010415216');

-- ---------- 唐嘉瑞｜精神心理科｜护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095017, 'E930025', '唐嘉瑞', 2, 1, '1994-11-27', '2017-07-10', '430105199411272675', '15907431826', 'tangjiarui@cslk-his.local',
  19580063, '精神心理科', '106', '3', 0, 0.00, 1, 1, '男护士补充：精神心理科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930025');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095017, 8999000000000095017, 3, 19580063, 1, '2017-07-10', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095017 AND dept_id = 19580063 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003476, 'tangjiarui', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '唐嘉瑞', 8999000000000095017, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'tangjiarui');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000917, 8999000000000095017, '3', '2023010526717', '1',
  DATE_ADD('2017-07-10', INTERVAL 1 YEAR), DATE_ADD('2017-07-10', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010526717');

-- ---------- 蒋德海｜消毒供应中心｜护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095018, 'E930026', '蒋德海', 2, 1, '1985-02-08', '2008-07-01', '430103198502083717', '18574120693', 'jiangdehai@cslk-his.local',
  19580094, '消毒供应中心', '106', '4', 0, 0.00, 1, 1, '男护士补充：消毒供应中心（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930026');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095018, 8999000000000095018, 3, 19580094, 1, '2008-07-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095018 AND dept_id = 19580094 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003477, 'jiangdehai', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '蒋德海', 8999000000000095018, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'jiangdehai');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000918, 8999000000000095018, '3', '2023010337118', '1',
  DATE_ADD('2008-07-01', INTERVAL 1 YEAR), DATE_ADD('2008-07-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010337118');

-- ---------- 崔宏伟｜消毒供应中心｜护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095019, 'E930027', '崔宏伟', 2, 1, '1983-03-15', '2006-08-01', '430111198303151182', '13648730251', 'cuihongwei@cslk-his.local',
  19580094, '消毒供应中心', '106', '4', 0, 0.00, 1, 1, '男护士补充：消毒供应中心（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930027');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095019, 8999000000000095019, 3, 19580094, 1, '2006-08-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095019 AND dept_id = 19580094 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003478, 'cuihongwei', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '崔宏伟', 8999000000000095019, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'cuihongwei');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000919, 8999000000000095019, '3', '2023011111819', '1',
  DATE_ADD('2006-08-01', INTERVAL 1 YEAR), DATE_ADD('2006-08-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023011111819');

-- ---------- 袁子豪｜神经内科｜护士 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095020, 'E930028', '袁子豪', 2, 1, '1998-01-26', '2021-07-01', '430112199801264498', '13374168824', 'yuanzihao@cslk-his.local',
  19580006, '神经内科', '105', '4', 0, 0.00, 1, 1, '男护士补充：神经内科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930028');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095020, 8999000000000095020, 3, 19580006, 1, '2021-07-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095020 AND dept_id = 19580006 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003479, 'yuanzihao', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '袁子豪', 8999000000000095020, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'yuanzihao');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000920, 8999000000000095020, '3', '2023011244920', '1',
  DATE_ADD('2021-07-01', INTERVAL 1 YEAR), DATE_ADD('2021-07-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023011244920');

-- ---------- 梁俊｜心血管内科｜护师 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095021, 'E930029', '梁俊', 2, 1, '1993-04-12', '2016-08-01', '430121199304122030', '18774650318', 'liangjun@cslk-his.local',
  19580005, '心血管内科', '106', '3', 0, 0.00, 1, 1, '男护士补充：心血管内科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930029');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095021, 8999000000000095021, 3, 19580005, 1, '2016-08-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095021 AND dept_id = 19580005 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003480, 'liangjun', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '梁俊', 8999000000000095021, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'liangjun');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000921, 8999000000000095021, '3', '2023012120321', '1',
  DATE_ADD('2016-08-01', INTERVAL 1 YEAR), DATE_ADD('2016-08-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023012120321');

-- ---------- 宋嘉铭｜呼吸内科｜护士 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095022, 'E930030', '宋嘉铭', 2, 1, '1997-10-05', '2020-07-15', '430102199710055129', '17707416293', 'songjiaming@cslk-his.local',
  19580003, '呼吸内科', '105', '4', 0, 0.00, 1, 1, '男护士补充：呼吸内科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930030');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095022, 8999000000000095022, 3, 19580003, 1, '2020-07-15', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095022 AND dept_id = 19580003 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003481, 'songjiaming', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '宋嘉铭', 8999000000000095022, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'songjiaming');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000922, 8999000000000095022, '3', '2023010251222', '1',
  DATE_ADD('2020-07-15', INTERVAL 1 YEAR), DATE_ADD('2020-07-15', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010251222');

-- ---------- 许文轩｜消化内科｜护士 ----------
INSERT INTO sys_employee (id, emp_code, emp_name, emp_type, gender, birth_date, hire_date, id_card, phone, email,
  dept_id, dept_name, title, education, is_expert, expert_price, status, employment_status, remark,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 8999000000000095023, 'E930031', '许文轩', 2, 1, '1999-08-19', '2022-07-01', '430104199908192869', '18174103826', 'xuwenxuan@cslk-his.local',
  19580004, '消化内科', '105', '4', 0, 0.00, 1, 1, '男护士补充：消化内科（搬抬/转运/夜班重点岗）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee WHERE emp_code = 'E930031');

INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary, effective_date, expire_date,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8999000000000095023, 8999000000000095023, 3, 19580004, 1, '2022-07-01', NULL,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000095023 AND dept_id = 19580004 AND role_id = 3);

INSERT INTO sys_user (id, user_name, password, real_name, emp_id, user_type, status,
  create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 897003482, 'xuwenxuan', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '许文轩', 8999000000000095023, 1, 1,
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 0, 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'xuwenxuan');

INSERT INTO sys_employee_qualification (id, employee_id, cert_type, cert_no, issue_org, issue_date, valid_until, remark,
  create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2350000000000000923, 8999000000000095023, '3', '2023010428623', '1',
  DATE_ADD('2022-07-01', INTERVAL 1 YEAR), DATE_ADD('2022-07-01', INTERVAL 6 YEAR), '护士执业证（首次注册）',
  '超级管理员', '2026-12-18 10:00:00', '超级管理员', '2026-12-18 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_employee_qualification WHERE cert_no = '2023010428623');
