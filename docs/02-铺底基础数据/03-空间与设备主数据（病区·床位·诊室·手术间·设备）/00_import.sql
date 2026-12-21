-- 03-空间与设备主数据（病区·床位·诊室·手术间·设备） 铺底导入（依赖顺序见文件名，同域内互不依赖）

SET NAMES utf8mb4;

SOURCE ./biz_equipment_maintain_plan.sql;
SOURCE ./biz_infusion_seat.sql;
SOURCE ./biz_iot_device.sql;
SOURCE ./biz_robot_station.sql;
SOURCE ./sys_bed.sql;
SOURCE ./sys_clinic_room.sql;
SOURCE ./sys_equipment.sql;
SOURCE ./sys_med_group_bed.sql;
SOURCE ./sys_operation_room.sql;
SOURCE ./sys_ward.sql;
SOURCE ./sys_ward_dept.sql;
SOURCE ./sys_ward_nurse_bed.sql;
SOURCE ./sys_ward_room.sql;
