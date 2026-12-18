-- ---------------------------------------------------------------------------
-- 599 出院标准纠正：多发伤独立标准 + 股骨颈骨折系列挂接
-- 背景：598 铺底时把「骨科切口/内固定」那套标准（SD-S72，ICD S72）挂到了
--       多发伤路径 LP-JZW-102 的末节点，而多发伤 ICD 是 S09、临床关注的是
--       多脏器功能与各部位损伤处理，不是切口与内固定。S72 标准的正确归属是
--       股骨颈骨折/老年髋部骨折路径（LP-GK-101 系列、LP-LNK-104 系列）。
-- 口径：一个病种一份标准；路径末节点 criteria_code 指病种码；路径文本按病种写。
-- 影响：新增 SD-S09 标准 6 项；改 3 条多发伤路径文本 + 6 条骨科路径文本；
--       重挂 9 条路径末节点（LP-JZW-102 由 SD-S72 改为 SD-S09）。
-- ---------------------------------------------------------------------------

-- 1. 多发伤 SD-S09 出院标准 6 项
INSERT INTO `biz_discharge_criteria`
(`id`, `criteria_code`, `criteria_name`, `disease_code`, `icd10_prefix`, `pathway_code`, `item_type`,
 `threshold_json`, `is_required`, `dept_scope`, `version`, `status`, `sort_no`,
 `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
VALUES
(2412180000000000051, 'PT_VITAL_48H', '生命体征稳定≥48小时（心率、血压、呼吸、血氧）', 'SD-S09', 'S09', '', 1,
 '{"hours":48,"source":"nursing_vital"}', 1, '', '1', 1, 1,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000052, 'PT_ORGAN_STABLE', '各脏器功能稳定，无需 ICU 级持续监护与生命支持', 'SD-S09', 'S09', '', 7,
 NULL, 1, '', '1', 1, 2,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000053, 'PT_BLEED_STOP', '各部位损伤处理后无活动性出血、无继发感染', 'SD-S09', 'S09', '', 7,
 NULL, 1, '', '1', 1, 3,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000054, 'PT_NUTRITION', '可自主进食或肠内营养耐受，无需静脉营养支持', 'SD-S09', 'S09', '', 7,
 NULL, 0, '', '1', 1, 4,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000055, 'PT_PAIN_NRS', '疼痛 NRS≤3 分，可口服镇痛药控制', 'SD-S09', 'S09', '', 6,
 '{"max":3,"source":"pain_assess"}', 0, '', '1', 1, 5,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000056, 'PT_NO_COMPLICATION', '无需要住院处理的新发并发症（VTE、压疮、肺部感染等）', 'SD-S09', 'S09', '', 7,
 NULL, 1, '', '1', 1, 6,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1);

-- 2. 多发伤路径文本（原 598 写的是骨科切口口径，此处按多发伤重写）
UPDATE `biz_pathway` SET `discharge_criteria_text` =
    '① 生命体征稳定≥48 小时，各脏器功能稳定，无需 ICU 级监护与生命支持；② 各部位损伤处理后无活动性出血、无继发感染；③ 疼痛 NRS≤3 分，可口服镇痛药控制；④ 可自主进食或肠内营养耐受；⑤ 无 VTE、压疮、肺部感染等需要住院处理的新发并发症；⑥ 出院带药与康复随访计划明确。'
 WHERE `pathway_code` IN ('LP-JZW-102','LP-JZW-102C','LP-JZW-102S') AND `del_flag` = 0;

-- 3. 股骨颈骨折 / 老年髋部骨折（ICD S72）回填出院标准文本
UPDATE `biz_pathway` SET `discharge_criteria_text` =
    '① 切口干燥无红肿渗液，引流管已拔除；② 术后影像内固定位置满意，骨折对位良好；③ 疼痛 NRS ≤3 分，可口服镇痛药控制；④ 可辅助下地或开始功能锻炼，无下肢深静脉血栓；⑤ 无需要住院处理的并发症，出院带药与复诊时间明确。'
 WHERE `pathway_code` IN ('LP-GK-101','LP-GK-101C','LP-GK-101S','LP-LNK-104','LP-LNK-104C','LP-LNK-104S')
   AND `del_flag` = 0;

-- 4. 末节点（出院评估）重挂病种码
UPDATE `biz_pathway_step` s
  JOIN `biz_pathway` p ON p.id = s.pathway_id
   SET s.`criteria_code` = CASE
                                WHEN p.`pathway_code` IN ('LP-JZW-102','LP-JZW-102C','LP-JZW-102S') THEN 'SD-S09'
                                WHEN p.`pathway_code` IN ('LP-GK-101','LP-GK-101C','LP-GK-101S',
                                                           'LP-LNK-104','LP-LNK-104C','LP-LNK-104S') THEN 'SD-S72'
                            END
 WHERE p.`pathway_code` IN ('LP-JZW-102','LP-JZW-102C','LP-JZW-102S',
                            'LP-GK-101','LP-GK-101C','LP-GK-101S',
                            'LP-LNK-104','LP-LNK-104C','LP-LNK-104S')
   AND p.`del_flag` = 0 AND s.`del_flag` = 0
   AND s.`item_name` LIKE '出院评估%';