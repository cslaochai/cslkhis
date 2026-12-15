-- =====================================================================
-- 522-历史手术补记手术费（仅补在院未出院的手术，按级别价）
-- 日期：2026-12-15
--
-- 为什么只补"在院"的：已出院的住院，账单已经出过，事后往里塞一笔待结算费用会造成
--   账单明细与账单金额对不上——真实医院的规矩也是"已结算不可改，漏费走补记账审批"，
--   所以这批不补，留给病案质控/补记账流程，不去动已结算的账。
--
-- 补什么：近 30 日已完成（operation_status=3）、患者仍在院、尚无手术费记录的手术单，
--   按 OP_L{手术级别} 记一条手术费，同时补一条手术计费台账（biz_operation_charge_item），
--   台账是幂等键的所有者——不补台账，界面上点"补计"会再收一次钱。
--
-- 金额：以 sys_treatment_item（521 铺底价）为准，脚本里不写死价格。
-- 幂等：目标集合用 NOT EXISTS 排除已有手术费的手术单；id 段 8990000000…/8991000000… 专用于本脚本。
-- 回滚：见文件末尾。
-- =====================================================================

SET NAMES utf8mb4;

DROP TEMPORARY TABLE IF EXISTS `tmp_op_fee_backfill`;

CREATE TEMPORARY TABLE `tmp_op_fee_backfill` AS
SELECT op.`id`                       AS apply_id,
       op.`apply_no`                 AS apply_no,
       op.`admission_id`             AS admission_id,
       op.`patient_id`               AS patient_id,
       op.`patient_name`             AS patient_name,
       op.`apply_dept_id`            AS dept_id,
       op.`apply_dept_name`          AS dept_name,
       op.`surgeon_id`               AS doctor_id,
       op.`surgeon_name`             AS doctor_name,
       op.`operation_level`          AS operation_level,
       op.`operation_end_time`       AS book_time,
       t.`item_code`                 AS item_code,
       t.`item_name`                 AS item_name,
       t.`price`                     AS price,
       899000000000000000 + ROW_NUMBER() OVER (ORDER BY op.`id`) AS fee_id,
       899100000000000000 + ROW_NUMBER() OVER (ORDER BY op.`id`) AS ledger_id,
       CONCAT('FR', DATE_FORMAT(IFNULL(op.`operation_end_time`, NOW()), '%Y%m%d'),
              LPAD(90000 + ROW_NUMBER() OVER (ORDER BY op.`id`), 5, '0')) AS fee_no
FROM `biz_operation_apply` op
JOIN `biz_admission` a ON a.`admission_id` = op.`admission_id` AND a.`del_flag` = 0
JOIN `sys_treatment_item` t ON t.`item_code` = CONCAT('OP_L', op.`operation_level`)
                          AND t.`del_flag` = 0 AND t.`status` = 1
WHERE op.`del_flag` = 0
  AND op.`operation_status` = 3
  AND op.`operation_end_time` >= DATE_SUB(CURDATE(), INTERVAL 30 DAY)
  AND a.`discharge_time` IS NULL
  AND NOT EXISTS (SELECT 1 FROM `biz_fee_record` f
                  WHERE f.`source_type` = 9 AND f.`source_id` = op.`id`
                    AND f.`item_type` = 9 AND f.`del_flag` = 0);

SELECT COUNT(*) AS 待补台次, ROUND(SUM(price), 2) AS 待补金额 FROM `tmp_op_fee_backfill`;

-- ① 费用行（患者账单）
INSERT INTO `biz_fee_record`
(`id`, `fee_no`, `patient_id`, `patient_no`, `patient_name`, `encounter_type`, `encounter_id`, `encounter_no`,
 `dept_id`, `dept_name`, `doctor_id`, `doctor_name`, `item_type`, `item_code`, `item_name`, `unit`, `catalog_type`,
 `price`, `quantity`, `amount`, `fee_status`, `source_type`, `source_id`, `source_no`,
 `book_time`, `book_by_id`, `book_by_name`, `create_by`, `create_time`, `update_by`, `update_time`,
 `create_by_id`, `update_by_id`, `remark`)
SELECT d.`fee_id`, d.`fee_no`, d.`patient_id`, NULL, d.`patient_name`, 2, d.`admission_id`, NULL,
       d.`dept_id`, d.`dept_name`, d.`doctor_id`, d.`doctor_name`, 9, d.`item_code`, d.`item_name`, '次', 1,
       d.`price`, 1.00, d.`price`, 1, 9, d.`apply_id`, d.`apply_no`,
       d.`book_time`, d.`doctor_id`, d.`doctor_name`, 'sql522', NOW(), 'sql522', NOW(),
       0, 0,
       CONCAT('手术费补记（级别 ', d.`operation_level`, '，项目 ', d.`item_code`, '，申请单 ', d.`apply_no`, '）')
FROM `tmp_op_fee_backfill` d;

-- ② 手术计费台账（幂等键）
INSERT INTO `biz_operation_charge_item`
(`id`, `apply_id`, `apply_no`, `admission_id`, `patient_id`, `patient_no`, `patient_name`,
 `source_type`, `source_id`, `source_no`, `item_code`, `item_name`, `item_type`, `unit`,
 `quantity`, `price`, `amount`, `charge_status`, `fee_record_id`, `fee_no`, `remark`,
 `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT d.`ledger_id`, d.`apply_id`, d.`apply_no`, d.`admission_id`, d.`patient_id`, NULL, d.`patient_name`,
       3, d.`apply_id`, d.`apply_no`, d.`item_code`, d.`item_name`, 9, '次',
       1.00, d.`price`, d.`price`, 1, d.`fee_id`, d.`fee_no`,
       CONCAT('手术费补记（级别 ', d.`operation_level`, '）'),
       'sql522', NOW(), 'sql522', NOW(), 0, 0
FROM `tmp_op_fee_backfill` d;

DROP TEMPORARY TABLE IF EXISTS `tmp_op_fee_backfill`;

-- 回查 1：手术费合计（近 30 日，应与外科科室收入一起出现在驾驶舱）
SELECT COUNT(*) AS 手术费行数, ROUND(SUM(f.`amount`), 2) AS 手术费合计
FROM `biz_fee_record` f
WHERE f.`del_flag` = 0 AND f.`item_type` = 9 AND f.`book_time` >= DATE_SUB(CURDATE(), INTERVAL 30 DAY);

-- 回查 2：驾驶舱 TOP5（与 BiMapper#deptTop 同一条 SQL）
SELECT f.`dept_id` AS deptId,
       COALESCE(NULLIF(TRIM(MAX(f.`dept_name`)), ''), MAX(d.`dept_name`), '未分配科室') AS deptName,
       ROUND(SUM(f.`amount`), 2) AS amount
FROM `biz_fee_record` f
LEFT JOIN `sys_department` d ON d.`id` = f.`dept_id` AND d.`del_flag` = 0
WHERE f.`del_flag` = 0 AND f.`book_time` >= DATE_SUB(CURDATE(), INTERVAL 30 DAY)
GROUP BY f.`dept_id`
ORDER BY amount DESC
LIMIT 5;

-- =====================================================================
-- 回滚（谨慎：只删本脚本写入的 id 段）
-- DELETE FROM `biz_operation_charge_item` WHERE `id` BETWEEN 899100000000000001 AND 899100000000999999;
-- DELETE FROM `biz_fee_record`            WHERE `id` BETWEEN 899000000000000001 AND 899000000000999999;
-- =====================================================================