-- =====================================================================================
-- 668-床旁监护仪补真实床号（6 台绑在床位表里不存在的床，长期待机不出波形）
--
-- 问题：MON-01~MON-06 的 bed_no 写成 14/15/16/01/02/12，而院内床位号是「101-1」这种
--       房间-床位格式，sys_bed 里根本查不到这几张床。SimLab 按「床位有无在院患者」做门禁，
--       查不到 → 判成空床 → 这 6 台监护仪永远 IDLE：看板上不亮、没有心率血氧、没有波形，
--       而同一病区在院病人明明躺着。12 台 ICU 监护仪床号是对的（101-1 … 104-3），一直是好的。
--
-- 处理：把 6 台的床号改成各自病区当天的在用床位（bed_status=2），设备名、位置串一起改，
--       设备编号不变（MON-01~06），台账里的历史事件/里程不受影响。
-- 影响：仅 biz_iot_device 6 行（名称、location、bed_no 三列），不动床位、不动患者。
-- =====================================================================================

-- 消化内科一病区（原 14/15/16 床 → 101-1 / 101-2 / 101-3 床）
UPDATE biz_iot_device
SET device_name = '101-1床床旁监护仪', location = '消化内科一病区 101-1床', bed_no = '101-1'
WHERE device_no = 'MON-01' AND device_type = 'monitor';

UPDATE biz_iot_device
SET device_name = '101-2床床旁监护仪', location = '消化内科一病区 101-2床', bed_no = '101-2'
WHERE device_no = 'MON-02' AND device_type = 'monitor';

UPDATE biz_iot_device
SET device_name = '101-3床床旁监护仪', location = '消化内科一病区 101-3床', bed_no = '101-3'
WHERE device_no = 'MON-03' AND device_type = 'monitor';

-- 呼吸内科一病区（原 01/02 床 → 101-1 / 101-2 床）
UPDATE biz_iot_device
SET device_name = '101-1床床旁监护仪', location = '呼吸内科一病区 101-1床', bed_no = '101-1'
WHERE device_no = 'MON-04' AND device_type = 'monitor';

UPDATE biz_iot_device
SET device_name = '101-2床床旁监护仪', location = '呼吸内科一病区 101-2床', bed_no = '101-2'
WHERE device_no = 'MON-05' AND device_type = 'monitor';

-- 心血管内科一病区（原 12 床 → 101-1 床）
UPDATE biz_iot_device
SET device_name = '101-1床床旁监护仪', location = '心血管内科一病区 101-1床', bed_no = '101-1'
WHERE device_no = 'MON-06' AND device_type = 'monitor';

-- 核对：床号必须能在 sys_bed 里按「病区名 + 床号」查到在院患者，否则又是空转的一台
-- SELECT d.device_no, d.bed_no, b.bed_status, b.patient_id
-- FROM biz_iot_device d
-- LEFT JOIN sys_ward w ON d.location LIKE CONCAT(w.ward_name, ' %')
-- LEFT JOIN sys_bed b ON b.ward_id = w.ward_id AND b.bed_no = d.bed_no
-- WHERE d.device_type = 'monitor' ORDER BY d.device_no;
