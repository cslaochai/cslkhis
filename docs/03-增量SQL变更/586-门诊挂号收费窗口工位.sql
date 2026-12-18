-- 586-门诊挂号收费窗口工位.sql
-- 生成：2026-12-18（按库现状整篇重出，复跑安全）
-- ① biz_opd_station / biz_opd_station_assignment 的 station_kind 注释补 8-挂号收费窗口
-- ② 门诊一楼 3 个挂号收费窗口（kind=8，应到岗位类别 5-收费，capacity=1）
-- ③ 财务科 3 名收费员 × 7 天派岗（一人一窗，08:00-17:00，assign_mode=1 排班员指定）
-- 说明：前台导诊（role 7 前台导诊）不含挂号预约/收费结算菜单，导诊台保持 kind=1；
--       挂号预约 /appointments 与收费结算 /cashier 在收费员（role 4）名下，本文件让收费员有实际窗口可上。

ALTER TABLE biz_opd_station MODIFY COLUMN station_kind tinyint NOT NULL DEFAULT 0 COMMENT '工位类别（1-总导诊 2-门诊分诊台 3-输液室 4-注射室 5-采血室 6-发药窗口 7-治疗室 8-挂号收费窗口 9-其他）';
ALTER TABLE biz_opd_station_assignment MODIFY COLUMN station_kind tinyint NOT NULL DEFAULT 0 COMMENT '工位类别快照（1总导诊 2分诊台 3输液室 4注射室 5采血室 6发药窗口 7治疗室 8挂号收费窗口 9其他）';

-- 挂号收费窗口工位 3 个
INSERT IGNORE INTO biz_opd_station (id, station_code, station_name, station_kind, required_staff_type, shift_id, capacity, phone, sort_no, status, create_by, update_by, remark)
VALUES (2770000000000000301, 'OP-REG-1', '门诊一楼挂号收费1号窗口', 8, 5, NULL, 1, NULL, 121, 1, 'sql586', 'sql586', '门诊建卡/挂号/缴费/发票窗口');
INSERT IGNORE INTO biz_opd_station (id, station_code, station_name, station_kind, required_staff_type, shift_id, capacity, phone, sort_no, status, create_by, update_by, remark)
VALUES (2770000000000000302, 'OP-REG-2', '门诊一楼挂号收费2号窗口', 8, 5, NULL, 1, NULL, 122, 1, 'sql586', 'sql586', '门诊建卡/挂号/缴费/发票窗口');
INSERT IGNORE INTO biz_opd_station (id, station_code, station_name, station_kind, required_staff_type, shift_id, capacity, phone, sort_no, status, create_by, update_by, remark)
VALUES (2770000000000000303, 'OP-REG-3', '门诊一楼挂号收费3号窗口', 8, 5, NULL, 1, NULL, 123, 1, 'sql586', 'sql586', '门诊建卡/挂号/缴费/发票窗口');

-- 收费员派岗 21 条（3 人 × 7 天）
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308191, '2026-12-18', 2770000000000000301, '门诊一楼挂号收费1号窗口', 8, 897001436, '韩娜颖', 'E539001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308192, '2026-12-18', 2770000000000000302, '门诊一楼挂号收费2号窗口', 8, 897001437, '袁海邦', 'E540001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308193, '2026-12-18', 2770000000000000303, '门诊一楼挂号收费3号窗口', 8, 897001438, '冯雪晶', 'E541001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308194, '2026-12-19', 2770000000000000301, '门诊一楼挂号收费1号窗口', 8, 897001436, '韩娜颖', 'E539001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308195, '2026-12-19', 2770000000000000302, '门诊一楼挂号收费2号窗口', 8, 897001437, '袁海邦', 'E540001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308196, '2026-12-19', 2770000000000000303, '门诊一楼挂号收费3号窗口', 8, 897001438, '冯雪晶', 'E541001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308197, '2026-12-20', 2770000000000000301, '门诊一楼挂号收费1号窗口', 8, 897001436, '韩娜颖', 'E539001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308198, '2026-12-20', 2770000000000000302, '门诊一楼挂号收费2号窗口', 8, 897001437, '袁海邦', 'E540001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308199, '2026-12-20', 2770000000000000303, '门诊一楼挂号收费3号窗口', 8, 897001438, '冯雪晶', 'E541001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308200, '2026-12-21', 2770000000000000301, '门诊一楼挂号收费1号窗口', 8, 897001436, '韩娜颖', 'E539001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308201, '2026-12-21', 2770000000000000302, '门诊一楼挂号收费2号窗口', 8, 897001437, '袁海邦', 'E540001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308202, '2026-12-21', 2770000000000000303, '门诊一楼挂号收费3号窗口', 8, 897001438, '冯雪晶', 'E541001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308203, '2026-12-22', 2770000000000000301, '门诊一楼挂号收费1号窗口', 8, 897001436, '韩娜颖', 'E539001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308204, '2026-12-22', 2770000000000000302, '门诊一楼挂号收费2号窗口', 8, 897001437, '袁海邦', 'E540001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308205, '2026-12-22', 2770000000000000303, '门诊一楼挂号收费3号窗口', 8, 897001438, '冯雪晶', 'E541001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308206, '2026-12-23', 2770000000000000301, '门诊一楼挂号收费1号窗口', 8, 897001436, '韩娜颖', 'E539001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308207, '2026-12-23', 2770000000000000302, '门诊一楼挂号收费2号窗口', 8, 897001437, '袁海邦', 'E540001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308208, '2026-12-23', 2770000000000000303, '门诊一楼挂号收费3号窗口', 8, 897001438, '冯雪晶', 'E541001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308209, '2026-12-24', 2770000000000000301, '门诊一楼挂号收费1号窗口', 8, 897001436, '韩娜颖', 'E539001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308210, '2026-12-24', 2770000000000000302, '门诊一楼挂号收费2号窗口', 8, 897001437, '袁海邦', 'E540001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
INSERT IGNORE INTO biz_opd_station_assignment (id, assign_date, station_id, station_name, station_kind, employee_id, employee_name, emp_code, staff_type, shift_id, start_time, end_time, is_loan, assign_mode, status, create_by, update_by)
VALUES (2114208227561308211, '2026-12-24', 2770000000000000303, '门诊一楼挂号收费3号窗口', 8, 897001438, '冯雪晶', 'E541001', 5, NULL, '08:00', '17:00', 0, 1, 1, 'sql586', 'sql586');
