-- 444-医保付费·FK2 除颤器组补手术条件（修心梗支架误入除颤器组）
--
-- 现象：急性心梗 + 冠状动脉药物涂层支架置入（36.0601）被判进 FK2「伴心梗／心衰／休克的心脏除颤器及心室同步」，
--       权重 14.6094、应付 ¥175,312.80，实际费用 ¥45,124 —— 患者没装任何除颤器。
-- 根因：FK2 规则只有诊断侧 ZYZD in DI_FK2，没有手术侧；而 MDCF 内 FK2 排序（125）早于 FM3（133），
--       于是「主诊断是心梗」的病例全部被吸进高值外科组。
-- 改法：补手术侧，与 FK3 共用 OP_FK3（除颤器 / CRT 植入置换 18 个术式码）。
-- 顺带记录：库内另有 24 个 ADRG 同样是「手术类名称 + 纯诊断规则」（BB2/BB3/BB4/DC4/DH1/DH2/DH3/ID1/ID2/LA1/LA2/
--           MA1/NA2/OE1/OF2/RA1~RA4 等），它们的手术侧集合在 2.0 包里整体缺失，属同一类隐患，
--           需要逐个按官方术式表补 OP 集合后改成 and 规则，不在本次一刀切范围内。

SET NAMES utf8mb4;

UPDATE biz_drg_adrg
   SET adrg_rule = 'ZYZD in DI_FK2 and {ZYSS, QTSS} in OP_FK3',
       update_time = NOW(),
       remark = '444 补手术条件：诊断在 DI_FK2 且主/其他手术在 OP_FK3（除颤器/CRT）才命中'
 WHERE version = 'chs-drg-2.0' AND adrg_code = 'FK2' AND del_flag = 0;

-- 回查
SELECT adrg_code, adrg_name, adrg_rule,
       (SELECT COUNT(*) FROM biz_drg_set s WHERE s.version = 'chs-drg-2.0' AND s.set_code = 'OP_FK3'
          AND s.del_flag = 0 AND s.status = 1) AS op_fk3_rows
  FROM biz_drg_adrg
 WHERE version = 'chs-drg-2.0' AND adrg_code IN ('FK2', 'FK3') AND del_flag = 0;
