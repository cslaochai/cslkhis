-- 509-慢病长处方病种留痕
-- 背景：长处方原本只校验「患者有任一有效慢病档案」，处方上不记到底是按哪个病种开的。
-- 结果：认定了高血压也能按高脂血症开 90 天，且审方、发药、点评、统计都无法按病种追溯。
-- 口径：两列由服务端在开方时按命中的认定档案回填，前端不传、不可改；非长处方行留 NULL。

ALTER TABLE `biz_prescription`
  ADD COLUMN `long_prescription_disease_code` varchar(32) DEFAULT NULL COMMENT '长处方慢病病种编码（ICD-10，按认定档案回填）' AFTER `long_prescription_days`,
  ADD COLUMN `long_prescription_disease_name` varchar(100) DEFAULT NULL COMMENT '长处方慢病病种名称（认定档案快照）' AFTER `long_prescription_disease_code`;
