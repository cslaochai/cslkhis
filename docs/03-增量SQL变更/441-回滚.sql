-- =====================================================================
-- 441 回滚：恢复科室级位置（仅用于回退验证，正常环境保留病区级定位）
-- =====================================================================

USE `hn_biz_his`;

UPDATE `biz_iot_device` SET `location` = '消化内科病区 09床' WHERE `device_no` = 'BED-01' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '消化内科病区 11床' WHERE `device_no` = 'BED-02' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '消化内科病区 12床' WHERE `device_no` = 'BED-03' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '消化内科病区 13床' WHERE `device_no` = 'BED-04' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '消化内科病区 14床' WHERE `device_no` = 'MON-01' AND `device_type` = 'monitor';
UPDATE `biz_iot_device` SET `location` = '消化内科病区 15床' WHERE `device_no` = 'MON-02' AND `device_type` = 'monitor';
UPDATE `biz_iot_device` SET `location` = '消化内科病区 16床' WHERE `device_no` = 'MON-03' AND `device_type` = 'monitor';
UPDATE `biz_iot_device` SET `location` = '呼吸内科病区 11床' WHERE `device_no` = 'BED-05' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '呼吸内科病区 12床' WHERE `device_no` = 'BED-06' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '呼吸内科病区 01床' WHERE `device_no` = 'MON-04' AND `device_type` = 'monitor';
UPDATE `biz_iot_device` SET `location` = '呼吸内科病区 02床' WHERE `device_no` = 'MON-05' AND `device_type` = 'monitor';
UPDATE `biz_iot_device` SET `location` = '心血管内科病区 10床' WHERE `device_no` = 'BED-07' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '心血管内科病区 11床' WHERE `device_no` = 'BED-08' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '心血管内科病区 12床' WHERE `device_no` = 'MON-06' AND `device_type` = 'monitor';
