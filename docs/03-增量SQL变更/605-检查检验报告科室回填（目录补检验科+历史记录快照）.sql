-- =============================================================================
-- 605 检查检验报告科室回填（目录补检验科 + 历史记录快照）
--
-- 背景：8 个体检附加检验项目（900001~900008）目录 dept_id 为空，历史检验记录继承落空，
--       报告单「检验科室」打印为「-」。检查目录 dept_id 齐备，仅个别探针/夹具仿真行无目录归属。
-- 范围：
--   1. sys_laboratory_item 空 dept_id 补挂医学检验科（19580035）；
--   2. biz_laboratory_record 科室快照按目录回填（ID + 名称）；
--   3. biz_inspection_record 科室名称按科室主数据/目录回填；
--       无目录归属的探针/夹具仿真行保持空值，不强行兜底。
-- 不动列定义、不动状态码值。
-- =============================================================================

SET NAMES utf8mb4;

-- 1. 检验项目目录：空 dept_id 统一挂医学检验科
UPDATE `sys_laboratory_item`
SET `dept_id` = 19580035
WHERE `del_flag` = 0
  AND `dept_id` IS NULL;

-- 2. 历史检验记录：按项目目录回填检验科室 ID 与名称
UPDATE `biz_laboratory_record` r
JOIN `sys_laboratory_item` i ON r.`laboratory_item_id` = i.`id`
JOIN `sys_department` d ON i.`dept_id` = d.`id`
SET r.`laboratory_dept_id` = i.`dept_id`,
    r.`laboratory_dept_name` = d.`dept_name`
WHERE r.`del_flag` = 0
  AND (r.`laboratory_dept_id` IS NULL OR r.`laboratory_dept_name` IS NULL OR r.`laboratory_dept_name` = '');

-- 3. 历史检查记录：科室 ID 已有、名称缺失的按主数据回填；ID 缺失的按项目目录回填
UPDATE `biz_inspection_record` r
JOIN `sys_department` d ON r.`inspection_dept_id` = d.`id`
SET r.`inspection_dept_name` = d.`dept_name`
WHERE r.`del_flag` = 0
  AND r.`inspection_dept_id` IS NOT NULL
  AND (r.`inspection_dept_name` IS NULL OR r.`inspection_dept_name` = '');

UPDATE `biz_inspection_record` r
JOIN `sys_inspection_item` i ON r.`inspection_item_id` = i.`id`
JOIN `sys_department` d ON i.`dept_id` = d.`id`
SET r.`inspection_dept_id` = i.`dept_id`,
    r.`inspection_dept_name` = d.`dept_name`
WHERE r.`del_flag` = 0
  AND (r.`inspection_dept_id` IS NULL OR r.`inspection_dept_name` IS NULL OR r.`inspection_dept_name` = '');

-- 回查：报告单两类记录不应再有「ID 与名称同时为空」的行（探针/夹具仿真行除外）
SELECT 'laboratory' AS src, COUNT(*) AS missing_dept
FROM `biz_laboratory_record`
WHERE `del_flag` = 0
  AND (`laboratory_dept_id` IS NULL OR `laboratory_dept_name` IS NULL OR `laboratory_dept_name` = '')
UNION ALL
SELECT 'inspection', COUNT(*)
FROM `biz_inspection_record`
WHERE `del_flag` = 0
  AND (`inspection_dept_id` IS NULL OR `inspection_dept_name` IS NULL OR `inspection_dept_name` = '');
