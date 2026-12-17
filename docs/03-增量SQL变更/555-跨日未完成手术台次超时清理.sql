-- 555-跨日未完成手术台次超时清理
-- 背景：手术申请过了计划日期（12-15 / 12-16 等）仍停在「待排期 / 已排期 / 术前核对完成」，
--       在「手术器械清点」页显示为「待建单」，在排台总表里一直挂账。占用超时任务只回收「已占位未定版」的，
--       对过了计划日期的台次没有兜底。
-- 方案：一次性把计划开始时间早于今日零点、仍未完成的台次按「停台登记」口径作废：
--       operation_status=4（已取消），cancel_reason 写明「超期未执行（跨日自动作废）」，
--       取消人落系统定时任务（employee_id=1）。此后每天 00:20 由 OperationStaleExpireTrigger 定时兜底。
-- 影响：biz_operation_apply 更新 91 行（执行时实测）。

START TRANSACTION;

UPDATE biz_operation_apply
SET operation_status = 4,
    cancel_reason = '超期未执行（跨日自动作废）',
    cancel_doctor_id = 1,
    cancel_doctor_name = '系统定时任务',
    cancel_time = NOW(),
    update_by = 'sql555',
    update_by_id = 1,
    update_time = NOW()
WHERE del_flag = 0
  AND operation_status IN (0, 1, 2)
  AND planned_start_time IS NOT NULL
  AND planned_start_time < CURDATE();

COMMIT;