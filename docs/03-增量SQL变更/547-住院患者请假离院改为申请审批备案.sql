-- 住院患者请假离院改为「申请 → 审批」备案流程：
-- 系统不再记录实际离院/返回，删除超期联系/上报字典，历史已离院/已返回并入已批准。
UPDATE biz_inpatient_leave SET leave_status = 2 WHERE del_flag = 0 AND leave_status IN (3, 4);
DELETE FROM sys_dict_data WHERE dict_type IN ('his_leave_contact', 'his_leave_report');
DELETE FROM sys_dict_data WHERE dict_type = 'his_leave_status' AND dict_value IN ('3', '4');
DELETE FROM sys_dict_type WHERE dict_type IN ('his_leave_contact', 'his_leave_report');
UPDATE sys_menu SET menu_name = '请假单-审批/取消' WHERE id = 2624 AND del_flag = 0;
ALTER TABLE biz_inpatient_leave MODIFY COLUMN `leave_status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-待审批 2-已批准 5-已拒绝 6-已取消）';