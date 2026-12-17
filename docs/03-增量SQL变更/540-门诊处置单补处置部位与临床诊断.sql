-- =====================================================================
-- 540-门诊处置单补处置部位与临床诊断
--
-- 背景：处置单只有「治疗项目」，护士照着"换药(中)"并不知道换哪个部位、
--   为什么换。真实医院的处置单/治疗申请单必写部位（左小腿、腹壁切口）
--   与临床诊断，这两项也是物价分档（小/中/大换药）的依据。
--
-- 幂等：ADD COLUMN 通过 information_schema 判重，重跑不报 1060。
-- =====================================================================

SET @db := DATABASE();

SET @sql := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `biz_treatment_apply` ADD COLUMN `body_part` varchar(100) NOT NULL DEFAULT '''' COMMENT ''处置部位'' AFTER `item_type`',
    'SELECT ''body_part 已存在，跳过''')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'biz_treatment_apply' AND COLUMN_NAME = 'body_part');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `biz_treatment_apply` ADD COLUMN `diagnosis` varchar(200) NOT NULL DEFAULT '''' COMMENT ''临床诊断'' AFTER `body_part`',
    'SELECT ''diagnosis 已存在，跳过''')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'biz_treatment_apply' AND COLUMN_NAME = 'diagnosis');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 跑完回查：
-- SELECT COLUMN_NAME, COLUMN_TYPE, COLUMN_COMMENT FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_treatment_apply'
--    AND COLUMN_NAME IN ('body_part','diagnosis');