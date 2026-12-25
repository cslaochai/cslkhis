-- 659-公共工位挂归属科室.sql
-- 生成：2026-12-24（复跑安全）
-- 背景：工位（诊室/窗口）在原模型里不挂科室，导致「工位名=科室名」的条目与科室重复、
--       派岗也无法校验「人在不在他所属科室的窗口上」。
-- 对齐口径：WS/T 846.10—2024 号源排班 resourceSlot 必带 deptId；泉州市第三医院医技预约
--       系统招标参数要求诊室维护「可维护诊室编码、诊室名称、归属科室、排班模式」；
--       启东市人民医院叫号系统参数要求「诊间设置：诊间名称、房间号、科室」。
-- 本文件做三件事：
--   ① biz_opd_station 增 dept_id（可空=跨科公共工位）+ 普通索引
--   ② 16 条工位按实际归口回填归属科室
--   ③ 停用 3 条与科室同名/同在的冗余工位（OP-INFUSION / OP-INJECT / OP-TREAT）：
--      这三处的人本来就在 门诊输液室 / 门诊治疗室 这两个业务科室的排班里，
--      再建同名工位等于把同一个位置算两遍，派岗位次没有意义。
--      停用不硬删，历史派岗记录与快照保持可查。

-- ============ ① 加列 + 索引（幂等） ============
SET @has_col := (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_opd_station' AND COLUMN_NAME = 'dept_id');
SET @ddl := IF(@has_col = 0,
  'ALTER TABLE biz_opd_station ADD COLUMN dept_id bigint NULL COMMENT ''归属科室ID（空=跨科公共工位，如总导诊/分诊台/采血室）'' AFTER station_kind',
  'DO 0');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_opd_station' AND INDEX_NAME = 'idx_opd_station_dept');
SET @ddl := IF(@has_idx = 0,
  'ALTER TABLE biz_opd_station ADD INDEX idx_opd_station_dept (dept_id)',
  'DO 0');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

-- ============ ② 按归口回填归属科室 ============

-- 四个导诊台 → 门诊导诊台（导诊人员编制所在科室）
UPDATE biz_opd_station SET dept_id = 19580117, update_by = 'sql659', update_time = NOW()
 WHERE station_code IN ('OP-GUIDE', 'OP-GUIDE-2F', 'OP-GUIDE-3F', 'OP-GUIDE-4F');

-- 挂号收费窗口 → 门诊收费处
UPDATE biz_opd_station SET dept_id = 19580116, update_by = 'sql659', update_time = NOW()
 WHERE station_code IN ('OP-REG-1', 'OP-REG-2', 'OP-REG-3');

-- 取药窗口 → 门诊西药房
UPDATE biz_opd_station SET dept_id = 19580043, update_by = 'sql659', update_time = NOW()
 WHERE station_code IN ('OP-DRUG-1', 'OP-DRUG-2', 'OP-DRUG-3', 'OP-DRUG-4');

-- 冗余工位补科室后停用（留痕，不删）
UPDATE biz_opd_station SET dept_id = 19580114, status = 0, update_by = 'sql659', update_time = NOW()
 WHERE station_code IN ('OP-INFUSION', 'OP-INJECT');
UPDATE biz_opd_station SET dept_id = 19580115, status = 0, update_by = 'sql659', update_time = NOW()
 WHERE station_code = 'OP-TREAT';

-- 跨科公共位保持空科室（由护理部/门诊部统一派人，不属单一科室）
UPDATE biz_opd_station SET dept_id = NULL, update_by = 'sql659', update_time = NOW()
 WHERE station_code IN ('OP-TRIAGE', 'OP-BLOOD');
