-- ---------------------------------------------------------------------------
-- 598 临床路径出院标准挂接
-- 背景：卫健委临床路径文本固定含「（九）出院标准」一节，路径表单末列是「出院日」，
--       本院 biz_pathway 只有准入/排除标准，出院标准只存在于出院评估的病种项里，
--       路径页看不到「这个患者出院还差哪几项」。
-- 口径：标准项只在 biz_discharge_criteria 建一份（按病种 ICD 前缀匹配，与出院评估
--       同一数据源，不复制副本）；路径只放文本版出院标准 + 末节点指病种码。
-- 影响：仅新增列与数据，不改既有行；末节点 criteria_code 为空的历史路径保持原样，
--       页面按「未配置出院标准」展示。
-- ---------------------------------------------------------------------------

-- 1. 路径模板：补「出院标准」文本列（对应国家路径文本第九节）
ALTER TABLE `biz_pathway`
    ADD COLUMN `discharge_criteria_text` varchar(2000) NULL COMMENT '出院标准（文本，逐条列出可核对条件）'
        AFTER `exclude_criteria`;

-- 2. 新增 5 个病种的出院标准项（ICU/急危重）
--    类型口径：1-体温生命体征 2-疗程 3-给药途径 4-管路 5-检验影像 6-评分 7-人工勾选
INSERT INTO `biz_discharge_criteria`
(`id`, `criteria_code`, `criteria_name`, `disease_code`, `icd10_prefix`, `pathway_code`, `item_type`,
 `threshold_json`, `is_required`, `dept_scope`, `version`, `status`, `sort_no`,
 `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
VALUES
-- 脓毒症 SD-A41
(2412180000000000001, 'SEPSIS_TEMP_48H', '体温正常连续2天（≤37.3℃）', 'SD-A41', 'A41', '', 1,
 '{"days":2,"maxTemp":37.3,"source":"nursing_vital"}', 1, '', '1', 1, 1,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000002, 'SEPSIS_VASO_STOP', '已停用血管活性药物', 'SD-A41', 'A41', '', 3,
 '{"stop":"vasopressor","source":"order"}', 1, '', '1', 1, 2,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000003, 'SEPSIS_LACTATE', '乳酸 <2 mmol/L 且呈下降趋势', 'SD-A41', 'A41', '', 5,
 '{"exam":"blood_gas_lactate","max":2,"trend":"down","source":"lis"}', 1, '', '1', 1, 3,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000004, 'SEPSIS_CONSCIOUS', '意识清楚或恢复至基线，无新发器官功能障碍', 'SD-A41', 'A41', '', 7,
 NULL, 1, '', '1', 1, 4,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000005, 'SEPSIS_INFLAM_DOWN', '白细胞与降钙素原/CRP 呈下降趋势', 'SD-A41', 'A41', '', 5,
 '{"exam":"pct_crp","trend":"down","source":"lis"}', 0, '', '1', 1, 5,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
-- 急性呼吸窘迫综合征 SD-J80
(2412180000000000011, 'ARDS_OXYGEN', '氧合指数 PaO2/FiO2 >200 mmHg 且稳定24小时', 'SD-J80', 'J80', '', 5,
 '{"exam":"blood_gas","index":"PaO2FiO2","min":200,"source":"lis"}', 1, '', '1', 1, 1,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000012, 'ARDS_EXTUBATE', '已拔除气管插管或仅需无创/鼻导管氧疗', 'SD-J80', 'J80', '', 4,
 '{"device":"ventilator","state":"removed","source":"nursing_record"}', 1, '', '1', 1, 2,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000013, 'ARDS_CIRC_STABLE', '循环稳定，无需血管活性药物', 'SD-J80', 'J80', '', 3,
 '{"stop":"vasopressor","source":"order"}', 1, '', '1', 1, 3,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000014, 'ARDS_IMAGE_IMPROVE', '胸部影像双肺渗出较前吸收', 'SD-J80', 'J80', '', 5,
 '{"exam":"chest_ct","trend":"improve","source":"lis_ris"}', 0, '', '1', 1, 4,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000015, 'ARDS_NO_COMPLICATION', '无需要 ICU 处理的新发并发症', 'SD-J80', 'J80', '', 7,
 NULL, 1, '', '1', 1, 5,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
-- 重症肺炎 SD-J189（ICD 取 J18.9，长前缀优先于 SD-J18 的 J18）
(2412180000000000021, 'SPNEU_TEMP_3D', '体温正常连续3天（≤37.3℃）', 'SD-J189', 'J18.9', '', 1,
 '{"days":3,"maxTemp":37.3,"source":"nursing_vital"}', 1, '', '1', 1, 1,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000022, 'SPNEU_INFLAM_NORMAL', '白细胞、中性粒细胞比例、CRP/PCT 恢复正常或明显下降', 'SD-J189', 'J18.9', '', 5,
 '{"exam":"pct_crp","trend":"down","source":"lis"}', 1, '', '1', 1, 2,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000023, 'SPNEU_IV_TO_PO', '静脉抗菌药物已转口服', 'SD-J189', 'J18.9', '', 3,
 '{"from":"iv","to":"po","source":"order"}', 1, '', '1', 1, 3,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000024, 'SPNEU_IMAGE_IMPROVE', '胸部影像炎症较前吸收', 'SD-J189', 'J18.9', '', 5,
 '{"exam":"chest_ct","trend":"improve","source":"lis_ris"}', 0, '', '1', 1, 4,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000025, 'SPNEU_NO_COMPLICATION', '无脓胸、脓毒症休克等需要 ICU 处理的并发症', 'SD-J189', 'J18.9', '', 7,
 NULL, 1, '', '1', 1, 5,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
-- 急性心肌梗死 SD-I21
(2412180000000000031, 'AMI_CHEST_PAIN_FREE', '胸痛消失，无新发缺血发作', 'SD-I21', 'I21', '', 7,
 NULL, 1, '', '1', 1, 1,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000032, 'AMI_TROPONIN_DOWN', '心肌损伤标志物（cTnI/CK-MB）呈下降趋势', 'SD-I21', 'I21', '', 5,
 '{"exam":"troponin","trend":"down","source":"lis"}', 1, '', '1', 1, 2,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000033, 'AMI_NO_ARRHYTHMIA', '无恶性心律失常、无急性心衰或心源性休克', 'SD-I21', 'I21', '', 7,
 NULL, 1, '', '1', 1, 3,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000034, 'AMI_VITAL_STABLE', '生命体征稳定2天（心率、血压、血氧）', 'SD-I21', 'I21', '', 1,
 '{"days":2,"maxTemp":37.5,"source":"nursing_vital"}', 1, '', '1', 1, 4,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000035, 'AMI_MOBILIZE', '可平卧及床边活动，完成血运重建或规范药物治疗', 'SD-I21', 'I21', '', 7,
 NULL, 0, '', '1', 1, 5,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
-- 颅脑损伤 SD-S06
(2412180000000000041, 'TBI_CONSCIOUS', '意识恢复（GCS ≥13 分或恢复至伤前水平）', 'SD-S06', 'S06', '', 7,
 NULL, 1, '', '1', 1, 1,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000042, 'TBI_CT_STABLE', '复查 CT 颅内血肿无增大、无新发脑水肿或脑疝征象', 'SD-S06', 'S06', '', 5,
 '{"exam":"head_ct","trend":"stable","source":"lis_ris"}', 1, '', '1', 1, 2,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000043, 'TBI_AIRWAY', '已拔除气管插管/引流管，自主呼吸平稳', 'SD-S06', 'S06', '', 4,
 '{"device":"trachea","state":"removed","source":"nursing_record"}', 1, '', '1', 1, 3,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000044, 'TBI_NO_SEIZURE', '无癫痫发作、无颅内感染', 'SD-S06', 'S06', '', 7,
 NULL, 1, '', '1', 1, 4,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412180000000000045, 'TBI_VITAL_STABLE', '生命体征稳定2天', 'SD-S06', 'S06', '', 1,
 '{"days":2,"maxTemp":37.5,"source":"nursing_vital"}', 0, '', '1', 1, 5,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1);

-- 3. 8 条路径回填出院标准文本（口径同国家路径文本「（九）出院标准」）
UPDATE `biz_pathway` SET `discharge_criteria_text` =
    '① 感染灶已控制，体温正常≥48 小时，白细胞与降钙素原/CRP 呈下降趋势；② 血流动力学稳定，停用血管活性药物，乳酸 <2 mmol/L；③ 已脱离机械通气或仅需低流量氧疗，氧合稳定；④ 意识清楚（GCS 15）或恢复至基线，无新发器官功能障碍；⑤ 无需 ICU 级别的持续监护与生命支持。'
 WHERE `pathway_code` = 'LP-ICU-101' AND `del_flag` = 0;

UPDATE `biz_pathway` SET `discharge_criteria_text` =
    '① 已拔除气管插管或仅需无创通气/鼻导管氧疗，PaO₂/FiO₂ >200 mmHg 且稳定 24 小时；② 呼吸频率与血氧稳定，无呼吸窘迫；③ 胸部影像双肺渗出较前吸收；④ 循环稳定，无需血管活性药物；⑤ 无需要 ICU 处理的新发并发症。'
 WHERE `pathway_code` = 'LP-ICU-102' AND `del_flag` = 0;

UPDATE `biz_pathway` SET `discharge_criteria_text` =
    '① 体温正常连续 3 天（≤37.3℃）；② 白细胞、中性粒细胞比例、CRP/降钙素原恢复正常或明显下降；③ 已脱氧或仅需低流量氧疗，呼吸平稳；④ 胸部影像炎症较前吸收；⑤ 抗感染疗程完成，静脉抗菌药物可转口服；⑥ 无脓胸、脓毒症休克等需要 ICU 处理的并发症。'
 WHERE `pathway_code` = 'LP-ICU-103' AND `del_flag` = 0;

UPDATE `biz_pathway` SET `discharge_criteria_text` =
    '① 胸痛消失，无新发缺血发作；② 心肌损伤标志物（cTnI/CK-MB）呈下降趋势至接近正常；③ 无恶性心律失常、无急性心衰或心源性休克；④ 血压、心率稳定，可平卧及床边活动；⑤ 已完成血运重建或规范药物治疗方案，出院带药与随访计划明确。'
 WHERE `pathway_code` = 'LP-XXG-102' AND `del_flag` = 0;

UPDATE `biz_pathway` SET `discharge_criteria_text` =
    '① 静息无呼吸困难，水肿消退，肺部湿啰音消失；② 生命体征稳定 2 天（心率、血压、血氧）；③ 已停用静脉利尿剂与正性肌力药，改口服方案；④ 体重与出入量稳定（日增 ≤1 kg）；⑤ 恶性心律失常已控制，无需要住院处理的并发症。'
 WHERE `pathway_code` = 'LP-XXG-103' AND `del_flag` = 0;

UPDATE `biz_pathway` SET `discharge_criteria_text` =
    '① 切口干燥无红肿渗液，引流管已拔除；② 术后影像内固定位置满意，骨折对位良好；③ 疼痛 NRS ≤3 分，可口服镇痛药控制；④ 生命体征稳定，无迟发性出血、无脂肪栓塞等并发症；⑤ 可辅助下地或开始功能锻炼。'
 WHERE `pathway_code` = 'LP-JZW-102' AND `del_flag` = 0;

UPDATE `biz_pathway` SET `discharge_criteria_text` =
    '① 意识恢复，GCS ≥13 分或恢复至伤前水平；② 复查 CT 颅内血肿无增大、无新发脑水肿或脑疝征象；③ 已拔除气管插管/引流管，自主呼吸平稳；④ 无癫痫发作、无颅内感染；⑤ 生命体征稳定，无需脱水降颅压等 ICU 治疗。'
 WHERE `pathway_code` = 'LP-NS-101' AND `del_flag` = 0;

UPDATE `biz_pathway` SET `discharge_criteria_text` =
    '① 体温正常连续 3 天（≤37.3℃）；② 抗感染疗程完成（5~10 天），静脉抗菌药物已转口服；③ 肺部影像较入院吸收好转；④ 无需要住院处理的并发症。'
 WHERE `pathway_code` = 'LP-RX-001' AND `del_flag` = 0;

-- 4. 末节点（出院日「出院评估」）指到病种码，路径页据此把该节点标成出院标准入口
UPDATE `biz_pathway_step` s
  JOIN `biz_pathway` p ON p.id = s.pathway_id
   SET s.`criteria_code` = CASE p.`pathway_code`
                                WHEN 'LP-ICU-101' THEN 'SD-A41'
                                WHEN 'LP-ICU-102' THEN 'SD-J80'
                                WHEN 'LP-ICU-103' THEN 'SD-J189'
                                WHEN 'LP-XXG-102' THEN 'SD-I21'
                                WHEN 'LP-XXG-103' THEN 'SD-I50'
                                WHEN 'LP-JZW-102' THEN 'SD-S72'
                                WHEN 'LP-NS-101'  THEN 'SD-S06'
                                WHEN 'LP-RX-001'  THEN 'SD-J18'
                            END
 WHERE p.`pathway_code` IN ('LP-ICU-101','LP-ICU-102','LP-ICU-103','LP-XXG-102',
                            'LP-XXG-103','LP-JZW-102','LP-NS-101','LP-RX-001')
   AND p.`del_flag` = 0 AND s.`del_flag` = 0
   AND s.`item_name` LIKE '出院评估%';