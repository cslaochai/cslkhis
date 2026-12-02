-- 448-设备事件档案位置快照（全类型设备告警定位兜底）
--
-- 背景：447 把告警推给设备科后，定位仍只覆盖「绑了患者的设备」。
-- 备用泵、资产信标、冷链柜、气体终端、机器人、影像设备都没有患者绑定，
-- 告警只能显示到科室，护士/设备科不知道去哪个护士站、哪张床处理。
--
-- 口径：告警落库时把设备档案 biz_iot_device.location 作为快照写入（「消化内科 04床」「心血管内科护士站」）。
-- 有在用绑定的仍以绑定病区/床号为准，location 仅在前两者为空时用于展示。
-- 老事件该列为空，前端按「—」兜底，不做历史回填。

USE `hn_biz_his`;

ALTER TABLE `biz_iot_event`
    ADD COLUMN `location` varchar(128) DEFAULT NULL COMMENT '设备档案位置快照' AFTER `ward_name`;

-- 核对：新列已带上
SELECT `device_no`, `dept_name`, `ward_name`, `bed_no`, `location`, `event_code`, `ts`
FROM `biz_iot_event`
ORDER BY `ts` DESC
LIMIT 20;
