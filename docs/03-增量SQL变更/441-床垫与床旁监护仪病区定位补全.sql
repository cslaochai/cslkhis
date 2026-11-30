-- 441-床垫/床旁监护仪病区定位补全（设备按「病区 + 床号」锚定，禁止跨病区串床）
--
-- 背景：biz_iot_device 只有 dept_id/dept_name + bed_no + location。
-- 床垫、监护仪是固定安装设备，原来 location 只写到「消化内科病区 09床」这种科室级位置，
-- 而消化内科下有一/二/三病区，都有 09/11/12/13 床。病区床位安全页按 bed_no 对设备时，
-- 会把一病区 09 床的床垫对到二病区 09 床（空床），出现「在院患者 0、在床 4、心率呼吸还在跳」。
--
-- 口径：床旁设备的 location 必须落到具体病区，前端按 bed.wardName + bedNo 两段匹配；
-- 后续如要把定位做成强外键，再补 ward_id 列（本次不动表结构，避免影响在跑的 HIS）。

USE `hn_biz_his`;

-- 消化内科一病区（dept 19580004 / ward 8600000000000000002）
UPDATE `biz_iot_device` SET `location` = '消化内科一病区 09床' WHERE `device_no` = 'BED-01' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '消化内科一病区 11床' WHERE `device_no` = 'BED-02' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '消化内科一病区 12床' WHERE `device_no` = 'BED-03' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '消化内科一病区 13床' WHERE `device_no` = 'BED-04' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '消化内科一病区 14床' WHERE `device_no` = 'MON-01' AND `device_type` = 'monitor';
UPDATE `biz_iot_device` SET `location` = '消化内科一病区 15床' WHERE `device_no` = 'MON-02' AND `device_type` = 'monitor';
UPDATE `biz_iot_device` SET `location` = '消化内科一病区 16床' WHERE `device_no` = 'MON-03' AND `device_type` = 'monitor';

-- 呼吸内科一病区（dept 19580003 / ward 8600000000000000001）
UPDATE `biz_iot_device` SET `location` = '呼吸内科一病区 11床' WHERE `device_no` = 'BED-05' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '呼吸内科一病区 12床' WHERE `device_no` = 'BED-06' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '呼吸内科一病区 01床' WHERE `device_no` = 'MON-04' AND `device_type` = 'monitor';
UPDATE `biz_iot_device` SET `location` = '呼吸内科一病区 02床' WHERE `device_no` = 'MON-05' AND `device_type` = 'monitor';

-- 心血管内科一病区（dept 19580005 / ward 8600000000000000003）
UPDATE `biz_iot_device` SET `location` = '心血管内科一病区 10床' WHERE `device_no` = 'BED-07' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '心血管内科一病区 11床' WHERE `device_no` = 'BED-08' AND `device_type` = 'bed';
UPDATE `biz_iot_device` SET `location` = '心血管内科一病区 12床' WHERE `device_no` = 'MON-06' AND `device_type` = 'monitor';

-- 核对：床垫/监护仪的 location 必须落在具体病区，且床号能在该病区找到
SELECT d.device_no,
       d.device_type,
       d.dept_name,
       d.bed_no,
       d.location,
       (SELECT w.ward_name
          FROM sys_bed b
          JOIN sys_ward w ON w.ward_id = b.ward_id
         WHERE b.dept_id = d.dept_id
           AND b.bed_no = d.bed_no
           AND b.del_flag = 0
         LIMIT 1) AS 匹配病区
FROM biz_iot_device d
WHERE d.device_type IN ('bed', 'monitor')
  AND d.del_flag = 0
ORDER BY d.device_type, d.device_no;
