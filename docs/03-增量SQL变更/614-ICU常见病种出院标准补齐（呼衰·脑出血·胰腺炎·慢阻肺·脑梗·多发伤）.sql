-- ---------------------------------------------------------------------------
-- 614 ICU 常见病种出院标准补齐（急性呼吸衰竭 / 脑出血 / 重症胰腺炎 / 慢阻肺急性加重 / 脑梗死 / 多发伤）
-- 背景：ICU 出科后办理出院时，HIS 出院评估按入院主诊断 ICD 前缀匹配 biz_discharge_criteria；
--       598 只配了 A41/J80/J18.9/I21/I50/S06/S72/S09，缺 J96（急性呼吸衰竭）、I61（脑出血）、
--       K85（重症胰腺炎）、J44（慢阻肺急性加重）、I63（脑梗死），主诊断落这些码时草稿直接报
--       「入院诊断未录入或未匹配到该病种的出院标准」，患者卡在恢复期永远出不了院（实测两例 J96.9）。
-- 口径：与 598 同一张表、同一套 item_type（1-体温生命体征 2-疗程 3-给药途径 4-管路 5-检验影像
--       6-评分 7-人工勾选）；每病种 4 项，必需项以「生命体征/意识/影像/并发症」为主，
--       仿真压缩时间轴下由主管医师恢复期复评确认，不依赖病房侧连续三测铺满。
-- 影响：仅新增行，不改既有数据；ICD 前缀按 3 位病种码匹配（J96.9 → J96）。
-- ---------------------------------------------------------------------------

INSERT INTO `biz_discharge_criteria`
(`id`, `criteria_code`, `criteria_name`, `disease_code`, `icd10_prefix`, `pathway_code`, `item_type`,
 `threshold_json`, `is_required`, `dept_scope`, `version`, `status`, `sort_no`,
 `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
VALUES
-- 急性呼吸衰竭 SD-J96
(2412210000000000001, 'RF_TEMP_48H', '体温正常连续2天（≤37.3℃）', 'SD-J96', 'J96', '', 1,
 '{"days":2,"maxTemp":37.3,"source":"nursing_vital"}', 1, '', '1', 1, 1,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000002, 'RF_EXTUBATE', '已脱离呼吸机/拔除气管插管，自主呼吸平稳', 'SD-J96', 'J96', '', 4,
 '{"device":"ventilator","state":"removed","source":"nursing_record"}', 1, '', '1', 1, 2,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000003, 'RF_BLOOD_GAS', '血气分析 PaO2≥60mmHg、PaCO2≤50mmHg 且稳定', 'SD-J96', 'J96', '', 5,
 '{"exam":"blood_gas","pao2Min":60,"paco2Max":50,"source":"lis"}', 1, '', '1', 1, 3,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000004, 'RF_NO_COMPLICATION', '无需要 ICU 处理的新发并发症', 'SD-J96', 'J96', '', 7,
 NULL, 1, '', '1', 1, 4,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
-- 脑出血 SD-I61
(2412210000000000011, 'ICH_CONSCIOUS', '意识清楚或恢复至基线（GCS ≥13 分）', 'SD-I61', 'I61', '', 6,
 NULL, 1, '', '1', 1, 1,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000012, 'ICH_CT_STABLE', '复查头颅 CT 血肿无增大、无新发脑水肿或脑疝征象', 'SD-I61', 'I61', '', 5,
 '{"exam":"head_ct","trend":"stable","source":"lis_ris"}', 1, '', '1', 1, 2,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000013, 'ICH_VITAL_STABLE', '生命体征稳定2天（血压、心率、血氧）', 'SD-I61', 'I61', '', 1,
 '{"days":2,"source":"nursing_vital"}', 1, '', '1', 1, 3,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000014, 'ICH_NO_COMPLICATION', '无颅内感染、无再出血、无深静脉血栓', 'SD-I61', 'I61', '', 7,
 NULL, 1, '', '1', 1, 4,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
-- 重症急性胰腺炎 SD-K85
(2412210000000000021, 'SAP_PAIN_FREE', '腹痛消失或明显缓解，可耐受经口进食', 'SD-K85', 'K85', '', 7,
 NULL, 1, '', '1', 1, 1,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000022, 'SAP_AMYLASE_DOWN', '血/尿淀粉酶、脂肪酶恢复正常或明显下降', 'SD-K85', 'K85', '', 5,
 '{"exam":"amylase_lipase","trend":"down","source":"lis"}', 1, '', '1', 1, 2,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000023, 'SAP_CT_IMPROVE', '复查腹部 CT 胰周渗出/坏死较前吸收，无脓肿', 'SD-K85', 'K85', '', 5,
 '{"exam":"abdomen_ct","trend":"improve","source":"lis_ris"}', 1, '', '1', 1, 3,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000024, 'SAP_NO_COMPLICATION', '无器官功能衰竭、无腹腔感染等并发症', 'SD-K85', 'K85', '', 7,
 NULL, 1, '', '1', 1, 4,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
-- 慢阻肺急性加重 SD-J44
(2412210000000000031, 'AECOPD_DYSPNEA', '呼吸困难明显缓解，静息状态下无气促', 'SD-J44', 'J44', '', 7,
 NULL, 1, '', '1', 1, 1,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000032, 'AECOPD_OXYGEN', '已停用氧疗或仅需低流量鼻导管，血氧稳定', 'SD-J44', 'J44', '', 1,
 '{"days":1,"spo2Min":90,"source":"nursing_vital"}', 1, '', '1', 1, 2,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000033, 'AECOPD_BLOOD_GAS', '血气 PaCO2 恢复至基线水平、pH 正常', 'SD-J44', 'J44', '', 5,
 '{"exam":"blood_gas","paco2":"baseline","source":"lis"}', 1, '', '1', 1, 3,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000034, 'AECOPD_NO_INFECTION', '肺部感染控制，无需静脉抗菌药物', 'SD-J44', 'J44', '', 3,
 '{"from":"iv","to":"po","source":"order"}', 1, '', '1', 1, 4,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
-- 脑梗死 SD-I63
(2412210000000000041, 'CI_NEURO_STABLE', '神经功能缺损不再进展，NIHSS 评分稳定或改善', 'SD-I63', 'I63', '', 6,
 NULL, 1, '', '1', 1, 1,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000042, 'CI_CT_NO_BLEED', '复查头颅 CT 无出血转化', 'SD-I63', 'I63', '', 5,
 '{"exam":"head_ct","finding":"no_hemorrhage","source":"lis_ris"}', 1, '', '1', 1, 2,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000043, 'CI_SWALLOW', '吞咽功能评估通过，可经口进食', 'SD-I63', 'I63', '', 7,
 NULL, 1, '', '1', 1, 3,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000044, 'CI_MOBILIZE', '可床边活动或完成早期康复训练', 'SD-I63', 'I63', '', 7,
 NULL, 0, '', '1', 1, 4,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
-- 多发伤 SD-S09
(2412210000000000051, 'POLYTRAUMA_VITAL', '生命体征稳定2天，无活动性出血', 'SD-S09', 'S09', '', 1,
 '{"days":2,"source":"nursing_vital"}', 1, '', '1', 1, 1,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000052, 'POLYTRAUMA_IMAGE', '复查影像各部位损伤稳定、无新发血肿/气胸', 'SD-S09', 'S09', '', 5,
 '{"exam":"trauma_ct","trend":"stable","source":"lis_ris"}', 1, '', '1', 1, 2,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000053, 'POLYTRAUMA_WOUND', '各伤口/引流管愈合良好，无感染征象', 'SD-S09', 'S09', '', 4,
 '{"device":"drain","state":"removed","source":"nursing_record"}', 1, '', '1', 1, 3,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1),
(2412210000000000054, 'POLYTRAUMA_NO_COMPLICATION', '无脂肪栓塞、无深静脉血栓、无多器官功能障碍', 'SD-S09', 'S09', '', 7,
 NULL, 1, '', '1', 1, 4,
 'system', NOW(), 'system', NOW(), 0, NULL, 1, 1);
