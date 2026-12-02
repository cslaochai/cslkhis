-- =====================================================================
-- 450 生命支持与后勤设备接入（呼吸机 / 除颤 / 暖箱 / 灭菌 / 纯水 / 配电）
--
-- 背景：449 已把全院设备补进台账，但只有台账、没有遥测。本脚本把真正需要实时监控的
--       26 台设备登记为联网设备，并在 TDengine 建 6 张超级表。
--       只维护台账的设备（手术器械、病理、康复、计量器具）不在本脚本内。
--
-- 配套代码（必须一起上）：
--   his-ms-iot  DeviceTypeSchema     新增 respirator/defibrillator/incubator/sterilizer/water/power
--   his-common  IotEventCodeEnum     新增气道压/自检/超温/生物监测/电导率等 15 个事件码
--   cssimlab    6 个设备运行时        按台账自动建池后开始上报
-- 子表仍由 USING ... TAGS 首写自动创建，不预建。
-- =====================================================================

-- ---------- 一、TDengine：6 张超级表（iot_raw） ----------
-- 口径同 356：TAGS (device_no, device_type, dept_id)

CREATE STABLE IF NOT EXISTS iot_raw.st_respirator (
  ts TIMESTAMP,
  mode NCHAR(16),
  tidal_volume_ml INT,
  resp_rate INT,
  peep_cmh2o INT,
  fio2 INT,
  peak_pressure_cmh2o INT,
  o2_supply_kpa DOUBLE,
  minute_volume_l DOUBLE
) TAGS (device_no NCHAR(64), device_type NCHAR(32), dept_id BIGINT);

CREATE STABLE IF NOT EXISTS iot_raw.st_defibrillator (
  ts TIMESTAMP,
  self_test_ok BOOL,
  battery INT,
  pad_expiry_days INT,
  shock_count INT,
  standby BOOL
) TAGS (device_no NCHAR(64), device_type NCHAR(32), dept_id BIGINT);

CREATE STABLE IF NOT EXISTS iot_raw.st_incubator (
  ts TIMESTAMP,
  set_temp_c DOUBLE,
  skin_temp_c DOUBLE,
  humidity INT,
  o2_conc INT,
  door BOOL,
  running BOOL
) TAGS (device_no NCHAR(64), device_type NCHAR(32), dept_id BIGINT);

CREATE STABLE IF NOT EXISTS iot_raw.st_sterilizer (
  ts TIMESTAMP,
  phase NCHAR(24),
  temp_c DOUBLE,
  pressure_kpa DOUBLE,
  cycle_count INT,
  bi_result NCHAR(16),
  running BOOL
) TAGS (device_no NCHAR(64), device_type NCHAR(32), dept_id BIGINT);

CREATE STABLE IF NOT EXISTS iot_raw.st_water (
  ts TIMESTAMP,
  conductivity_us_cm DOUBLE,
  flow_lpm DOUBLE,
  chlorine_mgl DOUBLE,
  tank_pct INT,
  pump_on BOOL
) TAGS (device_no NCHAR(64), device_type NCHAR(32), dept_id BIGINT);

CREATE STABLE IF NOT EXISTS iot_raw.st_power (
  ts TIMESTAMP,
  mains_ok BOOL,
  load_pct INT,
  battery INT,
  cabinet_temp_c DOUBLE,
  runtime_min INT
) TAGS (device_no NCHAR(64), device_type NCHAR(32), dept_id BIGINT);

-- ---------- 二、MySQL：biz_iot_device 登记联网设备 ----------
-- equipment_id 先留空，执行后按 remark 里的 EQ 编码回填（见文件末尾 UPDATE）。
USE `hn_biz_his`;

INSERT INTO `biz_iot_device`
    (`id`, `device_no`, `device_type`, `power_type`, `device_name`, `dept_id`, `dept_name`, `location`,
     `bed_no`, `equipment_id`, `bind_type`, `bind_id`, `fw_version`, `online`, `alarm_flag`,
     `enabled`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
     `create_by_id`, `update_by_id`)
VALUES
    (2126850000000090001, 'VENT-01', 'respirator', 'mains_backup', '多功能呼吸机(高端)', 19580050, '重症医学科(ICU)', '住院楼6F-ICU 1床',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：ICU 有创通气，带后备电池（EQ033）', 1, 1),
    (2126850000000090002, 'VENT-02', 'respirator', 'mains_backup', '多功能呼吸机', 19580050, '重症医学科(ICU)', '住院楼6F-ICU 2床',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：ICU 有创通气，带后备电池（EQ034）', 1, 1),
    (2126850000000090003, 'VENT-03', 'respirator', 'mains_backup', '无创呼吸机', 19580003, '呼吸科', '呼吸科病区 3床',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：无创通气，CPAP/PSV 模式（EQ035）', 1, 1),
    (2126850000000090004, 'VENT-04', 'respirator', 'mains_backup', '转运呼吸机', 19580048, '急诊科', '急诊抢救室',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：院内转运与抢救，气源+电池双供（EQ036）', 1, 1),
    (2126850000000090005, 'ANES-01', 'respirator', 'mains', '麻醉机(高端)', 19580039, '麻醉科', '手术室3F 1号手术间',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：1号手术间固定麻醉机（EQ041）', 1, 1),
    (2126850000000090006, 'ANES-02', 'respirator', 'mains', '麻醉机(标准)', 19580039, '麻醉科', '手术室3F 2号手术间',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：2号手术间固定麻醉机（EQ042）', 1, 1),
    (2126850000000090007, 'DEF-01', 'defibrillator', 'mains_backup', '除颤监护仪', 19580048, '急诊科', '急诊抢救室',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：急诊抢救室除颤监护一体机（EQ057）', 1, 1),
    (2126850000000090008, 'AED-01', 'defibrillator', 'battery', '自动体外除颤器(AED)', 19580096, '门诊部', '门诊大厅',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：门诊大厅公共点位，电池自检（EQ058）', 1, 1),
    (2126850000000090009, 'INC-01', 'incubator', 'mains', '婴儿暖箱（1号）', 19580028, '新生儿科', 'NICU 1号暖箱',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：NICU 长住暖箱（EQ145）', 1, 1),
    (2126850000000090010, 'INC-02', 'incubator', 'mains', '婴儿暖箱（2号）', 19580028, '新生儿科', 'NICU 2号暖箱',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：NICU 长住暖箱（EQ146）', 1, 1),
    (2126850000000090011, 'WARM-01', 'incubator', 'mains', '辐射保暖台', 19580028, '新生儿科', 'NICU 复苏台',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：新生儿复苏与抢救保暖（EQ147）', 1, 1),
    (2126850000000090012, 'STER-01', 'sterilizer', 'mains', '压力蒸汽灭菌器（1.2立方）', 19580094, '消毒供应中心', 'CSSD 灭菌间',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：高温蒸汽灭菌，大容积（EQ111）', 1, 1),
    (2126850000000090013, 'STER-02', 'sterilizer', 'mains', '压力蒸汽灭菌器（0.8立方）', 19580094, '消毒供应中心', 'CSSD 灭菌间',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：高温蒸汽灭菌（EQ112）', 1, 1),
    (2126850000000090014, 'STER-03', 'sterilizer', 'mains', '低温等离子灭菌器', 19580094, '消毒供应中心', 'CSSD 灭菌间',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：腔镜等热敏器械灭菌（EQ113）', 1, 1),
    (2126850000000090015, 'STER-04', 'sterilizer', 'mains', '环氧乙烷灭菌器', 19580094, '消毒供应中心', 'CSSD 灭菌间',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：一次性耗材与内镜灭菌（EQ114）', 1, 1),
    (2126850000000090016, 'ENDO-01', 'sterilizer', 'mains', '内镜清洗消毒机（1号）', 19580004, '消化内科', '内镜中心 洗消间1',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：胃肠镜洗消追溯（EQ117）', 1, 1),
    (2126850000000090017, 'ENDO-02', 'sterilizer', 'mains', '内镜清洗消毒机（2号）', 19580004, '消化内科', '内镜中心 洗消间2',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：胃肠镜洗消追溯（EQ118）', 1, 1),
    (2126850000000090018, 'WATER-01', 'water', 'mains', '医用纯水系统（透析用水）', 19580008, '肾内科', '血透室 水处理间',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：透析用水制备，电导率重点监控（EQ122）', 1, 1),
    (2126850000000090019, 'WATER-02', 'water', 'mains', '医用纯水系统（供应室）', 19580094, '消毒供应中心', 'CSSD 水处理间',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：清洗用水制备（EQ123）', 1, 1),
    (2126850000000090020, 'WATER-03', 'water', 'mains', '医用纯水系统（检验）', 19580035, '医学检验科', '检验科 水处理间',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：检验分析用水（EQ124）', 1, 1),
    (2126850000000090021, 'PWR-01', 'power', 'mains_backup', 'UPS不间断电源（80kVA）', 19580081, '信息科', '信息中心机房',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：机房与关键设备后备供电（EQ128）', 1, 1),
    (2126850000000090022, 'PWR-02', 'power', 'mains', '柴油发电机组（400kW）', 19580082, '设备科', '配电房',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：市电中断应急供电（EQ129）', 1, 1),
    (2126850000000090023, 'PWR-03', 'power', 'mains', '低压配电柜', 19580082, '设备科', '住院楼 低压配电室',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：住院楼低压配电（EQ130）', 1, 1),
    (2126850000000090024, 'BLOOD-01', 'coldchain', 'mains', '血液冷藏箱（4℃）', 19580040, '输血科', '输血科 储血冰箱',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：全血与红细胞 4℃ 储存（EQ137）', 1, 1),
    (2126850000000090025, 'BLOOD-02', 'coldchain', 'mains', '血小板振荡保存箱（22℃）', 19580040, '输血科', '输血科 血小板保存箱',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：血小板 22℃ 恒温振荡（EQ138）', 1, 1),
    (2126850000000090026, 'BLOOD-03', 'coldchain', 'mains', '血浆解冻箱（37℃）', 19580040, '输血科', '输血科 血浆解冻室',
     NULL, NULL, 'none', NULL, '1.0.4', 0, 0, 1, 'admin', NOW(), 'admin', NOW(), 0,
     '智能设备接入：冰冻血浆 37℃ 解冻（EQ139）', 1, 1);

-- ---------- 三、回填设备台账正本 ----------
-- remark 里带 EQ 编码，按设备号回填 equipment_id；迁移/重置后重跑一次即可。
-- UPDATE `biz_iot_device` i JOIN `sys_equipment` e
--   ON i.remark LIKE CONCAT('%(', e.equipment_code, '%)')
--   SET i.equipment_id = e.id WHERE i.device_type IN
--   ('respirator','defibrillator','incubator','sterilizer','water','power') AND i.del_flag = 0;
