-- =============================================================================
-- 659-慢病档案「复审明细表」+ 作废原因留痕
-- 依据：《湖南省长期处方管理实施细则》（湘卫医发〔2024〕1 号）第十三条（长期处方患者每 3 个月复诊随访）、
--       第二十二条/第二十三条（终止长期处方的四类情形）；慢病档案年度复审是「续期或不符合条件退出」的决策点。
--
-- 背景：系统原先的复审只是一个「有效期 +12 个月」的续期动作（review_count 加 1），
--      检查抽查时拿不出「这一次复审评了什么、依据什么续期/终止」，也留不住历次结论。
--
-- 落法：
--   1) biz_chronic_review：每次复审一条明细，存评估四项（依从性/病情控制/不良反应/方案调整）
--      + 复审前后有效期 + 结论（1-续期 2-终止长处方 3-作废档案）+ 复审人/科室；
--   2) biz_chronic_record 补作废原因 4 列（与终止长处方 long_rx_stop_* 对齐），
--      作废不再只翻状态，事后能查「为什么废」。
--
-- 影响：新增 1 表（无历史数据需回流）+ 4 列（可空，存量行为不变）。
-- 回滚：DROP TABLE biz_chronic_review;
--      ALTER TABLE biz_chronic_record DROP COLUMN cancel_by_id, DROP COLUMN cancel_by,
--        DROP COLUMN cancel_reason, DROP COLUMN cancel_time;
-- 幂等：建表用 IF NOT EXISTS，加列前判 information_schema（MySQL 8 无 ADD COLUMN IF NOT EXISTS）。
-- =============================================================================

CREATE TABLE IF NOT EXISTS `biz_chronic_review` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `record_id` bigint NOT NULL COMMENT '慢病档案ID',
  `record_no` varchar(32) NOT NULL COMMENT '档案编号（快照）',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_name` varchar(50) NOT NULL COMMENT '患者姓名',
  `disease_code` varchar(32) NOT NULL DEFAULT '' COMMENT '慢病编码',
  `disease_name` varchar(100) NOT NULL COMMENT '慢病名称',
  `review_time` datetime NOT NULL COMMENT '复审时间',
  `review_by` varchar(64) NOT NULL COMMENT '复审人姓名',
  `review_by_id` bigint COMMENT '复审人ID',
  `review_dept_id` bigint COMMENT '复审科室ID',
  `review_dept_name` varchar(100) COMMENT '复审科室名称',
  `valid_before` date COMMENT '复审前有效期截止日',
  `valid_after` date COMMENT '复审后有效期截止日（终止/作废时为空）',
  `compliance` tinyint COMMENT '用药依从性（1-良好 2-一般 3-差）',
  `control_status` tinyint COMMENT '病情控制（1-达标 2-未达标）',
  `adverse_flag` tinyint NOT NULL DEFAULT '0' COMMENT '有无不良反应（0-无 1-有）',
  `plan_adjusted` tinyint NOT NULL DEFAULT '0' COMMENT '用药方案是否调整（0-未调整 1-已调整）',
  `conclusion` tinyint NOT NULL COMMENT '复审结论（1-续期 2-终止长处方 3-作废档案）',
  `remark` varchar(500) COMMENT '复审意见',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_review_record` (`record_id`),
  KEY `idx_review_patient` (`patient_id`),
  KEY `idx_review_time` (`review_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='慢病档案复审明细';

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_chronic_record' AND COLUMN_NAME = 'cancel_reason');
SET @s := IF(@c = 0,
  'ALTER TABLE `biz_chronic_record`
     ADD COLUMN `cancel_reason` varchar(500) DEFAULT NULL COMMENT ''作废原因'' AFTER `long_rx_stop_by_id`,
     ADD COLUMN `cancel_by` varchar(64) DEFAULT NULL COMMENT ''作废操作人姓名'' AFTER `cancel_reason`,
     ADD COLUMN `cancel_by_id` bigint DEFAULT NULL COMMENT ''作废操作人ID'' AFTER `cancel_by`,
     ADD COLUMN `cancel_time` datetime DEFAULT NULL COMMENT ''作废时间'' AFTER `cancel_by_id`',
  'SELECT ''biz_chronic_record.cancel_reason 已存在，跳过'' AS skip_msg');
PREPARE stmt FROM @s;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
