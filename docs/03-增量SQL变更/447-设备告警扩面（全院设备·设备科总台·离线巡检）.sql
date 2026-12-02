-- 447-设备告警扩面（全院设备·设备科总台·离线巡检）
--
-- 无表结构变更：本次只改「告警怎么产生、推给谁」，事件码走 Java 枚举 IotEventCodeEnum，
-- 新增 DEVICE_OFFLINE（设备离线）/ SIGNAL_WEAK（定位信号弱）/ POSITION_UNKNOWN（位置未知）三码。
--
-- 1) 事件归属：原来只有患者在用绑定才落 dept_id，资产信标/离院设备的告警 dept_id 恒为 NULL，
--    按科室过滤的告警列表整类丢失。现在无绑定时回落到设备档案 biz_iot_device.dept_id。
-- 2) 推送分两条链路：
--    · 使用科室（绑定科室优先，其次档案归属）——护士站要知道「我这台泵出事了」；
--    · 设备科总台（0 号广播 key）——当前岗位 role_code='10049'（设备与供应室管理员）才订阅；
--      设备/资产故障类事件（离线/出区/弱信号/温度/压力/电池…）都推，患者状态类
--      （BED_EXIT / VITAL_* / MATCH_LOST）不推，避免设备科被护理事件刷屏。
-- 3) 心跳巡检：IotDeviceWatchTask 每 60 秒按最新遥测 ts 反推在线状态——
--    资产标签 120 秒、其余设备 180 秒无新采样判离线；资产 rssi < -85 判弱信号；在线但无 area 判位置未知。
--    同设备同码 30 分钟内只落一条事件；最后上报超过 24 小时的按「未接入」豁免，不刷屏。
-- 4) 开关：his.iot.watch-enabled（默认 true）。联调期只接了一两类设备时可关。
-- 5) 告警定位兜底：绑患者取绑定病区/床号；没绑患者的设备（备用泵、资产标签）取档案
--    biz_iot_device.location（如「消化内科 04床」「心血管内科护士站」）随告警推送，
--    前端在无结构化床号时显示。locationText 不落库（@TableField(exist=false)），无 DDL。

-- 核对 1：近一日事件码分布（应能看到 DEVICE_OFFLINE / OUT_OF_AREA 等，而不是只有输液泵码）
SELECT `event_code`, COUNT(*) AS cnt
FROM `biz_iot_event`
WHERE `ts` >= NOW() - INTERVAL 1 DAY
GROUP BY `event_code`
ORDER BY cnt DESC;

-- 核对 2：设备科角色编码（订阅总台靠它）
SELECT `role_code`, `role_name`, `data_scope`
FROM `sys_role`
WHERE `role_code` = '10049';
