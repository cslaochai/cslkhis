-- 445-医保付费·清理历史空壳与演示预判行
--
-- 清理对象（软删，可还原）：
--   biz_medpay_settle：settle_time < '2026-12-16' 的 9 条 —— 4 条 DIP 演示单（0 明细 0 费用）、
--     罗玥/张梓阳/田燕/赵荷琼（权重与应付均为 null，当年未接分组器）、段荷秋（空壳账单算出满额应付 45,548.40）。
--   biz_case_appeal：9 条特例单议全部引用上述旧行，一并软删，避免悬空引用。
-- 保留：442 造的 8 例全链路真实病例（SB20261216101~108）。
-- 还原：UPDATE biz_medpay_settle SET del_flag = 0 WHERE settle_time < '2026-12-16 00:00:00';
--       UPDATE biz_case_appeal   SET del_flag = 0;
-- 备份：workspace/_backup_medpay_cleanup.json

SET NAMES utf8mb4;

UPDATE biz_case_appeal SET del_flag = 1, update_time = NOW() WHERE del_flag = 0;

UPDATE biz_medpay_settle SET del_flag = 1, update_time = NOW()
 WHERE del_flag = 0 AND settle_time < '2026-12-16 00:00:00';

-- 回查：应剩 8 条（442 的 SB20261216101~108）
SELECT COUNT(*) AS remain_settle,
       SUM(insurance_amount) AS total_insurance,
       SUM(actual_amount)    AS total_actual,
       SUM(profit_amount)    AS total_profit
  FROM biz_medpay_settle WHERE del_flag = 0;

SELECT COUNT(*) AS remain_appeal FROM biz_case_appeal WHERE del_flag = 0;
