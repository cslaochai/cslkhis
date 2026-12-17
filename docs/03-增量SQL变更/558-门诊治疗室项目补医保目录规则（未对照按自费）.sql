-- =====================================================================
-- 558-门诊治疗室项目补医保目录规则（未对照按自费）
--
-- 背景：biz_yb_catalog_rule 原有 38 条规则里治疗室项目一条都没有；
--   治疗室 19 个项目中 17 个已对照国家医保目录（biz_yb_mapping item_type=2，甲类），
--   TR015 拆线(大) / TR016 拆线(小) 未对照。口径：
--   已对照且目录有甲乙类 → 按目录级别（1-甲 2-乙 3-丙）；
--   未对照 / 对照编码为空 → 0-自费（自付 100%、统筹 0），绝不借清创缝合等相近项目串换。
--
-- 幂等：uk_item_catalog_encounter 含 insurance_type，NULL 不判重，
--   统一用 NOT EXISTS(item_code + encounter_type + del_flag) 防重。
-- 说明：该表当前只做配置维护，结算链路不消费；补数据为目录完备，不改动现行结算。
-- =====================================================================

INSERT INTO biz_yb_catalog_rule (
  id, rule_no, item_code, item_name, catalog_type, encounter_type, insurance_type,
  self_pay_ratio, deductible, ceiling, pool_ratio, limit_flags,
  effective_date, expire_date, priority, status,
  create_by, update_by, del_flag, remark, create_by_id, update_by_id
)
SELECT
  (SELECT COALESCE(MAX(id), 0) FROM biz_yb_catalog_rule) + ROW_NUMBER() OVER (ORDER BY t.item_code),
  CONCAT('TR-RULE-', t.item_code, '-OPD'),
  t.item_code,
  t.item_name,
  CASE WHEN c.yb_code IS NOT NULL AND m.yb_code IS NOT NULL AND m.yb_code <> ''
            AND c.insurance_level IN (1, 2, 3)
       THEN c.insurance_level ELSE 0 END AS catalog_type,
  1 AS encounter_type,
  NULL AS insurance_type,
  CASE WHEN c.yb_code IS NOT NULL AND m.yb_code IS NOT NULL AND m.yb_code <> ''
            AND c.insurance_level IN (1, 2, 3)
       THEN CASE WHEN c.insurance_level = 3 THEN 100.00 WHEN c.insurance_level = 2 THEN 10.00 ELSE 0.00 END
       ELSE 100.00 END AS self_pay_ratio,
  0.00 AS deductible,
  CASE WHEN c.yb_code IS NOT NULL AND m.yb_code IS NOT NULL AND m.yb_code <> ''
            AND c.insurance_level IN (1, 2)
       THEN 999999.99 ELSE 0.00 END AS ceiling,
  CASE WHEN c.yb_code IS NOT NULL AND m.yb_code IS NOT NULL AND m.yb_code <> ''
       THEN CASE WHEN c.insurance_level = 1 THEN 80.00 WHEN c.insurance_level = 2 THEN 60.00 ELSE 0.00 END
       ELSE 0.00 END AS pool_ratio,
  0 AS limit_flags,
  '2026-01-01' AS effective_date,
  NULL AS expire_date,
  0 AS priority,
  1 AS status,
  'sql558' AS create_by,
  'sql558' AS update_by,
  0 AS del_flag,
  '治疗室项目按国家医保目录对照落类别；TR015/TR016 拆线未对照，按自费（目录外）' AS remark,
  1 AS create_by_id,
  1 AS update_by_id
FROM sys_treatment_item t
LEFT JOIN biz_yb_mapping m
       ON m.item_code = t.item_code AND m.item_type = 2
LEFT JOIN biz_yb_catalog c
       ON c.id = m.catalog_id
WHERE t.station_kind = 7
  AND t.del_flag = 0
  AND NOT EXISTS (
    SELECT 1 FROM biz_yb_catalog_rule r
    WHERE r.item_code = t.item_code
      AND r.encounter_type = 1
      AND r.del_flag = 0
  );

-- 回查（应 19 条：17 甲类 + 2 自费）
-- SELECT rule_no, item_code, item_name, catalog_type, self_pay_ratio, pool_ratio
-- FROM biz_yb_catalog_rule WHERE rule_no LIKE 'TR-RULE-%' ORDER BY item_code;