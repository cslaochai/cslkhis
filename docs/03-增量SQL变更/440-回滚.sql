-- =====================================================================
-- 440 回滚：影像设备接入（CT / MR / DR / 超声）
--
-- 只删本次登记的行；TDengine 超级表不删（删超级表会连带删掉已落的子表数据，
-- 确认没人再用这几类设备时再手工 DROP）。回滚后重启 his-web，仿真侧下一轮台账巡检自动下线。
-- =====================================================================

USE `hn_biz_his`;

DELETE FROM `biz_iot_device`
 WHERE `device_type` IN ('ct', 'mri', 'dr', 'ultrasound')
   AND `device_no` IN ('CT-01', 'CT-02', 'MR-01', 'MR-02', 'DR-01', 'US-01', 'US-02');

-- 如需彻底清理时序库（确认无业务依赖后手工执行）：
-- DROP STABLE IF EXISTS iot_raw.st_ct;
-- DROP STABLE IF EXISTS iot_raw.st_mri;
-- DROP STABLE IF EXISTS iot_raw.st_dr;
-- DROP STABLE IF EXISTS iot_raw.st_ultrasound;

