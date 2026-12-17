-- =============================================================================
-- 553-资产定位信标补齐至 62 个（输液泵/注射泵/监护仪/呼吸机/彩超/轮椅等移动设备）
-- 背景：资产定位与维保大屏 /iot-assets 原先只有 12 个定位标签，只覆盖 3F-6F 病区与抢救室，
--       超声室、内镜中心、手术室、库房、走廊全空。真实三甲医院移动设备资产标签按
--       「科室在用的每台可搬动设备一枚」铺，本院 500 床量级 60 枚左右才对得上。
-- 做法：① sys_equipment 补 50 台移动设备台账（每台一机一号，挂真实在用科室）；
--       ② biz_iot_device 补 50 个 asset 信标，equipment_id 指向上面的台账，location
--          取「楼层-区域」口径（与既有 12 枚一致，物联网网关按区域识别）；
--       ③ 维保：每 7 台留 1 台已过周期（真实科室总有排期滞后），其余在周期内，
--          由设备科保养登记自然消解，不做假数据。
-- 幂等：三条键（id / equipment_code / device_no）任一命中即整行跳过。
-- 回滚：DELETE FROM biz_iot_device WHERE id BETWEEN 5490000000000001001 AND 5490000000000001050;
--       DELETE FROM sys_equipment  WHERE id BETWEEN 5490000000000000001 AND 5490000000000000050;
-- =============================================================================

START TRANSACTION;

-- ① 移动设备台账（50 台）
INSERT INTO sys_equipment
  (id, equipment_code, equipment_name, category, dept_id, dept_name,
   maintain_cycle_days, last_maintain_date, status, rentable,
   create_by, update_by, create_by_id, update_by_id, del_flag, remark)
SELECT t.id, t.equipment_code, t.equipment_name, t.category, t.dept_id, t.dept_name,
       t.maintain_cycle_days, t.last_maintain_date, 1, 0,
       'admin', 'admin', 0, 0, 0, '资产定位信标配套台账（553）'
FROM (
  SELECT 5490000000000000001 AS id, 'INF-11' AS equipment_code, '输液泵（11号）' AS equipment_name,
         3 AS category, 19580004 AS dept_id, '消化内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 20 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000002 AS id, 'INF-12' AS equipment_code, '输液泵（12号）' AS equipment_name,
         3 AS category, 19580004 AS dept_id, '消化内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 33 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000003 AS id, 'SYR-11' AS equipment_code, '注射泵（11号）' AS equipment_name,
         3 AS category, 19580004 AS dept_id, '消化内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 46 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000004 AS id, 'SYR-12' AS equipment_code, '注射泵（12号）' AS equipment_name,
         3 AS category, 19580004 AS dept_id, '消化内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 59 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000005 AS id, 'MON-11' AS equipment_code, '多参数监护仪（11号）' AS equipment_name,
         5 AS category, 19580004 AS dept_id, '消化内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 72 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000006 AS id, 'NEB-11' AS equipment_code, '雾化器（11号）' AS equipment_name,
         7 AS category, 19580004 AS dept_id, '消化内科' AS dept_name,
         365 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 85 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000007 AS id, 'INF-13' AS equipment_code, '输液泵（13号）' AS equipment_name,
         3 AS category, 19580003 AS dept_id, '呼吸内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 215 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000008 AS id, 'INF-14' AS equipment_code, '输液泵（14号）' AS equipment_name,
         3 AS category, 19580003 AS dept_id, '呼吸内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 111 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000009 AS id, 'SYR-13' AS equipment_code, '注射泵（13号）' AS equipment_name,
         3 AS category, 19580003 AS dept_id, '呼吸内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 124 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000010 AS id, 'MON-12' AS equipment_code, '多参数监护仪（12号）' AS equipment_name,
         5 AS category, 19580003 AS dept_id, '呼吸内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 137 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000011 AS id, 'MON-13' AS equipment_code, '多参数监护仪（13号）' AS equipment_name,
         5 AS category, 19580003 AS dept_id, '呼吸内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 150 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000012 AS id, 'VEN-11' AS equipment_code, '无创呼吸机（11号）' AS equipment_name,
         3 AS category, 19580003 AS dept_id, '呼吸内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 28 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000013 AS id, 'INF-15' AS equipment_code, '输液泵（15号）' AS equipment_name,
         3 AS category, 19580005 AS dept_id, '心血管内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 41 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000014 AS id, 'INF-16' AS equipment_code, '输液泵（16号）' AS equipment_name,
         3 AS category, 19580005 AS dept_id, '心血管内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 205 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000015 AS id, 'SYR-14' AS equipment_code, '注射泵（14号）' AS equipment_name,
         3 AS category, 19580005 AS dept_id, '心血管内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 67 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000016 AS id, 'MON-14' AS equipment_code, '多参数监护仪（14号）' AS equipment_name,
         5 AS category, 19580005 AS dept_id, '心血管内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 80 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000017 AS id, 'MON-15' AS equipment_code, '多参数监护仪（15号）' AS equipment_name,
         5 AS category, 19580005 AS dept_id, '心血管内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 93 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000018 AS id, 'ECG-11' AS equipment_code, '动态心电图记录盒（11号）' AS equipment_name,
         5 AS category, 19580005 AS dept_id, '心血管内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 106 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000019 AS id, 'INF-17' AS equipment_code, '输液泵（17号）' AS equipment_name,
         3 AS category, 19580050 AS dept_id, '重症医学科(ICU)' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 119 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000020 AS id, 'INF-18' AS equipment_code, '输液泵（18号）' AS equipment_name,
         3 AS category, 19580050 AS dept_id, '重症医学科(ICU)' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 132 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000021 AS id, 'INF-19' AS equipment_code, '输液泵（19号）' AS equipment_name,
         3 AS category, 19580050 AS dept_id, '重症医学科(ICU)' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 195 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000022 AS id, 'SYR-15' AS equipment_code, '注射泵（15号）' AS equipment_name,
         3 AS category, 19580050 AS dept_id, '重症医学科(ICU)' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 23 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000023 AS id, 'SYR-16' AS equipment_code, '注射泵（16号）' AS equipment_name,
         3 AS category, 19580050 AS dept_id, '重症医学科(ICU)' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 36 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000024 AS id, 'SYR-17' AS equipment_code, '注射泵（17号）' AS equipment_name,
         3 AS category, 19580050 AS dept_id, '重症医学科(ICU)' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 49 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000025 AS id, 'MON-16' AS equipment_code, '多参数监护仪（16号）' AS equipment_name,
         5 AS category, 19580050 AS dept_id, '重症医学科(ICU)' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 62 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000026 AS id, 'MON-17' AS equipment_code, '多参数监护仪（17号）' AS equipment_name,
         5 AS category, 19580050 AS dept_id, '重症医学科(ICU)' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 75 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000027 AS id, 'VEN-12' AS equipment_code, '有创呼吸机（12号）' AS equipment_name,
         3 AS category, 19580050 AS dept_id, '重症医学科(ICU)' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 88 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000028 AS id, 'BGA-11' AS equipment_code, '血气分析仪（11号）' AS equipment_name,
         2 AS category, 19580050 AS dept_id, '重症医学科(ICU)' AS dept_name,
         90 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 135 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000029 AS id, 'INF-20' AS equipment_code, '输液泵（20号）' AS equipment_name,
         3 AS category, 19580048 AS dept_id, '急诊内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 114 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000030 AS id, 'INF-21' AS equipment_code, '输液泵（21号）' AS equipment_name,
         3 AS category, 19580048 AS dept_id, '急诊内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 127 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000031 AS id, 'SYR-18' AS equipment_code, '注射泵（18号）' AS equipment_name,
         3 AS category, 19580048 AS dept_id, '急诊内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 140 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000032 AS id, 'MON-18' AS equipment_code, '多参数监护仪（18号）' AS equipment_name,
         5 AS category, 19580048 AS dept_id, '急诊内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 153 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000033 AS id, 'DEF-11' AS equipment_code, '除颤监护仪（11号）' AS equipment_name,
         5 AS category, 19580048 AS dept_id, '急诊内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 31 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000034 AS id, 'NEB-12' AS equipment_code, '雾化器（12号）' AS equipment_name,
         7 AS category, 19580048 AS dept_id, '急诊内科' AS dept_name,
         365 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 129 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000035 AS id, 'US-11' AS equipment_code, '便携式彩超（11号）' AS equipment_name,
         1 AS category, 19580037 AS dept_id, '超声医学科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 215 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000036 AS id, 'US-12' AS equipment_code, '便携式彩超（12号）' AS equipment_name,
         1 AS category, 19580037 AS dept_id, '超声医学科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 70 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000037 AS id, 'US-13' AS equipment_code, '便携式彩超（13号）' AS equipment_name,
         1 AS category, 19580037 AS dept_id, '超声医学科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 83 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000038 AS id, 'US-14' AS equipment_code, '便携式彩超（14号）' AS equipment_name,
         1 AS category, 19580037 AS dept_id, '超声医学科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 96 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000039 AS id, 'MON-19' AS equipment_code, '多参数监护仪（19号）' AS equipment_name,
         5 AS category, 19580004 AS dept_id, '消化内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 109 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000040 AS id, 'MON-20' AS equipment_code, '多参数监护仪（20号）' AS equipment_name,
         5 AS category, 19580004 AS dept_id, '消化内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 122 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000041 AS id, 'INF-22' AS equipment_code, '输液泵（22号）' AS equipment_name,
         3 AS category, 19580004 AS dept_id, '消化内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 135 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000042 AS id, 'SYR-19' AS equipment_code, '注射泵（19号）' AS equipment_name,
         3 AS category, 19580004 AS dept_id, '消化内科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 205 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000043 AS id, 'INF-23' AS equipment_code, '输液泵（23号）' AS equipment_name,
         3 AS category, 19580039 AS dept_id, '麻醉科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 26 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000044 AS id, 'INF-24' AS equipment_code, '输液泵（24号）' AS equipment_name,
         3 AS category, 19580039 AS dept_id, '麻醉科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 39 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000045 AS id, 'SYR-20' AS equipment_code, '注射泵（20号）' AS equipment_name,
         3 AS category, 19580039 AS dept_id, '麻醉科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 52 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000046 AS id, 'MON-21' AS equipment_code, '多参数监护仪（21号）' AS equipment_name,
         5 AS category, 19580039 AS dept_id, '麻醉科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 65 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000047 AS id, 'INF-25' AS equipment_code, '输液泵（25号·备用）' AS equipment_name,
         3 AS category, 19580082 AS dept_id, '设备科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 78 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000048 AS id, 'MON-22' AS equipment_code, '多参数监护仪（22号·备用）' AS equipment_name,
         5 AS category, 19580082 AS dept_id, '设备科' AS dept_name,
         180 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 91 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000049 AS id, 'WCH-11' AS equipment_code, '共享轮椅（11号）' AS equipment_name,
         7 AS category, 19580082 AS dept_id, '设备科' AS dept_name,
         365 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 380 DAY) AS last_maintain_date UNION ALL
  SELECT 5490000000000000050 AS id, 'WCH-12' AS equipment_code, '共享轮椅（12号）' AS equipment_name,
         7 AS category, 19580082 AS dept_id, '设备科' AS dept_name,
         365 AS maintain_cycle_days,
         DATE_SUB(CURDATE(), INTERVAL 337 DAY) AS last_maintain_date
) t
WHERE NOT EXISTS (SELECT 1 FROM sys_equipment x WHERE x.id = t.id OR x.equipment_code = t.equipment_code);

-- ② 定位信标（asset，50 个）
INSERT INTO biz_iot_device
  (id, device_no, device_type, power_type, device_name, dept_id, dept_name, location,
   point_level, area_type, equipment_id, online, alarm_flag, enabled,
   create_by, update_by, create_by_id, update_by_id, del_flag)
SELECT t.id, t.device_no, 'asset', 'battery', t.device_name, t.dept_id, t.dept_name, t.location,
       1, 11, t.equipment_id, 0, 0, 1,
       'admin', 'admin', 0, 0, 0
FROM (
  SELECT 5490000000000001001 AS id, 'ASSET-13' AS device_no, '输液泵（11号）定位标签' AS device_name,
         19580004 AS dept_id, '消化内科' AS dept_name, '住院楼3F-消化内科病区' AS location,
         5490000000000000001 AS equipment_id UNION ALL
  SELECT 5490000000000001002 AS id, 'ASSET-14' AS device_no, '输液泵（12号）定位标签' AS device_name,
         19580004 AS dept_id, '消化内科' AS dept_name, '住院楼3F-消化内科病区' AS location,
         5490000000000000002 AS equipment_id UNION ALL
  SELECT 5490000000000001003 AS id, 'ASSET-15' AS device_no, '注射泵（11号）定位标签' AS device_name,
         19580004 AS dept_id, '消化内科' AS dept_name, '住院楼3F-消化内科病区' AS location,
         5490000000000000003 AS equipment_id UNION ALL
  SELECT 5490000000000001004 AS id, 'ASSET-16' AS device_no, '注射泵（12号）定位标签' AS device_name,
         19580004 AS dept_id, '消化内科' AS dept_name, '住院楼3F-消化内科病区' AS location,
         5490000000000000004 AS equipment_id UNION ALL
  SELECT 5490000000000001005 AS id, 'ASSET-17' AS device_no, '多参数监护仪（11号）定位标签' AS device_name,
         19580004 AS dept_id, '消化内科' AS dept_name, '住院楼3F-消化内科病区' AS location,
         5490000000000000005 AS equipment_id UNION ALL
  SELECT 5490000000000001006 AS id, 'ASSET-18' AS device_no, '雾化器（11号）定位标签' AS device_name,
         19580004 AS dept_id, '消化内科' AS dept_name, '住院楼3F-消化内科病区' AS location,
         5490000000000000006 AS equipment_id UNION ALL
  SELECT 5490000000000001007 AS id, 'ASSET-19' AS device_no, '输液泵（13号）定位标签' AS device_name,
         19580003 AS dept_id, '呼吸内科' AS dept_name, '住院楼4F-呼吸内科病区' AS location,
         5490000000000000007 AS equipment_id UNION ALL
  SELECT 5490000000000001008 AS id, 'ASSET-20' AS device_no, '输液泵（14号）定位标签' AS device_name,
         19580003 AS dept_id, '呼吸内科' AS dept_name, '住院楼4F-呼吸内科病区' AS location,
         5490000000000000008 AS equipment_id UNION ALL
  SELECT 5490000000000001009 AS id, 'ASSET-21' AS device_no, '注射泵（13号）定位标签' AS device_name,
         19580003 AS dept_id, '呼吸内科' AS dept_name, '住院楼4F-呼吸内科病区' AS location,
         5490000000000000009 AS equipment_id UNION ALL
  SELECT 5490000000000001010 AS id, 'ASSET-22' AS device_no, '多参数监护仪（12号）定位标签' AS device_name,
         19580003 AS dept_id, '呼吸内科' AS dept_name, '住院楼4F-呼吸内科病区' AS location,
         5490000000000000010 AS equipment_id UNION ALL
  SELECT 5490000000000001011 AS id, 'ASSET-23' AS device_no, '多参数监护仪（13号）定位标签' AS device_name,
         19580003 AS dept_id, '呼吸内科' AS dept_name, '住院楼4F-呼吸内科病区' AS location,
         5490000000000000011 AS equipment_id UNION ALL
  SELECT 5490000000000001012 AS id, 'ASSET-24' AS device_no, '无创呼吸机（11号）定位标签' AS device_name,
         19580003 AS dept_id, '呼吸内科' AS dept_name, '住院楼4F-呼吸内科病区' AS location,
         5490000000000000012 AS equipment_id UNION ALL
  SELECT 5490000000000001013 AS id, 'ASSET-25' AS device_no, '输液泵（15号）定位标签' AS device_name,
         19580005 AS dept_id, '心血管内科' AS dept_name, '住院楼5F-心内科' AS location,
         5490000000000000013 AS equipment_id UNION ALL
  SELECT 5490000000000001014 AS id, 'ASSET-26' AS device_no, '输液泵（16号）定位标签' AS device_name,
         19580005 AS dept_id, '心血管内科' AS dept_name, '住院楼5F-心内科' AS location,
         5490000000000000014 AS equipment_id UNION ALL
  SELECT 5490000000000001015 AS id, 'ASSET-27' AS device_no, '注射泵（14号）定位标签' AS device_name,
         19580005 AS dept_id, '心血管内科' AS dept_name, '住院楼5F-心内科' AS location,
         5490000000000000015 AS equipment_id UNION ALL
  SELECT 5490000000000001016 AS id, 'ASSET-28' AS device_no, '多参数监护仪（14号）定位标签' AS device_name,
         19580005 AS dept_id, '心血管内科' AS dept_name, '住院楼5F-心内科' AS location,
         5490000000000000016 AS equipment_id UNION ALL
  SELECT 5490000000000001017 AS id, 'ASSET-29' AS device_no, '多参数监护仪（15号）定位标签' AS device_name,
         19580005 AS dept_id, '心血管内科' AS dept_name, '住院楼5F-心内科' AS location,
         5490000000000000017 AS equipment_id UNION ALL
  SELECT 5490000000000001018 AS id, 'ASSET-30' AS device_no, '动态心电图记录盒（11号）定位标签' AS device_name,
         19580005 AS dept_id, '心血管内科' AS dept_name, '住院楼5F-心内科' AS location,
         5490000000000000018 AS equipment_id UNION ALL
  SELECT 5490000000000001019 AS id, 'ASSET-31' AS device_no, '输液泵（17号）定位标签' AS device_name,
         19580050 AS dept_id, '重症医学科(ICU)' AS dept_name, '住院楼6F-ICU' AS location,
         5490000000000000019 AS equipment_id UNION ALL
  SELECT 5490000000000001020 AS id, 'ASSET-32' AS device_no, '输液泵（18号）定位标签' AS device_name,
         19580050 AS dept_id, '重症医学科(ICU)' AS dept_name, '住院楼6F-ICU' AS location,
         5490000000000000020 AS equipment_id UNION ALL
  SELECT 5490000000000001021 AS id, 'ASSET-33' AS device_no, '输液泵（19号）定位标签' AS device_name,
         19580050 AS dept_id, '重症医学科(ICU)' AS dept_name, '住院楼6F-ICU' AS location,
         5490000000000000021 AS equipment_id UNION ALL
  SELECT 5490000000000001022 AS id, 'ASSET-34' AS device_no, '注射泵（15号）定位标签' AS device_name,
         19580050 AS dept_id, '重症医学科(ICU)' AS dept_name, '住院楼6F-ICU' AS location,
         5490000000000000022 AS equipment_id UNION ALL
  SELECT 5490000000000001023 AS id, 'ASSET-35' AS device_no, '注射泵（16号）定位标签' AS device_name,
         19580050 AS dept_id, '重症医学科(ICU)' AS dept_name, '住院楼6F-ICU' AS location,
         5490000000000000023 AS equipment_id UNION ALL
  SELECT 5490000000000001024 AS id, 'ASSET-36' AS device_no, '注射泵（17号）定位标签' AS device_name,
         19580050 AS dept_id, '重症医学科(ICU)' AS dept_name, '住院楼6F-ICU' AS location,
         5490000000000000024 AS equipment_id UNION ALL
  SELECT 5490000000000001025 AS id, 'ASSET-37' AS device_no, '多参数监护仪（16号）定位标签' AS device_name,
         19580050 AS dept_id, '重症医学科(ICU)' AS dept_name, '住院楼6F-ICU' AS location,
         5490000000000000025 AS equipment_id UNION ALL
  SELECT 5490000000000001026 AS id, 'ASSET-38' AS device_no, '多参数监护仪（17号）定位标签' AS device_name,
         19580050 AS dept_id, '重症医学科(ICU)' AS dept_name, '住院楼6F-ICU' AS location,
         5490000000000000026 AS equipment_id UNION ALL
  SELECT 5490000000000001027 AS id, 'ASSET-39' AS device_no, '有创呼吸机（12号）定位标签' AS device_name,
         19580050 AS dept_id, '重症医学科(ICU)' AS dept_name, '住院楼6F-ICU' AS location,
         5490000000000000027 AS equipment_id UNION ALL
  SELECT 5490000000000001028 AS id, 'ASSET-40' AS device_no, '血气分析仪（11号）定位标签' AS device_name,
         19580050 AS dept_id, '重症医学科(ICU)' AS dept_name, '住院楼6F-ICU' AS location,
         5490000000000000028 AS equipment_id UNION ALL
  SELECT 5490000000000001029 AS id, 'ASSET-41' AS device_no, '输液泵（20号）定位标签' AS device_name,
         19580048 AS dept_id, '急诊内科' AS dept_name, '急诊楼1F-抢救室' AS location,
         5490000000000000029 AS equipment_id UNION ALL
  SELECT 5490000000000001030 AS id, 'ASSET-42' AS device_no, '输液泵（21号）定位标签' AS device_name,
         19580048 AS dept_id, '急诊内科' AS dept_name, '急诊楼1F-抢救室' AS location,
         5490000000000000030 AS equipment_id UNION ALL
  SELECT 5490000000000001031 AS id, 'ASSET-43' AS device_no, '注射泵（18号）定位标签' AS device_name,
         19580048 AS dept_id, '急诊内科' AS dept_name, '急诊楼1F-抢救室' AS location,
         5490000000000000031 AS equipment_id UNION ALL
  SELECT 5490000000000001032 AS id, 'ASSET-44' AS device_no, '多参数监护仪（18号）定位标签' AS device_name,
         19580048 AS dept_id, '急诊内科' AS dept_name, '急诊楼1F-抢救室' AS location,
         5490000000000000032 AS equipment_id UNION ALL
  SELECT 5490000000000001033 AS id, 'ASSET-45' AS device_no, '除颤监护仪（11号）定位标签' AS device_name,
         19580048 AS dept_id, '急诊内科' AS dept_name, '急诊楼1F-抢救室' AS location,
         5490000000000000033 AS equipment_id UNION ALL
  SELECT 5490000000000001034 AS id, 'ASSET-46' AS device_no, '雾化器（12号）定位标签' AS device_name,
         19580048 AS dept_id, '急诊内科' AS dept_name, '急诊楼1F-抢救室' AS location,
         5490000000000000034 AS equipment_id UNION ALL
  SELECT 5490000000000001035 AS id, 'ASSET-47' AS device_no, '便携式彩超（11号）定位标签' AS device_name,
         19580037 AS dept_id, '超声医学科' AS dept_name, '门诊楼3F-超声室' AS location,
         5490000000000000035 AS equipment_id UNION ALL
  SELECT 5490000000000001036 AS id, 'ASSET-48' AS device_no, '便携式彩超（12号）定位标签' AS device_name,
         19580037 AS dept_id, '超声医学科' AS dept_name, '门诊楼3F-超声室' AS location,
         5490000000000000036 AS equipment_id UNION ALL
  SELECT 5490000000000001037 AS id, 'ASSET-49' AS device_no, '便携式彩超（13号）定位标签' AS device_name,
         19580037 AS dept_id, '超声医学科' AS dept_name, '门诊楼3F-超声室' AS location,
         5490000000000000037 AS equipment_id UNION ALL
  SELECT 5490000000000001038 AS id, 'ASSET-50' AS device_no, '便携式彩超（14号）定位标签' AS device_name,
         19580037 AS dept_id, '超声医学科' AS dept_name, '门诊楼3F-超声室' AS location,
         5490000000000000038 AS equipment_id UNION ALL
  SELECT 5490000000000001039 AS id, 'ASSET-51' AS device_no, '多参数监护仪（19号）定位标签' AS device_name,
         19580004 AS dept_id, '消化内科' AS dept_name, '门诊楼2F-内镜中心' AS location,
         5490000000000000039 AS equipment_id UNION ALL
  SELECT 5490000000000001040 AS id, 'ASSET-52' AS device_no, '多参数监护仪（20号）定位标签' AS device_name,
         19580004 AS dept_id, '消化内科' AS dept_name, '门诊楼2F-内镜中心' AS location,
         5490000000000000040 AS equipment_id UNION ALL
  SELECT 5490000000000001041 AS id, 'ASSET-53' AS device_no, '输液泵（22号）定位标签' AS device_name,
         19580004 AS dept_id, '消化内科' AS dept_name, '门诊楼2F-内镜中心' AS location,
         5490000000000000041 AS equipment_id UNION ALL
  SELECT 5490000000000001042 AS id, 'ASSET-54' AS device_no, '注射泵（19号）定位标签' AS device_name,
         19580004 AS dept_id, '消化内科' AS dept_name, '门诊楼2F-内镜中心' AS location,
         5490000000000000042 AS equipment_id UNION ALL
  SELECT 5490000000000001043 AS id, 'ASSET-55' AS device_no, '输液泵（23号）定位标签' AS device_name,
         19580039 AS dept_id, '麻醉科' AS dept_name, '手术室3F-3间' AS location,
         5490000000000000043 AS equipment_id UNION ALL
  SELECT 5490000000000001044 AS id, 'ASSET-56' AS device_no, '输液泵（24号）定位标签' AS device_name,
         19580039 AS dept_id, '麻醉科' AS dept_name, '手术室3F-3间' AS location,
         5490000000000000044 AS equipment_id UNION ALL
  SELECT 5490000000000001045 AS id, 'ASSET-57' AS device_no, '注射泵（20号）定位标签' AS device_name,
         19580039 AS dept_id, '麻醉科' AS dept_name, '手术室3F-3间' AS location,
         5490000000000000045 AS equipment_id UNION ALL
  SELECT 5490000000000001046 AS id, 'ASSET-58' AS device_no, '多参数监护仪（21号）定位标签' AS device_name,
         19580039 AS dept_id, '麻醉科' AS dept_name, '手术室3F-3间' AS location,
         5490000000000000046 AS equipment_id UNION ALL
  SELECT 5490000000000001047 AS id, 'ASSET-59' AS device_no, '输液泵（25号·备用）定位标签' AS device_name,
         19580082 AS dept_id, '设备科' AS dept_name, '设备科库房' AS location,
         5490000000000000047 AS equipment_id UNION ALL
  SELECT 5490000000000001048 AS id, 'ASSET-60' AS device_no, '多参数监护仪（22号·备用）定位标签' AS device_name,
         19580082 AS dept_id, '设备科' AS dept_name, '设备科库房' AS location,
         5490000000000000048 AS equipment_id UNION ALL
  SELECT 5490000000000001049 AS id, 'ASSET-61' AS device_no, '共享轮椅（11号）定位标签' AS device_name,
         19580082 AS dept_id, '设备科' AS dept_name, '住院楼2F-走廊' AS location,
         5490000000000000049 AS equipment_id UNION ALL
  SELECT 5490000000000001050 AS id, 'ASSET-62' AS device_no, '共享轮椅（12号）定位标签' AS device_name,
         19580082 AS dept_id, '设备科' AS dept_name, '住院楼2F-走廊' AS location,
         5490000000000000050 AS equipment_id
) t
WHERE NOT EXISTS (SELECT 1 FROM biz_iot_device x WHERE x.id = t.id OR x.device_no = t.device_no);

COMMIT;

-- 回查（应各 50）：SELECT COUNT(*) FROM sys_equipment WHERE id BETWEEN 5490000000000000001 AND 5490000000000000050;
--                     SELECT COUNT(*) FROM biz_iot_device WHERE device_type='asset' AND id BETWEEN 5490000000000001001 AND 5490000000000001050;
