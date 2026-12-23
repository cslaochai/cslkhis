-- 641-医保事前审核结果明细（3101/3102 volainfo 落库）
-- 背景：3101 事前分析过去只解 vola_cnt + 首条提示，拼成 warnMsg 打日志，
--       窗口看不到逐条风险、事后也没法统计「我方事前拦了多少、事后被扣多少」。
--       本表落 volainfo 全量明细，与局端 mif_precheck_result 同口径，便于双侧对账。
-- 幂等：CREATE TABLE IF NOT EXISTS。
-- ⚠ MySQL 8 的 ALTER TABLE 不支持 ADD COLUMN IF NOT EXISTS：重复执行会报 Duplicate column。
--   执行前先查，或直接用 workspace/_sql641_apply.mjs（按 information_schema 判存在后再改）。

CREATE TABLE IF NOT EXISTS `biz_yb_precheck_result` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `trade_no` varchar(64) NOT NULL DEFAULT '' COMMENT '3101/3102 交易流水号',
  `stage` tinyint NOT NULL DEFAULT '1' COMMENT '审核环节（1-事前开单/预结算 2-事中结算后明细审核）',
  `biz_no` varchar(64) NOT NULL DEFAULT '' COMMENT '业务键（门诊=账单号 住院=就医登记号）',
  `bill_no` varchar(32) COMMENT '账单号',
  `encounter_type` tinyint COMMENT '就诊类型（1-门诊 2-住院）',
  `patient_id` bigint COMMENT '患者ID',
  `patient_name` varchar(50) COMMENT '患者姓名（快照）',
  `rule_code` varchar(64) NOT NULL DEFAULT '' COMMENT '局端规则编码（PRECHK_*）',
  `rule_name` varchar(100) NOT NULL DEFAULT '' COMMENT '规则名称',
  `item_code` varchar(64) COMMENT '项目医保编码',
  `item_name` varchar(200) COMMENT '项目名称',
  `prompt_text` varchar(500) COMMENT '局端提示原文',
  `involve_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '涉及金额（元）',
  `handle_status` tinyint NOT NULL DEFAULT '0' COMMENT '处理状态（0-未处理 1-已确认 2-已忽略）',
  `handle_by` varchar(64) COMMENT '处理人',
  `handle_time` datetime COMMENT '处理时间',
  `hit_time` datetime NOT NULL DEFAULT (now()) COMMENT '命中时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_ypr_biz` (`biz_no`,`stage`,`del_flag`),
  KEY `idx_ypr_bill` (`bill_no`,`del_flag`),
  KEY `idx_ypr_rule` (`rule_code`,`hit_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='医保事前审核结果明细';

-- 扣款通知补局端审核键：没有这两列，事后扣款对不上我方事前/事中命中，算不出漏检率
ALTER TABLE `biz_yb_deduct_notice`
  ADD COLUMN `audit_rule_code` varchar(64) COMMENT '局端审核规则编码（mif_precheck_result.rule_code / mif_quality_result.rule_code）' AFTER `violation_desc`,
  ADD COLUMN `external_audit_no` varchar(64) COMMENT '局端审核/扣款单号（跨端对账键）' AFTER `audit_rule_code`,
  ADD KEY `idx_dn_rule` (`audit_rule_code`);

-- 回查
SELECT COUNT(*) AS precheck_result_rows FROM `biz_yb_precheck_result`;
SELECT column_name FROM information_schema.COLUMNS
 WHERE table_schema = DATABASE() AND table_name = 'biz_yb_deduct_notice'
   AND column_name IN ('audit_rule_code', 'external_audit_no');
