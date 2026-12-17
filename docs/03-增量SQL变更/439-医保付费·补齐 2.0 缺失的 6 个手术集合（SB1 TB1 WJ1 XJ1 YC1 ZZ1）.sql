-- =====================================================================================
-- 439-医保付费·补齐 2.0 分组方案缺失的 6 个手术集合（SB1/TB1/WJ1/XJ1/YC1/ZZ1）
-- -------------------------------------------------------------------------------------
-- 问题（页面「方案 chs-drg-2.0 有 3 项口径提示」第 1 条）：
--   2.0 的 ADRG 规则里 6 个 ADRG 引用了 OP_SB1 / OP_TB1 / OP_WJ1 / OP_XJ1 / OP_YC1 / OP_ZZ1，
--   但这 6 张手术表从未随基线导入 biz_drg_set：
--     SB1 全身性感染疾病的手术      = ZYSS in OP_SB1
--     TB1 精神病患者的手术          = ZYSS in OP_TB1
--     WJ1 烧伤相关其他手术          = ZYSS in OP_WJ1
--     XJ1 其他接触健康服务的诊断伴手术操作 = ZYSS in OP_XJ1
--     YC1 HIV相关疾病的手术         = ZYSS in OP_YC1
--     ZZ1 多发性重要创伤无手术      = ZYSS in OP_ZZ1
--   规则里的 in 引用了不存在的集合 → 恒判假 → 这 6 个 ADRG 永远拿不到病例（感染/精神/烧伤/HIV/多发伤
--   患者做了手术也只会落到「未入组」或别的 ADRG），同时装载体检把 6 个集合名报成口径提示。
--
-- 修法（依据：国家医保局 CHS-DRG 3.0 版对同名同义 ADRG 的官方写法）：
--   ① SB1/TB1/XJ1/YC1 —— 3.0 官方就写成「该 MDC 任一手术」= ZYSS in OP_ALL，本 SQL 同口径改写；
--      OP_ALL 不引外部码表，由本版本已导入的各 ADRG 手术表并集生成（2.0 认得的手术全在其中，10116 个码）。
--   ② WJ1 —— 3.0 官方保留了独立手术表 OP_WJ1（218 个码），2.0 该表未随基线导入，这里从 3.0 官方表复制，
--      remark 标注来源，不冒充 2.0 原始表。
--   ③ ZZ1 —— 3.0 官方规则是恒真 1（「多发性重要创伤无手术」靠前序 ZB1/ZC1/ZD1/ZJ1 先拦截手术病例，
--      剩下的落这一档），本 SQL 同口径改写，不再引用不存在的 OP_ZZ1。
--
-- 影响面：只改 6 条 ADRG 规则 + 新增 2 个集合（OP_ALL 10116 行、OP_WJ1 218 行）。
--        不新增/删除 ADRG、DRG 细分组，不改权重与支付标准，不动方案头的 rule_source/verified。
-- 执行后：需要重新装载方案快照（页面「重载方案」或重启服务），缺失集合提示才会消失。
-- 幂等：集合用 INSERT IGNORE（唯一键 uk_set_icd = set_code+icd_code+version+del_flag），
--      规则 UPDATE 带原值条件，重复执行只影响 0 行。
-- =====================================================================================

-- ---------- 1) OP_ALL：2.0 各 ADRG 手术表并集（本版本认可的"任一手术"全集） ----------
SET @id_op_all := 30300000;
INSERT IGNORE INTO biz_drg_set
    (id, set_code, icd_code, icd_name, set_type, version, status,
     create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT (@id_op_all := @id_op_all + 1), 'OP_ALL', t.icd_code, t.icd_name, 'OP', 'chs-drg-2.0', 1,
       'sql439', NOW(), 'sql439', NOW(), 0, '2.0 各 ADRG 手术表并集（sql439 生成，用于"任一手术"判定）', 0, 0
FROM (SELECT icd_code, MIN(icd_name) AS icd_name
      FROM biz_drg_set
      WHERE version = 'chs-drg-2.0' AND del_flag = 0 AND set_type = 'OP'
      GROUP BY icd_code) t
ORDER BY t.icd_code;

-- ---------- 2) OP_WJ1：取自 3.0 官方手术表（2.0 该表未随基线导入） ----------
SET @id_op_wj1 := 30350000;
INSERT IGNORE INTO biz_drg_set
    (id, set_code, icd_code, icd_name, set_type, version, status,
     create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT (@id_op_wj1 := @id_op_wj1 + 1), 'OP_WJ1', s.icd_code, s.icd_name, 'OP', 'chs-drg-2.0', 1,
       'sql439', NOW(), 'sql439', NOW(), 0, '取自 3.0 官方手术表（2.0 烧伤其他手术表未随基线导入）', 0, 0
FROM biz_drg_set s
WHERE s.version = '3.0' AND s.set_code = 'OP_WJ1' AND s.del_flag = 0
ORDER BY s.icd_code;

-- ---------- 3) 改写 6 条 ADRG 规则（带原值条件，可重复执行） ----------
UPDATE biz_drg_adrg SET adrg_rule = 'ZYSS in OP_ALL', update_by = 'sql439', update_time = NOW()
WHERE version = 'chs-drg-2.0' AND del_flag = 0 AND adrg_code IN ('SB1', 'TB1', 'XJ1', 'YC1')
  AND adrg_rule IN ('ZYSS in OP_SB1', 'ZYSS in OP_TB1', 'ZYSS in OP_XJ1', 'ZYSS in OP_YC1');

-- WJ1 规则原文本来就是 ZYSS in OP_WJ1，缺的是集合本身（第 2 步已补），规则不必改

UPDATE biz_drg_adrg SET adrg_rule = '1', update_by = 'sql439', update_time = NOW()
WHERE version = 'chs-drg-2.0' AND del_flag = 0 AND adrg_code = 'ZZ1' AND adrg_rule = 'ZYSS in OP_ZZ1';

-- ---------- 4) 回查 ----------
SELECT '集合行数' AS item, set_code, COUNT(*) AS n
FROM biz_drg_set
WHERE version = 'chs-drg-2.0' AND del_flag = 0 AND set_code IN ('OP_ALL', 'OP_WJ1')
GROUP BY set_code;

SELECT adrg_code, adrg_name, adrg_rule, update_by
FROM biz_drg_adrg
WHERE version = 'chs-drg-2.0' AND del_flag = 0 AND adrg_code IN ('SB1', 'TB1', 'WJ1', 'XJ1', 'YC1', 'ZZ1')
ORDER BY adrg_code;

-- ---------- 回滚段（如需还原，执行以下 4 句；集合行保留不影响入组，可另 DELETE） ----------
-- UPDATE biz_drg_adrg SET adrg_rule='ZYSS in OP_SB1' WHERE version='chs-drg-2.0' AND adrg_code='SB1';
-- UPDATE biz_drg_adrg SET adrg_rule='ZYSS in OP_TB1' WHERE version='chs-drg-2.0' AND adrg_code='TB1';
-- UPDATE biz_drg_adrg SET adrg_rule='ZYSS in OP_XJ1' WHERE version='chs-drg-2.0' AND adrg_code='XJ1';
-- UPDATE biz_drg_adrg SET adrg_rule='ZYSS in OP_YC1' WHERE version='chs-drg-2.0' AND adrg_code='YC1';
-- UPDATE biz_drg_adrg SET adrg_rule='ZYSS in OP_ZZ1' WHERE version='chs-drg-2.0' AND adrg_code='ZZ1';