-- 542 医保对照补 item_id（541 重挂时只按编码挂、item_id 写 0，字典项目统计与页面 JOIN 不上）
-- 背景：biz_yb_mapping 对「字典项目」的匹配键是 (item_type, item_id)，item_id=0 只适用于
--   6-账单项目（无字典主键）与 2-虚拟费用行（ZCF/GHF）。541 按编码重挂时统一写了 0，
--   导致检验项目对照率显示 0/118、列表也不回显码。本文件按院内编码把 item_id 补回字典主键。
-- 回滚：bak_yb_mapping_542

START TRANSACTION;

DROP TABLE IF EXISTS bak_yb_mapping_542;
CREATE TABLE bak_yb_mapping_542 LIKE biz_yb_mapping;
INSERT INTO bak_yb_mapping_542 SELECT * FROM biz_yb_mapping WHERE del_flag = 0;

-- 检验项目
UPDATE biz_yb_mapping m
JOIN sys_laboratory_item l
  ON CONVERT(l.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
   = CONVERT(m.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
 AND l.del_flag = 0
SET m.item_id = l.id
WHERE m.item_type = 3 AND m.item_id = 0 AND m.del_flag = 0;

-- 诊疗项目（含虚拟费用行：ZCF/GHF 在 sys_treatment_item 里也有编码，能对上就补，对不上保持 0）
UPDATE biz_yb_mapping m
JOIN sys_treatment_item t
  ON CONVERT(t.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
   = CONVERT(m.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
 AND t.del_flag = 0
SET m.item_id = t.id
WHERE m.item_type = 2 AND m.item_id = 0 AND m.del_flag = 0;

-- 自检：仍是 0 的只剩纯虚拟费用行与账单项目
SELECT item_type, COUNT(*) AS n, SUM(item_id = 0) AS zero_id
FROM biz_yb_mapping WHERE del_flag = 0 GROUP BY item_type ORDER BY item_type;

COMMIT;
