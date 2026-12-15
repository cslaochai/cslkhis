-- ----------------------------
-- 503-门诊治疗室工位与治疗项目工位归位
-- 2026-12-14
-- ----------------------------
-- 背景：治疗项目字典 sys_treatment_item 的 114 条项目不分执行工位——注射、输液、采血、
--       康复理疗、ICU 抢救全混在同一张下拉里，门诊治疗站只能开「静脉输液(每组)」，
--       与门诊输液站两套并存；字典里还躺着心肺复苏、电除颤、有创机械通气这类
--       门诊公共工位根本不执行的项目，因此治疗室这台子长期无人使用。
--
-- 处置：
--   1) 工位类别补 7-治疗室（Java 侧 OpdStationKindEnum.TREATMENT），并落一条门诊治疗室工位，
--      门诊工位派岗 / 排班字典即可选到（biz_opd_station.station_kind = 7）。
--   2) sys_treatment_item 新增 station_kind（可执行工位类别），114 条按项目归位：
--        3-输液室  静脉输液/留置针/PICC/CVC/化疗输注/输血
--        4-注射室  肌肉·皮下·静脉注射、头皮针、血糖监测、胰岛素泵
--        5-采血室  静脉采血、动脉采血
--        7-治疗室  换药、拆线、导管/造口/压疮维护、雾化、吸痰、氧疗、导尿、灌肠、鼻饲
--        9-其他    麻醉、清创缝合、各类穿刺、机械通气、心肺复苏/除颤/起搏、血液净化、
--                  康复理疗与中医、高压氧、体检项目
--      治疗站项目下拉与后端开单校验都按 7 收口，别的工位项目在治疗室开不出来。
--   3) 菜单 206 更名「门诊治疗室」并补 remark（菜单键 / 路由 / 权限码不动，前后端契约不变）。
--
-- 幂等：ADD COLUMN 重复执行报 Duplicate column name、ADD INDEX 报 Duplicate key name，
--       工位 INSERT 带 NOT EXISTS 守卫，UPDATE 均为按码值覆盖，属预期可重跑；
--       改前先 SHOW COLUMNS FROM sys_treatment_item 核对。
-- ----------------------------

ALTER TABLE `sys_treatment_item`
    ADD COLUMN `station_kind` tinyint COMMENT '可执行工位类别（1-总导诊 2-门诊分诊台 3-输液室 4-注射室 5-采血室 6-发药窗口 7-治疗室 9-其他）' AFTER `item_type`;

ALTER TABLE `sys_treatment_item`
    ADD INDEX `idx_station_kind` (`station_kind`);

-- 1) 输液室
UPDATE `sys_treatment_item`
SET `station_kind` = 3
WHERE `item_code` IN ('TR004', 'TR005', 'TR006', 'TR007', 'TR008', 'TR069', 'TR070',
                      'TR071', 'TR072', 'TR073', 'TR074');

-- 2) 注射室
UPDATE `sys_treatment_item`
SET `station_kind` = 4
WHERE `item_code` IN ('TR001', 'TR002', 'TR003', 'TR009', 'TR066', 'TR067', 'TR068');

-- 3) 采血室
UPDATE `sys_treatment_item`
SET `station_kind` = 5
WHERE `item_code` IN ('TR010', 'TR011');

-- 4) 治疗室：换药/拆线/导管与造口维护/雾化/吸痰/氧疗/导尿/灌肠/鼻饲等门诊处置
UPDATE `sys_treatment_item`
SET `station_kind` = 7
WHERE `item_code` IN ('TR012', 'TR013', 'TR014', 'TR015', 'TR016', 'TR021', 'TR022', 'TR023',
                      'TR024', 'TR025', 'TR026', 'TR027', 'TR028', 'TR029', 'TR061', 'TR062',
                      'TR063', 'TR064', 'TR065');

-- 5) 其余（麻醉/清创/穿刺/通气/抢救/血液净化/康复理疗/中医/高压氧/体检）归 9-其他：
--    这些项目不属于任何一个门诊公共工位，治疗室与注射室都开不出来。
UPDATE `sys_treatment_item`
SET `station_kind` = 9
WHERE `station_kind` IS NULL;

-- 门诊治疗室工位（编码全局唯一，已存在则跳过）
INSERT INTO `biz_opd_station`
(`id`, `station_code`, `station_name`, `station_kind`, `required_staff_type`, `shift_id`,
 `capacity`, `phone`, `sort_no`, `status`, `create_by`, `create_by_id`, `create_time`,
 `update_by`, `update_by_id`, `update_time`, `del_flag`, `remark`)
SELECT 2770000000000000106, 'OP-TREAT', '门诊治疗室', 7, 2, NULL,
       1, NULL, 55, 1, 'sql503', NULL, NOW(),
       'sql503', NULL, NOW(), 0, '换药/拆线/导管维护/雾化/导尿等门诊处置在岗护理'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `biz_opd_station` WHERE `station_code` = 'OP-TREAT');

-- 菜单更名（206 / 2012-2014 按钮名，menu_key、path、permission 一律不动）
UPDATE `sys_menu`
SET `menu_name`   = '门诊治疗室',
    `remark`      = '门诊治疗室：治疗室项目（换药·拆线·导管/造口维护·雾化·导尿等）登记、按次打卡执行与计费补记；注射/输液/采血分别走注射室、门诊输液站、采血室',
    `update_by`   = 'sql503',
    `update_time` = NOW()
WHERE `id` = 206;

UPDATE `sys_menu`
SET `menu_name`   = '门诊治疗室-新增',
    `update_by`   = 'sql503',
    `update_time` = NOW()
WHERE `id` = 2012;

UPDATE `sys_menu`
SET `menu_name`   = '门诊治疗室-修改',
    `update_by`   = 'sql503',
    `update_time` = NOW()
WHERE `id` = 2013;

UPDATE `sys_menu`
SET `menu_name`   = '门诊治疗室-删除',
    `update_by`   = 'sql503',
    `update_time` = NOW()
WHERE `id` = 2014;
