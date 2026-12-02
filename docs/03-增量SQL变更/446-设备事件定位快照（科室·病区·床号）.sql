-- 446-设备事件定位快照（科室·病区·床号）
--
-- 背景：biz_iot_event 原来只存 dept_id，告警推送/列表只带到「设备编号 + 床号」。
-- 同一科室下多个病区都有 07 床，护士收到「PUMP-04 · 07 床 管路阻塞」无法判断是哪个科、哪个病区，
-- 等找到床号时阻塞可能已经恶化。
--
-- 口径：告警落库时按在用绑定把病区/床号/科室名/病区名作为快照一并落列。
-- 快照理由同 biz_iot_device_bind：告警是瞬时事实，患者转科/转床或设备解绑后，
-- 历史告警仍要能回溯「当时挂在哪张床」，不事后跨模块反查当下绑定。
-- 老事件这些列为空，前端按「—」兜底展示，不做历史回填。

USE `hn_biz_his`;

ALTER TABLE `biz_iot_event`
    ADD COLUMN `ward_id`   bigint       DEFAULT NULL COMMENT '告警发生时病区ID快照' AFTER `dept_id`,
    ADD COLUMN `bed_no`    varchar(32)  DEFAULT NULL COMMENT '告警发生时床号快照' AFTER `ward_id`,
    ADD COLUMN `dept_name` varchar(64)  DEFAULT NULL COMMENT '归属科室名称快照' AFTER `bed_no`,
    ADD COLUMN `ward_name` varchar(64)  DEFAULT NULL COMMENT '病区名称快照' AFTER `dept_name`;

-- 核对：新列已带上，未绑定设备的告警定位列为空属正常
SELECT `device_no`, `dept_id`, `ward_id`, `bed_no`, `dept_name`, `ward_name`, `event_code`, `ts`
FROM `biz_iot_event`
ORDER BY `ts` DESC
LIMIT 20;
