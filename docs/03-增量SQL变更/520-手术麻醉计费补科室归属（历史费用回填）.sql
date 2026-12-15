-- =====================================================================
-- 520-手术麻醉计费补科室归属（历史费用回填）
-- 日期：2026-12-15
--
-- 问题：OperationChargeBiller 组装 FeeBookDTO 时没写 dept_id/dept_name，
--   麻醉费（AN001 全身 / AN002 椎管内 / AN003 神经阻滞 / AN004 局部）、
--   麻醉监护（AN006）、气管插管（AN007）、PACU 复苏（AN008）六类费用全部落成「无科室」。
--   结果是 BI 驾驶舱「近 30 日收入 TOP5 科室」里它们被合并成一个 ¥296,460 的
--   「未分配科室」，占 30 日收入 25.5%，把真实外科科室全挤到后面。
--
-- 处置：
--   ① 代码侧已改：billRecord/billPacu 入口取手术申请单快照，费用行写申请科室
--      （开单科室口径，与住院医嘱费用一致）。
--   ② 本脚本回填存量：费用行 → 记账行 biz_operation_charge_item → 手术申请单 biz_operation_apply，
--      取 apply_dept_id / apply_dept_name。
--
-- 影响面（执行前实测）：source_type=9 且 dept_id 为空的记录 = 966 行 / ¥296,460，
--   全部能回连到申请单（近 30 日 528 张申请单的 apply_dept_id 无空值）。
-- 幂等：只动 dept_id IS NULL 的行，重复执行不再改任何一行。
-- =====================================================================

SET NAMES utf8mb4;

-- ① 手术麻醉费用回填申请科室
UPDATE `biz_fee_record` f
JOIN `biz_operation_charge_item` ci ON ci.`id` = f.`source_id` AND ci.`del_flag` = 0
JOIN `biz_operation_apply` a ON a.`id` = ci.`apply_id` AND a.`del_flag` = 0
SET f.`dept_id` = a.`apply_dept_id`,
    f.`dept_name` = a.`apply_dept_name`,
    f.`update_by` = 'sql520',
    f.`update_time` = NOW()
WHERE f.`del_flag` = 0
  AND f.`source_type` = 9
  AND f.`dept_id` IS NULL
  AND a.`apply_dept_id` IS NOT NULL;

-- ② 有科室ID但名称为空串/空值的历史行，按科室字典补名（不动金额，只让柱子上有名字）
UPDATE `biz_fee_record` f
JOIN `sys_department` d ON d.`id` = f.`dept_id` AND d.`del_flag` = 0
SET f.`dept_name` = d.`dept_name`,
    f.`update_by` = 'sql520',
    f.`update_time` = NOW()
WHERE f.`del_flag` = 0
  AND f.`dept_id` IS NOT NULL
  AND (f.`dept_name` IS NULL OR TRIM(f.`dept_name`) = '');

-- 回查 1：应为 0 行
SELECT COUNT(*) AS still_missing
FROM `biz_fee_record` f
WHERE f.`del_flag` = 0 AND f.`source_type` = 9 AND f.`dept_id` IS NULL;

-- 回查 2：近 30 日 TOP5，与驾驶舱 BiMapper#deptTop 同一条 SQL
SELECT f.`dept_id` AS deptId,
       COALESCE(NULLIF(TRIM(MAX(f.`dept_name`)), ''), MAX(d.`dept_name`), '未分配科室') AS deptName,
       ROUND(SUM(f.`amount`), 2) AS amount
FROM `biz_fee_record` f
LEFT JOIN `sys_department` d ON d.`id` = f.`dept_id` AND d.`del_flag` = 0
WHERE f.`del_flag` = 0 AND f.`book_time` >= DATE_SUB(CURDATE(), INTERVAL 30 DAY)
GROUP BY f.`dept_id`
ORDER BY amount DESC
LIMIT 5;