-- 580-排班·值班·考勤·责任护士等常驻关系表的员工姓名与主档对齐.sql
-- 背景：579 重排了 600 名仿真员工的姓名，这些表冗余了 employee_name / nurse_name 快照列，
--       不同步会出现「排班表还是张静、员工档案已是郑心安」的同一个人两个名字。
-- 口径：只对齐**常驻配置/关系**类表（排班、值班表、考勤、责任护士、在岗绑定、技术授权、签名证书）；
--       临床单据上的 doctor_name / nurse_name 是当时签字留痕，不做批量改写。
-- 写法：按 id 关联主档批量对齐，幂等，可重复执行。
SET NAMES utf8mb4;

UPDATE biz_schedule t JOIN sys_employee e ON e.id = t.employee_id
SET t.employee_name = e.emp_name WHERE t.employee_name <> e.emp_name;

UPDATE biz_duty_roster t JOIN sys_employee e ON e.id = t.employee_id
SET t.employee_name = e.emp_name WHERE t.employee_name <> e.emp_name;

UPDATE biz_duty_roster t JOIN sys_employee e ON e.id = t.substitute_emp_id
SET t.substitute_emp_name = e.emp_name WHERE t.substitute_emp_name IS NOT NULL AND t.substitute_emp_name <> e.emp_name;

UPDATE biz_duty_call t JOIN sys_employee e ON e.id = t.target_emp_id
SET t.target_emp_name = e.emp_name WHERE t.target_emp_name <> e.emp_name;

UPDATE biz_staff_attendance t JOIN sys_employee e ON e.id = t.employee_id
SET t.employee_name = e.emp_name WHERE t.employee_name <> e.emp_name;

UPDATE sys_ward_nurse_bed t JOIN sys_employee e ON e.id = t.nurse_id
SET t.nurse_name = e.emp_name WHERE t.nurse_name <> e.emp_name;

UPDATE biz_opd_station_assignment t JOIN sys_employee e ON e.id = t.employee_id
SET t.employee_name = e.emp_name WHERE t.employee_name <> e.emp_name;

UPDATE biz_attending_relation t JOIN sys_employee e ON e.id = t.employee_id
SET t.employee_name = e.emp_name WHERE t.employee_name <> e.emp_name;

UPDATE biz_charge_nurse_relation t JOIN sys_employee e ON e.id = t.nurse_id
SET t.nurse_name = e.emp_name WHERE t.nurse_name <> e.emp_name;

UPDATE sys_employee_tech_auth t JOIN sys_employee e ON e.id = t.employee_id
SET t.employee_name = e.emp_name WHERE t.employee_name <> e.emp_name;

UPDATE sys_sign_cert t JOIN sys_employee e ON e.id = t.emp_id
SET t.emp_name = e.emp_name WHERE t.emp_name <> e.emp_name;

UPDATE sys_sign_ca_apply t JOIN sys_employee e ON e.id = t.emp_id
SET t.emp_name = e.emp_name WHERE t.emp_name <> e.emp_name;
