-- ============================================================
-- 468 出院评估：标准项字典 + 出院评估单（建表 + 三病种铺底）
-- 日期：2026-12-03
-- 目标库：hn_biz_his  @ 192.168.88.132:3306
--
-- 背景：出院过去只有程序闸门（已结算、不重复、时间顺序），没有「该不该出」的记录。
-- 本脚本只落「判定载体」，不写判定代码：标准项按病种配置，医生在评估单上逐项确认并签名，
-- 签名后的评估单成为 discharge 的第七道门闩（代码侧后续接入，见 docs 住院仿真设计 §5.0）。
--
-- 口径：
--   item_type  1-体温 2-疗程 3-给药途径 4-管路 5-检验/影像 6-评分 7-人工勾选
--   conclusion 0-未判定 1-符合 2-不符合 3-需上级确认
--   status     0-草稿 1-已签 2-作废
--   is_required 1 的项未达标 → 结论只能是 2（不符合），不能签「符合」
--   评估单结论与离院方式必须一致：1 允许 1/2/3；2 只允许 4；3 需上级复签
--
-- 病种编码取自 sys_single_disease：SD-J18 社区获得性肺炎、SD-I50 心力衰竭、SD-S72 老年髋部骨折。
-- 标准项内容对齐三个病种的临床路径出院标准，人工勾选项留给医生，能取数的项留给后续规则引擎预填。
--
-- 代码侧：his-ms-inpatient 的 DischargeCriteriaEvaluator / DischargeAssessmentService 读本表；
--         本轮只建表铺底，不改任何现有业务逻辑。
-- 幂等：表用 CREATE TABLE IF NOT EXISTS；路径列用 information_schema 判存在后再加；铺底走 NOT EXISTS。
-- 回滚：见同目录 468-回滚.sql。
-- ============================================================
SET NAMES utf8mb4;

-- ----------------------------
-- biz_discharge_criteria  出院标准项字典
-- ----------------------------
CREATE TABLE IF NOT EXISTS `biz_discharge_criteria` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `criteria_code` varchar(64) NOT NULL COMMENT '标准项编码（病种内唯一，如 PNEU_TEMP_3D）',
  `criteria_name` varchar(128) NOT NULL COMMENT '标准项名称',
  `disease_code` varchar(32) NOT NULL DEFAULT '' COMMENT '病种编码（对应 sys_single_disease.disease_code）',
  `icd10_prefix` varchar(64) NOT NULL DEFAULT '' COMMENT '纳入ICD-10前缀（逗号分隔，空=按病种码匹配）',
  `pathway_code` varchar(64) NOT NULL DEFAULT '' COMMENT '关联临床路径编码（空=按病种生效）',
  `item_type` tinyint NOT NULL DEFAULT '7' COMMENT '类型（1-体温 2-疗程 3-给药途径 4-管路 5-检验影像 6-评分 7-人工勾选）',
  `threshold_json` json COMMENT '阈值与数据源，如 {"days":3,"maxTemp":37.3,"source":"nursing_vital"}',
  `is_required` tinyint NOT NULL DEFAULT '1' COMMENT '是否必需项（0-否 1-是）',
  `dept_scope` varchar(128) NOT NULL DEFAULT '' COMMENT '适用科室ID（逗号分隔，空=全院）',
  `version` varchar(16) NOT NULL DEFAULT '1' COMMENT '标准版本',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-启用）',
  `sort_no` int NOT NULL DEFAULT '1' COMMENT '同一病种内顺序',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(512) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_criteria_code_version` (`criteria_code`,`version`),
  KEY `idx_criteria_disease` (`disease_code`,`status`),
  KEY `idx_criteria_pathway` (`pathway_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='出院标准项字典';

-- ----------------------------
-- biz_discharge_assessment  出院评估单
-- ----------------------------
CREATE TABLE IF NOT EXISTS `biz_discharge_assessment` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `admission_id` bigint NOT NULL DEFAULT '0' COMMENT '入院ID',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `pathway_enroll_id` bigint COMMENT '临床路径入径记录ID（未入径为空）',
  `assess_time` datetime NOT NULL DEFAULT (now()) COMMENT '评估时点',
  `assessor_id` bigint NOT NULL DEFAULT '0' COMMENT '评估医生ID',
  `assessor_name` varchar(64) NOT NULL DEFAULT '' COMMENT '评估医生姓名',
  `items_json` json COMMENT '逐项结果（code/label/value/threshold/met/evidence）',
  `conclusion` tinyint NOT NULL DEFAULT '0' COMMENT '结论（0-未判定 1-符合 2-不符合 3-需上级确认）',
  `conclusion_note` varchar(500) COMMENT '结论说明（不符合原因或上级意见）',
  `signature` varchar(512) COMMENT '医生签名（软签原文/证书签名串）',
  `signed_time` datetime COMMENT '签名时间',
  `senior_reviewer_id` bigint COMMENT '上级复签人ID（conclusion=3 时使用）',
  `senior_reviewer_name` varchar(64) COMMENT '上级复签人姓名',
  `senior_review_time` datetime COMMENT '上级复签时间',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态（0-草稿 1-已签 2-作废）',
  `evaluator_version` varchar(32) NOT NULL DEFAULT '' COMMENT '规则版本（回溯用）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(512) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_da_admission` (`admission_id`,`status`),
  KEY `idx_da_assess_time` (`assess_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='出院评估单';

-- ----------------------------
-- biz_pathway_step 挂标准项编码（出院标准落在 day_no=total_days 的病情评估节点）
-- MySQL 8 不支持 ADD COLUMN IF NOT EXISTS，按 information_schema 判存在，可重复执行
-- ----------------------------
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_pathway_step' AND COLUMN_NAME = 'criteria_code'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `biz_pathway_step` ADD COLUMN `criteria_code` varchar(64) DEFAULT NULL COMMENT ''出院标准项编码（item_type=5 时可用）'' AFTER `item_code`',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ----------------------------
-- 铺底一：社区获得性肺炎（SD-J18）
-- 依据：CAP 临床路径出院标准——体温正常、抗感染疗程完成、静脉转口服、影像吸收、无并发症
-- ----------------------------
INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000001, 'PNEU_TEMP_3D', '体温连续3天正常（≤37.3℃）', 'SD-J18', 'J18', '',
       1, CAST('{"days":3,"maxTemp":37.3,"source":"nursing_vital"}' AS JSON), 1, '', '1', 1, 1,
       '循环系统：三测单体温记录，需连续3天全部≤37.3',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000001);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000002, 'PNEU_ANTIBIOTIC_COURSE', '抗感染疗程完成（5~10天）', 'SD-J18', 'J18', '',
       2, CAST('{"minDays":5,"maxDays":10,"source":"order_exec"}' AS JSON), 1, '', '1', 1, 2,
       '按长期医嘱执行记录统计抗菌药物实际使用天数',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000002);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000003, 'PNEU_IV2PO', '静脉抗感染已转口服', 'SD-J18', 'J18', '',
       3, CAST('{"from":"iv","to":"po","source":"order"}' AS JSON), 1, '', '1', 1, 3,
       '长期医嘱路线由静脉改为口服，或末次静脉用药后已停药',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000003);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000004, 'PNEU_IMAGE_IMPROVED', '肺部影像较入院吸收好转', 'SD-J18', 'J18', '',
       5, CAST('{"exam":"chest_ct","trend":"improve","source":"lis_ris"}' AS JSON), 0, '', '1', 1, 4,
       '非必需：轻症可不复查；有复查时比对影像结论',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000004);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000005, 'PNEU_NO_COMPLICATION', '无需要住院处理的并发症', 'SD-J18', 'J18', '',
       7, NULL, 1, '', '1', 1, 5,
       '人工确认：脓胸、肺脓肿、呼吸衰竭等需继续住院处理的情况',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000005);

-- ----------------------------
-- 铺底二：心力衰竭（SD-I50）
-- 依据：心衰临床路径出院标准——症状缓解、体征稳定、停静脉用药、心律失常控制
-- ----------------------------
INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000006, 'HF_SYMPTOM_RELIEVED', '心衰症状缓解（静息无呼吸困难、水肿消退）', 'SD-I50', 'I50', '',
       7, NULL, 1, '', '1', 1, 1,
       '人工确认：静息状态无明显呼吸困难，下肢水肿明显减轻',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000006);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000007, 'HF_VITAL_STABLE', '生命体征稳定2天（心率、血压、血氧）', 'SD-I50', 'I50', '',
       1, CAST('{"days":2,"source":"nursing_vital"}' AS JSON), 1, '', '1', 1, 2,
       '三测单连续2天，心率/血压/血氧在科室设定区间内',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000007);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000008, 'HF_IV_STOPPED', '停用静脉利尿/正性肌力药', 'SD-I50', 'I50', '',
       3, CAST('{"stop":"iv","source":"order"}' AS JSON), 1, '', '1', 1, 3,
       '长期医嘱中静脉利尿剂、正性肌力药均已停止',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000008);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000009, 'HF_ARRHYTHMIA_CONTROLLED', '恶性心律失常已控制', 'SD-I50', 'I50', '',
       7, NULL, 0, '', '1', 1, 4,
       '非必需：无心律失常者默认通过；有者需确认已控制',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000009);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000010, 'HF_WEIGHT_BALANCE', '体重与出入量稳定（日增≤1kg）', 'SD-I50', 'I50', '',
       6, CAST('{"metric":"weight_gain_kg","max":1.0,"source":"nursing_record"}' AS JSON), 0, '', '1', 1, 5,
       '非必需：护理记录单体重与出入量，连续2日体重增幅≤1kg',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000010);

-- ----------------------------
-- 铺底三：老年髋部骨折（手术）（SD-S72）
-- 依据：骨科加速康复路径出院标准——切口干燥、引流拔除、影像满意、疼痛可控、无并发症
-- ----------------------------
INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000011, 'ORTHO_WOUND_DRY', '切口干燥无红肿渗液', 'SD-S72', 'S72', '',
       7, NULL, 1, '', '1', 1, 1,
       '人工确认：敷料干燥，无红肿、硬结、渗液',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000011);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000012, 'ORTHO_DRAIN_REMOVED', '引流管已拔除', 'SD-S72', 'S72', '',
       4, CAST('{"device":"drain","state":"removed","source":"nursing_record"}' AS JSON), 1, '', '1', 1, 2,
       '护理记录单管路登记：引流管状态为已拔除',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000012);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000013, 'ORTHO_IMAGING_OK', '术后影像内固定位置满意', 'SD-S72', 'S72', '',
       5, CAST('{"exam":"postop_xray","conclusion":"satisfied","source":"lis_ris"}' AS JSON), 1, '', '1', 1, 3,
       '术后 X 线/CT 报告结论：内固定位置满意、无脱位',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000013);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000014, 'ORTHO_PAIN_NRS', '疼痛NRS≤3分，可口服药控制', 'SD-S72', 'S72', '',
       6, CAST('{"scale":"NRS","max":3,"source":"nursing_assessment"}' AS JSON), 1, '', '1', 1, 4,
       '护理评估 NRS 疼痛评分最近一次≤3',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000014);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000015, 'ORTHO_MOBILIZE', '可辅助下地或开始功能锻炼', 'SD-S72', 'S72', '',
       7, NULL, 0, '', '1', 1, 5,
       '非必需：卧床患者可转康复机构，不强求出院前下地',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000015);

INSERT INTO `biz_discharge_criteria`
  (`id`,`criteria_code`,`criteria_name`,`disease_code`,`icd10_prefix`,`pathway_code`,
   `item_type`,`threshold_json`,`is_required`,`dept_scope`,`version`,`status`,`sort_no`,`remark`,
   `create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 4680000000000000016, 'ORTHO_NO_COMPLICATION', '无需要住院处理的并发症', 'SD-S72', 'S72', '',
       7, NULL, 1, '', '1', 1, 6,
       '人工确认：深静脉血栓、肺栓塞、切口感染、谵妄等需继续处理的情况',
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_discharge_criteria` WHERE `id` = 4680000000000000016);
