-- 446-医保付费·病组支付标准按 权重 × 费率 回填
--
-- 问题：634 个 2.0 组权重齐全（均值 1.9636），但 pay_standard 有 197 行 NULL、3.0 的 870 行全 NULL；
--       分组器命中这些组会在命中规则里写「权重与支付标准由统筹区医保局下发，当前未接入」，
--       与实际「结算金额已按 权重 × 费率 算出」相矛盾，页面上看着像没算钱。
-- 口径：支付标准 = 权重 × 费率，费率取 sys_config drg.rate（长沙市 2026 = 12000 元/权重）。
--       费率逐年调整，此列只作展示/对照用；结算与分组一律按 weight × 当期 rate 现算，不读本列。
-- 回查：SELECT version, COUNT(*) FROM biz_drg_group WHERE del_flag=0 AND pay_standard IS NULL;

SET NAMES utf8mb4;

UPDATE biz_drg_group
   SET pay_standard = ROUND(weight * 12000, 2),
       remark = CONCAT(IFNULL(remark, ''), '；446 按 12000 元/权重折算支付标准'),
       update_time = NOW()
 WHERE del_flag = 0 AND pay_standard IS NULL AND weight IS NOT NULL;

SELECT version, COUNT(*) total,
       SUM(pay_standard IS NULL) ps_null,
       MIN(pay_standard) mn, MAX(pay_standard) mx
  FROM biz_drg_group WHERE del_flag = 0 GROUP BY version;
