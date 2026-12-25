-- =====================================================================
-- 665 下线检查模块内置模拟生成入口
-- ---------------------------------------------------------------------
-- HIS 不再提供服务端合成心电波形、生成模拟影像的接口；波形与影像只能来自
-- 真实设备推送或人工上传。历史业务行保留，仅清理模拟采集专用字典。
-- =====================================================================

DELETE FROM `sys_dict_data`
 WHERE `dict_type` = 'his_ecg_rhythm';

DELETE FROM `sys_dict_type`
 WHERE `dict_type` = 'his_ecg_rhythm';

COMMIT;

-- 回查：期望 0 行
-- SELECT COUNT(*) FROM sys_dict_type WHERE dict_type = 'his_ecg_rhythm';
-- SELECT COUNT(*) FROM sys_dict_data WHERE dict_type = 'his_ecg_rhythm';
