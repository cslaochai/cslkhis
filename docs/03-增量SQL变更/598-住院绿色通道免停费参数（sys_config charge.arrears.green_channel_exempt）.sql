-- =====================================================================
-- 598 住院绿色通道免停费（sys_config: charge.arrears.green_channel_exempt）
-- ---------------------------------------------------------------------
-- 背景：597 的欠费管控只有两条线（1 万提醒 / 2 万停费），对谁都一视同仁。
--       但胸痛 / 卒中 / 创伤三条绿色通道是「先救治、后付费」的病种：患者进院时家属往往
--       还在路上，等交钱就错过时间窗。这类患者在住院期间达线也不能停检查 / 检验 / 治疗，
--       也不能天天往医生站推催缴站内信——催缴对象本来就该是家属，不是躺在床上的患者。
-- 判定依据：绿色通道登记在 biz_emergency.green_channel（胸痛中心 / 卒中中心 / 创伤中心，
--       「无」与空值不算），急诊转住院时 biz_emergency.admission_id 回指入院记录，
--       故按 admission_id 精确命中，不需要时间窗、也不需要另建登记表。
--       代码侧口径：com.his.spi.service.GreenChannelFacadeService（端口）
--                   + his-ms-outpatient 的 GreenChannelFacadeServiceImpl（实现）
--                   + com.his.charge.support.ArrearsPolicySettings#greenChannelExempt（读参数）。
-- 缺省 1（开启）：绿色通道本来就是特事特办，缺省放行比缺省拦死更接近院方口径。
-- 幂等：按 config_key 判存在再插，重复执行不会撞 uk_config_key。
-- =====================================================================

INSERT INTO `sys_config` (`config_id`, `config_name`, `config_key`, `config_value`, `config_type`, `is_system`, `remark`,
                          `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000598001, '住院绿色通道免停费', 'charge.arrears.green_channel_exempt', '1', 1, 1,
       '绿色通道免停费（1-开启 0-关闭）；开启时胸痛 / 卒中 / 创伤中心转入的患者住院期间达线也不停费、不催缴',
       'sql598', '2026-12-21 10:00:00', 'sql598', '2026-12-21 10:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_config` WHERE `config_key` = 'charge.arrears.green_channel_exempt');

COMMIT;

-- =====================================================================
-- 回查
-- =====================================================================
-- 1) 参数是否落库
-- SELECT config_key, config_name, config_value, is_system FROM sys_config
--  WHERE config_key LIKE 'charge.arrears.%' ORDER BY config_key;
-- 期望 5 行：green_channel_exempt=1 / stop_classes=2,3,4 / stop_enabled=0 /
--            stop_line=20000.00 / warn_line=10000.00
--
-- 2) 当前在院患者里走绿色通道的有多少人（停费闸门对这些人一律放行）
-- SELECT e.green_channel, COUNT(DISTINCT a.admission_id) AS in_hospital_cnt
--   FROM biz_emergency e
--   JOIN biz_admission a ON a.admission_id = e.admission_id AND a.del_flag = 0 AND a.admit_status = 1
--  WHERE e.del_flag = 0 AND e.green_channel IN ('胸痛中心', '卒中中心', '创伤中心')
--  GROUP BY e.green_channel;
-- 期望：创伤 16 / 卒中 8 / 胸痛 7，合计 31 人（2026-12-21 实测，随在院人数浮动）
