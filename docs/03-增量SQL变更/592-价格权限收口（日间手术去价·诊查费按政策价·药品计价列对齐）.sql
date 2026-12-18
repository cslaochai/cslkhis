-- 592-价格权限收口（日间手术准入目录去价格·诊查费按政策价重算）
--
-- 背景：价格只能从「价格管理」进出（finance:price:edit + 调价单 + 审批留痕）。
-- 本轮收口三处：
--   ① biz_day_surgery_item.standard_fee：医务科准入目录能改，且无任何计价读取 → 删列。
--      日间手术的术式费取自 sys_treatment_item.price（OperationChargeBiller），与本列无关。
--   ② biz_clinic_source.diagnosis_fee / biz_clinic_source_template.diagnosis_fee：
--      改为「按档位取政策价」的快照，存量按 sys_charge_policy_price（OPD_CONSULT）回填，
--      与价表对齐后再由服务端在排班落库时按档位重算。
--   ③ sys_drug.price 不再作计价列：计价统一读 retail_price（PriceMapper 已改），
--      这里把两列按 retail_price 对齐，避免历史数据两列不一致。
--
-- 幂等：UPDATE 全部按现状对齐；DROP 前先查列是否存在（MySQL 8 不支持 DROP COLUMN IF EXISTS）

-- ① 日间手术准入目录：删价格列（列已不存在则跳过本句）
SET @has_col := (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_day_surgery_item'
                   AND COLUMN_NAME = 'standard_fee');
SET @ddl := IF(@has_col > 0, 'ALTER TABLE `biz_day_surgery_item` DROP COLUMN `standard_fee`', 'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ② 号源 / 模板诊查费按档位对齐政策价（OPD_CONSULT 四档 1~4）
UPDATE `biz_clinic_source` s
    JOIN `sys_charge_policy_price` p
    ON p.`policy_code` = 'OPD_CONSULT' AND p.`tier_code` = COALESCE(s.`diagnosis_tier`, 1)
SET s.`diagnosis_fee` = p.`amount`,
    s.`diagnosis_tier` = COALESCE(s.`diagnosis_tier`, 1)
WHERE s.`del_flag` = 0;

-- 非出号岗位（护士/药师/技师等，staff_type <> 1）不出诊查费，金额归零（与 applyStaffType 口径一致）
UPDATE `biz_clinic_source`
SET `diagnosis_fee` = 0
WHERE `del_flag` = 0 AND `staff_type` <> 1;

UPDATE `biz_clinic_source_template` t
    JOIN `sys_charge_policy_price` p
    ON p.`policy_code` = 'OPD_CONSULT' AND p.`tier_code` = COALESCE(t.`diagnosis_tier`, 1)
SET t.`diagnosis_fee` = p.`amount`,
    t.`diagnosis_tier` = COALESCE(t.`diagnosis_tier`, 1)
WHERE t.`del_flag` = 0;

UPDATE `biz_clinic_source_template`
SET `diagnosis_fee` = 0
WHERE `del_flag` = 0 AND `staff_type` <> 1;

-- ③ 药品：price 不再作计价列，对齐到 retail_price（以 retail_price 为准）
UPDATE `sys_drug`
SET `price` = `retail_price`
WHERE `del_flag` = 0 AND `retail_price` IS NOT NULL AND (`price` IS NULL OR `price` <> `retail_price`);
