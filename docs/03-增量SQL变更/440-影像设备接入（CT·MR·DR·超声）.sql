-- =====================================================================
-- 440 影像设备接入（CT / MR / DR / 超声）
--
-- 背景：HIS 医疗设备台账 sys_equipment 里 category=1 有 12 台影像设备、category=2 有 20 台
--       彩超（多普勒），检查设备排班表 biz_exam_device 也登记了 EX-CT01/02、EX-MR01/02、
--       EX-DR01、EX-US01——设备是有的，但一直没登记成"联网设备"，所以：
--         1) biz_iot_device 里没有 ct/mri/dr/ultrasound 类型的台账行，仿真侧按台账建池时建不出来；
--         2) 就算报文上来了，his-ms-iot 的 DeviceTypeSchema 里也没有这 4 类的字段映射，落 TDengine 会被跳过。
--   本脚本补两头：TDengine 建 4 张超级表 + MySQL 台账登记 7 台（2 CT / 2 MR / 1 DR / 2 彩超）。
--
-- 说明：子表仍由 USING ... TAGS 首写时自动创建，不需要预建；
--       台账行 enabled=1 后，仿真侧台账巡检（10 秒一轮）自动补建运行时并上线。
-- 回滚见 440-回滚.sql
-- =====================================================================

-- ---------- 一、TDengine：4 张超级表（iot_raw） ----------
-- 口径同 356：TAGS (device_no, device_type, dept_id)

CREATE STABLE IF NOT EXISTS iot_raw.st_ct (
  ts TIMESTAMP,
  kvp INT,
  ma INT,
  dose_mas DOUBLE,
  slice_count INT,
  progress_pct INT,
  studies_done INT,
  exam_ref NCHAR(64),
  room NCHAR(64)
) TAGS (device_no NCHAR(64), device_type NCHAR(32), dept_id BIGINT);

CREATE STABLE IF NOT EXISTS iot_raw.st_mri (
  ts TIMESTAMP,
  sequence NCHAR(32),
  channels INT,
  slice_count INT,
  gradient_temp_c DOUBLE,
  progress_pct INT,
  studies_done INT,
  exam_ref NCHAR(64),
  room NCHAR(64)
) TAGS (device_no NCHAR(64), device_type NCHAR(32), dept_id BIGINT);

CREATE STABLE IF NOT EXISTS iot_raw.st_dr (
  ts TIMESTAMP,
  kvp INT,
  exposure_mas DOUBLE,
  shot_count INT,
  exposure_ms INT,
  progress_pct INT,
  studies_done INT,
  exam_ref NCHAR(64),
  room NCHAR(64)
) TAGS (device_no NCHAR(64), device_type NCHAR(32), dept_id BIGINT);

CREATE STABLE IF NOT EXISTS iot_raw.st_ultrasound (
  ts TIMESTAMP,
  probe NCHAR(32),
  depth_mm INT,
  frame_rate DOUBLE,
  progress_pct INT,
  studies_done INT,
  exam_ref NCHAR(64),
  room NCHAR(64)
) TAGS (device_no NCHAR(64), device_type NCHAR(32), dept_id BIGINT);

-- ---------- 二、MySQL：biz_iot_device 登记联网设备 ----------
-- equipment_id 指向 sys_equipment 正本，location 与 biz_exam_device 的 room_name 对齐
USE `hn_biz_his`;

INSERT INTO `biz_iot_device`
    (`id`, `device_no`, `device_type`, `power_type`, `device_name`, `dept_id`, `dept_name`, `location`,
     `bed_no`, `equipment_id`, `bind_type`, `bind_id`, `fw_version`, `online`, `alarm_flag`,
     `enabled`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
     `create_by_id`, `update_by_id`)
VALUES
    (2126850000000000001, 'CT-01', 'ct', 'mains', '16排螺旋CT', 19580036, '放射科', 'CT1号机房',
     NULL, 3, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '影像设备接入：对应检查设备 EX-CT01、设备台账 16排螺旋CT', 1, 1),
    (2126850000000000002, 'CT-02', 'ct', 'mains', '超高端128排256层CT', 19580036, '放射科', 'CT2号机房',
     NULL, 1, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '影像设备接入：对应检查设备 EX-CT02、设备台账 超高端128排256层螺旋CT', 1, 1),
    (2126850000000000003, 'MR-01', 'mri', 'mains', '3.0T磁共振成像系统', 19580036, '放射科', 'MR1号机房',
     NULL, 4, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '影像设备接入：对应检查设备 EX-MR01、设备台账 3.0T磁共振成像系统', 1, 1),
    (2126850000000000004, 'MR-02', 'mri', 'mains', '1.5T磁共振成像系统', 19580036, '放射科', 'MR2号机房',
     NULL, 5, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '影像设备接入：对应检查设备 EX-MR02、设备台账 1.5T磁共振成像系统', 1, 1),
    (2126850000000000005, 'DR-01', 'dr', 'mains', '数字化X线摄影系统(DR)', 19580036, '放射科', 'DR1号诊室',
     NULL, 8, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '影像设备接入：对应检查设备 EX-DR01、设备台账 直接数字化X射线摄影系统', 1, 1),
    (2126850000000000006, 'US-01', 'ultrasound', 'mains', '全身彩色多普勒超声诊断仪', 19580037, '超声医学科', '超声3诊室',
     NULL, 14, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '影像设备接入：对应检查设备 EX-US01、设备台账 全身彩色多普勒超声诊断仪', 1, 1),
    (2126850000000000007, 'US-02', 'ultrasound', 'mains', '高档心脏彩超', 19580037, '超声医学科', '超声2诊室',
     NULL, 15, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '影像设备接入：设备台账 高档心脏彩超（ACUSON Sequoia）', 1, 1);

-- ---------- 三、代码侧配套（必须一起上） ----------
-- his-ms-iot 的 DeviceTypeSchema 需同步登记 ct/mri/dr/ultrasound 四类字段映射，
-- 否则报文上来了也会被判"未知类型"跳过落库（改完需重启 his-web 生效）。

