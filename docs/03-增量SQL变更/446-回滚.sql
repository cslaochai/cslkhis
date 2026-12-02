-- ============================================================
-- 446-回滚：撤掉设备事件定位快照列
-- 前置：后端 IotEvent 实体/VO/推送 payload 已移除 wardId/bedNo/deptName/wardName，再执行本脚本。
-- ============================================================
USE `hn_biz_his`;

ALTER TABLE `biz_iot_event`
    DROP COLUMN `ward_name`,
    DROP COLUMN `dept_name`,
    DROP COLUMN `bed_no`,
    DROP COLUMN `ward_id`;
