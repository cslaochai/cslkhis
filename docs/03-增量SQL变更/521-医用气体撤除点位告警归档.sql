-- =============================================================================
-- 521 医用气体：撤除点位的未闭环告警归档
-- -----------------------------------------------------------------------------
-- 背景：518 建的 37 个「科室级病区点位」（GAS-W-<科室内码>）在 520 按护理单元重建时被软删
--       （biz_iot_device.del_flag=1），但设备当天报出的 REGULATOR_FAULT 告警仍挂在旧编号上、
--       停在 handled_flag=0。后果有两个：
--         1) 告警中心出现「查设备体积表找不到」的告警行，运维点进去无从处置；
--         2) 大屏/统计的未闭环数被这批已不存在的点位撑大。
--       设备都不在台账里了，告警不可能被处理，只能归档为「已忽略」（不是「已处理」——
--       没人到现场确认过，回查时要能和人工处置分开）。
--
-- 口径：只动气体、只动未处理、只动「当前台账里查不到该编号（含软删）」的行；在册点位的告警一条不碰。
--
-- 幂等：条件里带 handled_flag=0，重复执行命中 0 行。
-- 回滚：
--   UPDATE biz_iot_event SET handled_flag=0, handle_by=NULL, handle_time=NULL, handle_remark=NULL
--    WHERE handle_by='system:pointRetired' AND ts >= '2026-12-16 00:00:00';
-- =============================================================================

UPDATE biz_iot_event e
LEFT JOIN biz_iot_device d
       ON d.device_no = e.device_no
      AND d.del_flag = 0
   SET e.handled_flag  = 2,
       e.handle_by    = 'system:pointRetired',
       e.handle_time  = NOW(),
       e.handle_remark = '点位已撤除（520 按护理单元重建），未闭环告警自动归档'
 WHERE e.device_type = 'gas'
   AND e.handled_flag = 0
   AND d.id IS NULL;

-- 执行后核对：应为 0
-- SELECT COUNT(*) FROM biz_iot_event e LEFT JOIN biz_iot_device d
--   ON d.device_no = e.device_no AND d.del_flag = 0
--  WHERE e.device_type='gas' AND e.handled_flag=0 AND d.id IS NULL;
