-- 563 删除员工档案「职位」字段，值班资质要求改按岗位角色配置
-- 1) sys_employee.position 已由岗位（sys_employee_post：角色×科室）表达，删除冗余列
ALTER TABLE `sys_employee` DROP COLUMN `position`;

-- 2) biz_duty_type 资质要求由「职务码值」改为「角色ID」，存量数据按值班线职责映射
ALTER TABLE `biz_duty_type`
  CHANGE COLUMN `required_positions` `required_roles` varchar(200) COMMENT '允许的角色ID（逗号分隔，空-不限）';
UPDATE `biz_duty_type` SET `required_roles` = '27' WHERE `type_code` = 'MEDICAL';
UPDATE `biz_duty_type` SET `required_roles` = '10,29,30' WHERE `type_code` = 'NURSING';
UPDATE `biz_duty_type` SET `required_roles` = '18,23,25,26,36' WHERE `type_code` = 'ADMIN';
UPDATE `biz_duty_type` SET `required_roles` = '18' WHERE `type_code` = 'LEADER';

-- 3) 清理不再使用的医院职位字典
DELETE FROM `sys_dict_data` WHERE `dict_type` = 'hospital_position';
DELETE FROM `sys_dict_type` WHERE `dict_type` = 'hospital_position';