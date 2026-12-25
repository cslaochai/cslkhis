-- 领域：19-收费四层（记账·结算·支付·票据）
-- 库：hn_biz_his    表数：23
-- 说明：DDL 快照（dev 库 SHOW CREATE TABLE 于 2026-12-04 导出，无 DROP / 无数据）。建表语句彼此独立，不含外键约束。
-- 口径：姓名/名称快照列与操作人列（create_by·update_by·*_by·*_name·name）不留 DEFAULT，漏填直接报错；其余 NOT NULL 列保留库上的 DEFAULT。

-- ----------------------------
-- biz_arrears_policy  住院欠费管控策略
-- ----------------------------
CREATE TABLE `biz_arrears_policy` (
  `id` bigint NOT NULL COMMENT '策略ID',
  `warn_line` decimal(12,2) COMMENT '预警线（元）',
  `stop_line` decimal(12,2) COMMENT '停费线（元）',
  `stop_enabled` tinyint NOT NULL DEFAULT '0' COMMENT '停费管控开关（0-关 1-开）',
  `stop_classes` varchar(64) NOT NULL DEFAULT '2,3,4' COMMENT '被拦截的医嘱类别（2-检查 3-检验 4-治疗）',
  `remark` varchar(500) COMMENT '备注',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='住院欠费管控策略';

-- ----------------------------
-- biz_cashier_settlement  收费员班结单
-- ----------------------------
CREATE TABLE `biz_cashier_settlement` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `settlement_no` varchar(32) NOT NULL COMMENT '交班单号',
  `cashier_id` bigint NOT NULL DEFAULT '0' COMMENT '收费员工号',
  `cashier_name` varchar(50) NOT NULL COMMENT '收费员姓名',
  `shift_type` tinyint NOT NULL DEFAULT '3' COMMENT '班次（1-白班 2-夜班 3-其他）',
  `period_begin` datetime NOT NULL DEFAULT (now()) COMMENT '统计区间起',
  `period_end` datetime NOT NULL DEFAULT (now()) COMMENT '统计区间止',
  `day_settlement_id` bigint COMMENT '所属院级日结单ID',
  `charge_count` int NOT NULL DEFAULT '0' COMMENT '收费笔数',
  `charge_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '收费金额',
  `refund_count` int NOT NULL DEFAULT '0' COMMENT '退费笔数',
  `refund_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '退费金额',
  `net_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '净额 = 收费金额 - 退费金额',
  `cash_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '现金',
  `wechat_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '微信',
  `alipay_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '支付宝',
  `insurance_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '医保',
  `unknown_pay_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '支付方式为空/未知的金额',
  `pool_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '医保统筹额',
  `invoice_count` int NOT NULL DEFAULT '0' COMMENT '本时段开票张数',
  `invoice_void_count` int NOT NULL DEFAULT '0' COMMENT '本时段作废张数',
  `handin_cash` decimal(12,2) COMMENT '实交现金',
  `cash_diff` decimal(12,2) COMMENT '现金差异 = 实交现金 - 系统现金',
  `diff_reason` varchar(500) COMMENT '差异说明',
  `settle_status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-已交班待日结 2-已日结 3-已审核）',
  `audit_by` varchar(64) COMMENT '审核人',
  `audit_time` datetime COMMENT '审核时间',
  `audit_remark` varchar(500) COMMENT '审核意见',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `remark` varchar(500),
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_settlement_no` (`settlement_no`),
  KEY `idx_cashier_end` (`cashier_id`,`period_end`),
  KEY `idx_day_settlement` (`day_settlement_id`),
  KEY `idx_settle_status` (`settle_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='收费员班结单';

-- ----------------------------
-- biz_day_settlement  院级日结单
-- ----------------------------
CREATE TABLE `biz_day_settlement` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `settlement_no` varchar(32) NOT NULL COMMENT '日结单号',
  `settle_date` date NOT NULL COMMENT '日结日期',
  `shift_count` int NOT NULL DEFAULT '0' COMMENT '纳入的班结单数',
  `charge_count` int NOT NULL DEFAULT '0' COMMENT '收费笔数',
  `bill_count` int NOT NULL DEFAULT '0' COMMENT '当日结算账单张数',
  `charge_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '收费金额',
  `refund_count` int NOT NULL DEFAULT '0' COMMENT '退费笔数',
  `refund_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '退费金额',
  `net_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '净额 = 收费 - 退费',
  `cash_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '现金',
  `wechat_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '微信',
  `alipay_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '支付宝',
  `insurance_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '医保',
  `unknown_pay_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '支付方式未知金额',
  `pool_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '医保统筹记账额',
  `invoice_count` int NOT NULL DEFAULT '0' COMMENT '开票张数',
  `invoice_void_count` int NOT NULL DEFAULT '0' COMMENT '作废张数',
  `detail_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '独立复算',
  `dept_count` int NOT NULL DEFAULT '0' COMMENT '有科室归属的科室数',
  `dept_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '已归属科室的明细金额合计',
  `unattributed_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '无科室归属的明细金额合计',
  `unassigned_count` int NOT NULL DEFAULT '0' COMMENT '未纳入任何班结单的已收费笔数',
  `unassigned_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '未纳入班结的金额',
  `reconcile_status` tinyint NOT NULL DEFAULT '1' COMMENT '对账结论（1-已平 2-有差异）',
  `diff_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '最大差异金额',
  `diff_detail` text COMMENT '差异明细',
  `settle_status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-待审核 2-已审核）',
  `settle_by` varchar(64) COMMENT '日结人',
  `settle_time` datetime COMMENT '日结时间',
  `audit_by` varchar(64) COMMENT '审核人',
  `audit_time` datetime COMMENT '审核时间',
  `audit_remark` varchar(500) COMMENT '审核意见',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `remark` varchar(500),
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_settle_date` (`settle_date`),
  UNIQUE KEY `uk_settlement_no` (`settlement_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='院级日结单';

-- ----------------------------
-- biz_encounter_snapshot  就诊快照：收费域按就诊时点留档的患者身份与诊断事实
-- ----------------------------
CREATE TABLE `biz_encounter_snapshot` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `encounter_type` tinyint NOT NULL COMMENT '就诊类型（1-门诊 2-住院）',
  `encounter_id` bigint NOT NULL COMMENT '就诊标识（门诊=挂号ID 住院=入院ID）',
  `encounter_no` varchar(32) COMMENT '就诊标识单号（门诊=挂号单号 住院=住院号）',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_no` varchar(32) COMMENT '患者号（快照）',
  `patient_name` varchar(50) COMMENT '患者姓名（快照）',
  `gender` tinyint COMMENT '性别（1-男 2-女 9-未知）',
  `age` int COMMENT '年龄',
  `phone` varchar(20) COMMENT '联系电话',
  `id_card` varchar(18) COMMENT '身份证号',
  `medical_insurance_type` varchar(50) COMMENT '医保类型',
  `medical_insurance_no` varchar(50) COMMENT '医保卡号',
  `visit_type` tinyint COMMENT '诊别（1-初诊 2-复诊）',
  `visit_date` date COMMENT '就诊日期',
  `admit_time` datetime COMMENT '入院时间',
  `dept_id` bigint COMMENT '就诊科室ID',
  `dept_name` varchar(100) COMMENT '就诊科室名称（快照）',
  `doctor_id` bigint COMMENT '就诊医生员工ID',
  `doctor_name` varchar(50) COMMENT '就诊医生姓名（快照）',
  `diagnosis` varchar(500) COMMENT '诊断',
  `diagnosis_code` varchar(32) COMMENT '诊断编码',
  `diagnosis_name` varchar(200) COMMENT '诊断名称',
  `create_by` varchar(64) NOT NULL,
  `create_by_id` bigint COMMENT '创建人ID',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL,
  `update_by_id` bigint COMMENT '更新人ID',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-已删除）',
  `remark` varchar(500),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_encounter_snapshot` (`encounter_type`,`encounter_id`),
  KEY `idx_encounter_snapshot_patient` (`patient_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='就诊快照：收费域按就诊时点留档的患者身份与诊断事实';

-- ----------------------------
-- biz_fee_daily_summary  费用日汇总（按日 × 科室 × 项目类型 × 就诊类型预聚合）
-- ----------------------------
CREATE TABLE `biz_fee_daily_summary` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stat_date` date NOT NULL COMMENT '记账日期',
  `dept_id` bigint NOT NULL DEFAULT '0' COMMENT '费用归属科室ID（无科室归0）',
  `item_type` tinyint NOT NULL DEFAULT '0' COMMENT '项目类型（1-挂号费 2-西药 3-中成药 4-中药饮片 5-检查 6-检验 7-治疗 8-耗材 9-手术）',
  `encounter_type` tinyint NOT NULL DEFAULT '0' COMMENT '就诊类型（1-门诊 2-住院）',
  `amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '金额合计（含红冲负行）',
  `fee_count` int NOT NULL DEFAULT '0' COMMENT '记账行数',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_time` datetime NOT NULL DEFAULT (now()) ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fee_daily` (`stat_date`,`dept_id`,`item_type`,`encounter_type`),
  KEY `idx_sum_query` (`stat_date`,`item_type`,`encounter_type`,`amount`),
  KEY `idx_sum_dept` (`dept_id`,`stat_date`,`amount`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='费用日汇总：按日×科室×项目类型×就诊类型预聚合，供报表看板查询';

-- ----------------------------
-- biz_fee_record  费用记账流水
-- ----------------------------
CREATE TABLE `biz_fee_record` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `fee_no` varchar(32) NOT NULL COMMENT '记账流水号',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_no` varchar(32) COMMENT '患者号（快照）',
  `patient_name` varchar(50) NOT NULL COMMENT '患者姓名（快照）',
  `encounter_type` tinyint NOT NULL DEFAULT '0' COMMENT '就诊类型（1-门诊 2-住院）',
  `encounter_id` bigint NOT NULL DEFAULT '0' COMMENT '就诊标识',
  `encounter_no` varchar(32) COMMENT '就诊标识单号',
  `dept_id` bigint COMMENT '费用归属科室',
  `dept_name` varchar(100) COMMENT '科室名称（快照）',
  `doctor_id` bigint COMMENT '开单/执行人员工ID',
  `doctor_name` varchar(50) COMMENT '开单人姓名（快照）',
  `item_type` tinyint NOT NULL DEFAULT '0' COMMENT '项目类型（1-挂号费 2-西药 3-中成药 4-中药饮片 5-检查 6-检验 7-治疗 8-耗材）',
  `item_code` varchar(32) COMMENT '项目/药品编码',
  `item_name` varchar(200) NOT NULL COMMENT '项目名称',
  `specification` varchar(100) COMMENT '规格',
  `unit` varchar(20) COMMENT '单位',
  `catalog_type` tinyint COMMENT '医保目录类别（0-自费 1-甲类 2-乙类 3-丙类）',
  `price` decimal(10,4) NOT NULL DEFAULT '0.0000' COMMENT '单价',
  `quantity` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '数量',
  `amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '金额=单价×数量',
  `fee_status` tinyint NOT NULL DEFAULT '1' COMMENT '记账状态（1-待结算 2-已锁定 3-已结算 4-已红冲）',
  `source_type` tinyint NOT NULL DEFAULT '0' COMMENT '费用来源',
  `source_id` bigint COMMENT '来源单据ID（处方明细ID/申请ID/医嘱ID…）',
  `source_no` varchar(64) COMMENT '来源单据号',
  `orig_fee_id` bigint COMMENT '红冲双向指针',
  `refunded_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '累计已冲金额',
  `book_time` datetime NOT NULL DEFAULT (now()) COMMENT '记账时间',
  `book_by_id` bigint COMMENT '记账人员工ID',
  `book_by_name` varchar(64) COMMENT '记账人姓名（快照）',
  `bill_id` bigint COMMENT '所属结算账单ID',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500),
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  `book_date` date GENERATED ALWAYS AS (cast(`book_time` as date)) VIRTUAL,
  `fee_idem_key` varchar(160) GENERATED ALWAYS AS (
    CASE
      WHEN `del_flag` = 0 AND `amount` > 0 AND `fee_status` <> 4
       AND `source_id` IS NOT NULL AND `item_code` IS NOT NULL AND `item_code` <> ''
      THEN CONCAT_WS('#', `encounter_type`, `encounter_id`, `source_type`, `source_id`, `item_code`)
    END
  ) VIRTUAL COMMENT '有效来源项目幂等键（红冲/无来源行为NULL）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fee_no` (`fee_no`),
  UNIQUE KEY `uk_fee_active_source_item` (`fee_idem_key`),
  KEY `idx_fee_encounter` (`encounter_type`,`encounter_id`),
  KEY `idx_fee_source` (`source_type`,`source_id`),
  KEY `idx_fee_orig` (`orig_fee_id`),
  KEY `idx_fee_bill` (`bill_id`),
  KEY `idx_fee_bookdate_type` (`book_date`,`item_type`,`amount`,`del_flag`),
  KEY `idx_fee_bookdate_main` (`book_date`,`dept_id`,`encounter_type`,`amount`,`del_flag`),
  KEY `idx_fee_dept_date` (`dept_id`,`book_date`,`amount`,`del_flag`),
  KEY `idx_fee_pending` (`encounter_type`,`fee_status`,`del_flag`,`encounter_id`),
  KEY `idx_fee_arrears` (`encounter_type`,`del_flag`,`fee_status`,`encounter_id`,`amount`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='费用记账流水';

-- ----------------------------
-- biz_inpatient_settlement  住院结算单
-- ----------------------------
CREATE TABLE `biz_inpatient_settlement` (
  `id` bigint NOT NULL COMMENT '结算单ID',
  `settlement_no` varchar(32) NOT NULL COMMENT '结算单号（唯一）',
  `admission_id` bigint NOT NULL DEFAULT '0' COMMENT '入院ID',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_no` varchar(32) COMMENT '患者号',
  `patient_name` varchar(50) COMMENT '患者姓名',
  `charge_count` int NOT NULL DEFAULT '0' COMMENT '本次结算涵盖的费用单数量',
  `total_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '住院总费用',
  `insurance_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '统筹支付',
  `patient_pay_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '患者应付',
  `refund_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '应退患者',
  `arrears_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '欠费',
  `settle_status` tinyint NOT NULL DEFAULT '1' COMMENT '结算状态（1-已结清 2-欠费 3-已作废）',
  `settle_mode` tinyint COMMENT '结算方式（1-自费 2-医保）',
  `insurance_type` varchar(32) COMMENT '医保类型',
  `settle_time` datetime COMMENT '结算时间',
  `settle_by` bigint COMMENT '结算人（员工ID）',
  `settle_by_name` varchar(50) COMMENT '结算人姓名',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_biz_inpatient_settlement_no` (`settlement_no`),
  KEY `idx_biz_ips_admission` (`admission_id`),
  KEY `idx_biz_ips_patient` (`patient_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='住院结算单';

-- ----------------------------
-- biz_invoice  发票
-- ----------------------------
CREATE TABLE `biz_invoice` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `invoice_no` varchar(32) NOT NULL COMMENT '发票号',
  `invoice_type` tinyint NOT NULL DEFAULT '1' COMMENT '发票类型（1-普通发票 2-电子发票 3-数电发票）',
  `charge_id` bigint COMMENT '旧收费单ID',
  `bill_id` bigint COMMENT '结算账单ID',
  `bill_no` varchar(32) COMMENT '结算账单号（快照）',
  `orig_invoice_id` bigint COMMENT '红冲链',
  `charge_no` varchar(32) COMMENT '收费单号',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_no` varchar(32) COMMENT '患者号',
  `patient_name` varchar(50) COMMENT '患者姓名',
  `total_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '发票金额',
  `invoice_status` tinyint NOT NULL DEFAULT '1' COMMENT '发票状态（1-已开具 2-已打印 3-已作废 4-已红冲换开）',
  `invoice_time` datetime COMMENT '开票时间',
  `print_time` datetime COMMENT '打印时间',
  `void_time` datetime COMMENT '作废时间',
  `void_reason` varchar(200) COMMENT '作废原因',
  `electronic_url` varchar(500) COMMENT '电子发票地址',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_invoice_no` (`invoice_no`),
  KEY `idx_charge_id` (`charge_id`),
  KEY `idx_patient_id` (`patient_id`),
  KEY `idx_invoice_status` (`invoice_status`),
  KEY `idx_invoice_bill` (`bill_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='发票';

-- ----------------------------
-- biz_pay_channel_bill  支付渠道对账流水
-- ----------------------------
CREATE TABLE `biz_pay_channel_bill` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `channel` tinyint NOT NULL COMMENT '支付渠道（2-微信 3-支付宝 6-银行卡）',
  `bill_date` date NOT NULL DEFAULT (curdate()) COMMENT '账单日期',
  `channel_trade_no` varchar(64) NOT NULL COMMENT '渠道流水号',
  `trade_time` datetime NOT NULL DEFAULT (now()) COMMENT '渠道交易时间',
  `amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '渠道侧金额',
  `import_way` tinyint NOT NULL DEFAULT '1' COMMENT '来源（1-渠道拉取 2-手工登记）',
  `local_txn_no` varchar(64) COMMENT '勾对的本地支付流水号',
  `local_txn_id` bigint COMMENT '勾对的本地支付流水ID',
  `txn_direction` tinyint COMMENT '勾对流水方向快照（1-收款 2-退款）',
  `match_status` tinyint NOT NULL DEFAULT '0' COMMENT '勾对状态（0-待勾对 1-已勾对 2-长款 3-短款）',
  `match_time` datetime COMMENT '勾对时间',
  `matched_by_id` bigint COMMENT '勾对人员工ID',
  `matched_by_name` varchar(50) COMMENT '勾对人姓名（快照）',
  `diff_amount` decimal(10,2) COMMENT '勾对差额（渠道-本地）',
  `handle_remark` varchar(500) COMMENT '长款/短款处理说明',
  `import_batch_no` varchar(40) COMMENT '导入批次号',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `remark` varchar(500),
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_channel_trade` (`channel`,`channel_trade_no`),
  UNIQUE KEY `uk_bill_txn` (`local_txn_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='支付渠道对账流水';

-- ----------------------------
-- biz_pay_notify_log  渠道异步通知留痕
-- ----------------------------
CREATE TABLE `biz_pay_notify_log` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `pay_no` varchar(32) COMMENT '支付单号（通知报文里的商户订单号）',
  `channel` tinyint NOT NULL DEFAULT '0' COMMENT '支付渠道（1-微信 2-支付宝 3-云闪付）',
  `notify_scene` tinyint NOT NULL DEFAULT '0' COMMENT '通知入口（1-收费台出码 2-患者端小程序）',
  `trade_no` varchar(64) COMMENT '渠道交易号',
  `trade_status` varchar(32) COMMENT '渠道交易状态原文',
  `total_amount` decimal(10,2) COMMENT '渠道报文金额（元）',
  `app_id` varchar(32) COMMENT '渠道应用ID',
  `sign_verified` tinyint NOT NULL DEFAULT '0' COMMENT '验签结果（1-通过 0-未通过）',
  `notify_result` tinyint NOT NULL DEFAULT '0' COMMENT '处理结果（1-已入账 2-重复通知 3-未付款通知 4-验签失败 5-支付单不存在 6-渠道不符 7-金额非法 8-通知不受理 9-入账异常）',
  `ack_body` varchar(16) NOT NULL DEFAULT '' COMMENT '应答内容（success-已受理 failure-要求重试）',
  `raw_body` text NOT NULL COMMENT '通知原文（表单参数序列化）',
  `error_msg` varchar(500) COMMENT '拒收/异常原因',
  `create_by` varchar(64) COMMENT '创建人',
  `create_by_id` bigint COMMENT '创建人ID',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) COMMENT '更新人',
  `update_by_id` bigint COMMENT '更新人ID',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  PRIMARY KEY (`id`),
  KEY `idx_pay_no` (`pay_no`),
  KEY `idx_result_time` (`notify_result`,`create_time`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='渠道异步通知留痕';

-- ----------------------------
-- biz_pay_order  患者端统一支付单
-- ----------------------------
CREATE TABLE `biz_pay_order` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `pay_no` varchar(32) NOT NULL COMMENT '支付单号',
  `biz_type` tinyint NOT NULL DEFAULT '0' COMMENT '业务类型（1-门诊缴费 2-挂号费）',
  `biz_id` bigint NOT NULL DEFAULT '0' COMMENT '业务单ID（收费单ID/挂号单ID）',
  `patient_id` bigint COMMENT '患者ID',
  `patient_name` varchar(64) COMMENT '患者姓名',
  `amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '金额（元）',
  `channel` tinyint COMMENT '支付渠道（1-微信 2-支付宝 3-云闪付）；聚合码单为 NULL，渠道在支付时由网关识别回填',
  `pay_status` tinyint NOT NULL DEFAULT '0' COMMENT '支付状态（0-待支付 1-已支付 2-已关闭 3-已退款）',
  `out_trade_no` varchar(64) COMMENT '渠道交易号',
  `pay_time` datetime COMMENT '支付时间',
  `refund_time` datetime COMMENT '退款时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pay_no` (`pay_no`),
  KEY `idx_biz` (`biz_type`,`biz_id`),
  KEY `idx_patient` (`patient_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='患者端统一支付单';

-- ----------------------------
-- biz_payment_txn  支付资金流水
-- ----------------------------
CREATE TABLE `biz_payment_txn` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `txn_no` varchar(32) NOT NULL COMMENT '支付流水号',
  `bill_id` bigint COMMENT '结算账单ID',
  `bill_no` varchar(32) COMMENT '账单号快照',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_no` varchar(32) COMMENT '患者号（快照）',
  `patient_name` varchar(50) NOT NULL COMMENT '患者姓名（快照）',
  `encounter_type` tinyint NOT NULL DEFAULT '0' COMMENT '就诊类型',
  `encounter_id` bigint NOT NULL DEFAULT '0' COMMENT '就诊标识',
  `direction` tinyint NOT NULL DEFAULT '1' COMMENT '资金方向（1-收款 2-退款）',
  `pay_method` tinyint NOT NULL DEFAULT '0' COMMENT '支付方式（1-现金 2-微信 3-支付宝 4-医保个人账户 5-院内余额 6-银行卡 7-转账）',
  `amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '金额',
  `txn_status` tinyint NOT NULL DEFAULT '1' COMMENT '流水状态（1-成功 2-已冲正）',
  `orig_txn_id` bigint COMMENT '退款/冲正指向的原收款流水ID',
  `source_type` tinyint NOT NULL DEFAULT '0' COMMENT '流水来源',
  `refund_method` tinyint COMMENT '退费方式（1-原路退回 2-现金退回 3-余额退回）',
  `channel_txn_no` varchar(64) COMMENT '渠道流水号',
  `cashier_id` bigint NOT NULL DEFAULT '0' COMMENT '收银/退款人员工ID',
  `cashier_name` varchar(50) COMMENT '操作人姓名',
  `txn_time` datetime NOT NULL DEFAULT (now()) COMMENT '交易时间',
  `txn_date` date NOT NULL DEFAULT (curdate()) COMMENT '交易归属日',
  `cashier_settlement_id` bigint COMMENT '所属交班单ID',
  `insurance_cancelled` tinyint NOT NULL DEFAULT '0' COMMENT '本次退费是否已撤销医保报盘（0-不涉及 1-已发）',
  `reason` varchar(500) COMMENT '退款/冲正原因',
  `apply_id` bigint COMMENT '来源退费申请ID',
  `apply_no` varchar(32) COMMENT '来源退费申请号（快照）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志',
  `remark` varchar(500),
  `receipt_no` varchar(32) COMMENT '收据号',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_txn_no` (`txn_no`),
  KEY `idx_txn_bill` (`bill_id`,`direction`),
  KEY `idx_txn_patient` (`patient_id`,`txn_time`),
  KEY `idx_txn_cashier_time` (`cashier_id`,`txn_time`),
  KEY `idx_txn_date` (`txn_date`,`direction`),
  KEY `idx_txn_channel` (`channel_txn_no`),
  KEY `idx_txn_orig` (`orig_txn_id`),
  KEY `idx_txn_settlement` (`cashier_settlement_id`),
  KEY `idx_txn_apply` (`apply_id`),
  KEY `idx_txn_encounter` (`encounter_type`,`encounter_id`,`direction`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='支付资金流水';

-- ----------------------------
-- biz_price_filing  市场调节价备案与公示
-- ----------------------------
CREATE TABLE `biz_price_filing` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `filing_no` varchar(32) NOT NULL COMMENT '备案件号：BF+yyyyMMdd+4位',
  `subject_type` tinyint NOT NULL COMMENT '标的类型：1-诊疗项目 2-体检套餐',
  `subject_id` bigint NOT NULL COMMENT '标的主键',
  `subject_code` varchar(64) NOT NULL COMMENT '标的编码',
  `subject_name` varchar(200) NOT NULL COMMENT '标的名称',
  `price_type` tinyint NOT NULL DEFAULT '2' COMMENT '价格属性：2-市场调节价 3-试行价',
  `price` decimal(10,2) NOT NULL COMMENT '备案价格（拟执行价）',
  `cost_amount` decimal(10,2) COMMENT '成本测算金额',
  `filing_authority` varchar(100) NOT NULL COMMENT '备案机关',
  `ext_filing_no` varchar(64) COMMENT '备案机关编号',
  `filing_date` date NOT NULL COMMENT '备案日期',
  `publish_channel` varchar(100) COMMENT '公示渠道',
  `publish_start` date COMMENT '公示开始日',
  `publish_end` date COMMENT '公示结束日（≥开始+7个工作日）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0-草稿 1-已备案 2-公示中 3-已生效 4-已失效',
  `lock_until` date COMMENT '锁价截止日（备案日+12个月）',
  `review_status` tinyint NOT NULL DEFAULT '0' COMMENT '财务复核状态（0-待复核 1-复核通过 2-复核驳回）',
  `review_submit_time` datetime COMMENT '提交复核时间（待复核且非空视为在审）',
  `review_by_id` bigint COMMENT '复核人ID',
  `review_by` varchar(64) COMMENT '复核人姓名',
  `review_time` datetime COMMENT '复核时间',
  `review_opinion` varchar(500) COMMENT '复核意见（驳回时必填）',
  `attachment_url` varchar(500) COMMENT '公示快照/附件地址',
  `expire_time` datetime COMMENT '失效时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-正常 1-删除',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_price_filing_no` (`filing_no`),
  KEY `idx_price_filing_subject` (`subject_type`,`subject_id`),
  KEY `idx_price_filing_status` (`status`,`lock_until`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='市场调节价备案与公示';

-- ----------------------------
-- biz_price_float_apply  政府指导价浮动定价申请单
-- ----------------------------
CREATE TABLE `biz_price_float_apply` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `apply_no` varchar(32) NOT NULL COMMENT '申请单号：FP+yyyyMMdd+4位',
  `change_type` tinyint NOT NULL DEFAULT '1' COMMENT '单据类型：0-直接调价 1-区间浮动',
  `item_type` varchar(20) NOT NULL COMMENT '价表类型：DRUG/CONSUMABLE/INSPECTION/LABORATORY/TREATMENT',
  `item_id` bigint NOT NULL COMMENT '价表行ID',
  `item_code` varchar(64) NOT NULL COMMENT '项目编码',
  `item_name` varchar(200) NOT NULL COMMENT '项目名称（冗余）',
  `price_type` tinyint NOT NULL DEFAULT '1' COMMENT '价格属性：1-政府指导价 2-市场调节价 3-试行价',
  `base_price` decimal(10,2) NOT NULL COMMENT '省级基准价（快照）',
  `current_price` decimal(10,2) COMMENT '申请前本院执行价',
  `apply_price` decimal(10,2) NOT NULL COMMENT '申请执行价',
  `float_rate` decimal(6,4) NOT NULL COMMENT '浮动率=申请价/基准价，1.0000=不浮动',
  `low_rate` decimal(6,4) NOT NULL DEFAULT '1.0000' COMMENT '区间下限系数（快照）',
  `high_rate` decimal(6,4) NOT NULL DEFAULT '1.0000' COMMENT '区间上限系数（快照）',
  `basis_doc` varchar(200) COMMENT '定价依据文号（如湘医保发〔2026〕XX号）',
  `reason` varchar(500) NOT NULL COMMENT '浮动理由',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0-草稿 1-待审批 2-已通过 3-已驳回 4-已撤回',
  `approval_level` tinyint NOT NULL DEFAULT '1' COMMENT '审批层级：1-物价科负责人 2-分管副院长 3-价格管理委员会',
  `submit_by_id` bigint COMMENT '提交人ID（员工ID）',
  `submit_by` varchar(64) COMMENT '提交人姓名',
  `submit_time` datetime COMMENT '提交时间',
  `approve_by_id` bigint COMMENT '审批人ID（员工ID）',
  `approve_by` varchar(64) COMMENT '审批人姓名',
  `approve_time` datetime COMMENT '审批时间',
  `approve_opinion` varchar(500) COMMENT '审批意见',
  `effective_time` datetime COMMENT '生效时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-正常 1-删除',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_price_float_no` (`apply_no`),
  KEY `idx_price_float_item` (`item_type`,`item_id`),
  KEY `idx_price_float_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='政府指导价浮动定价申请单';

-- ----------------------------
-- biz_refund_apply  退费申请单
-- ----------------------------
CREATE TABLE `biz_refund_apply` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `refund_apply_no` varchar(32) NOT NULL COMMENT '退费申请号',
  `bill_id` bigint COMMENT '原结算账单ID',
  `bill_no` varchar(32) COMMENT '结算账单号',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_no` varchar(32) COMMENT '患者号',
  `patient_name` varchar(50) COMMENT '患者姓名',
  `refund_type` tinyint NOT NULL DEFAULT '0' COMMENT '退费类型（1-退药 2-退检查 3-退检验 4-退治疗 5-全部退费）',
  `refund_reason` varchar(500) NOT NULL DEFAULT '' COMMENT '退费原因',
  `refund_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '退费金额',
  `apply_status` tinyint NOT NULL DEFAULT '1' COMMENT '申请状态（1-待审核 2-审核通过 3-审核驳回 4-已退费 5-已作废）',
  `apply_by` varchar(64) COMMENT '申请人',
  `apply_time` datetime COMMENT '申请时间',
  `auditor_id` bigint COMMENT '审核人ID',
  `auditor_name` varchar(50) COMMENT '审核人姓名',
  `audit_time` datetime COMMENT '审核时间',
  `audit_remark` varchar(500) COMMENT '审核意见',
  `refund_by` varchar(64) COMMENT '退费人',
  `refund_time` datetime COMMENT '退费时间',
  `cancel_by` varchar(64) COMMENT '作废人姓名（快照）',
  `cancel_time` datetime COMMENT '作废时间',
  `cancel_reason` varchar(200) COMMENT '作废原因',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_refund_apply_no` (`refund_apply_no`),
  KEY `idx_charge_id` (`bill_id`),
  KEY `idx_patient_id` (`patient_id`),
  KEY `idx_apply_status` (`apply_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='退费申请单';

-- ----------------------------
-- biz_refund_apply_item  退费申请明细行
-- ----------------------------
CREATE TABLE `biz_refund_apply_item` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `apply_id` bigint NOT NULL DEFAULT '0' COMMENT '退费申请ID',
  `fee_record_id` bigint NOT NULL DEFAULT '0' COMMENT '来源记账行ID',
  `refund_quantity` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '本次退费数量（=该行剩余量时即整行退）',
  `refund_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '本次退费金额（快照：整行=剩余金额，部分=单价×数量）',
  `item_name` varchar(200) NOT NULL COMMENT '项目名称（快照）',
  `source_no` varchar(64) COMMENT '来源单据号快照（处方号/申请单号；手工补记账无来源单为空）',
  `create_by` varchar(64) NOT NULL,
  `create_by_id` bigint COMMENT '创建人ID',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL,
  `update_by_id` bigint COMMENT '更新人ID',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `remark` varchar(500),
  PRIMARY KEY (`id`),
  KEY `idx_raitem_apply` (`apply_id`),
  KEY `idx_raitem_fee` (`fee_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='退费申请明细行';

-- ----------------------------
-- biz_settlement_bill  结算账单
-- ----------------------------
CREATE TABLE `biz_settlement_bill` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `bill_no` varchar(32) NOT NULL COMMENT '账单号',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_no` varchar(32) COMMENT '患者号（快照）',
  `patient_name` varchar(50) NOT NULL COMMENT '患者姓名（快照）',
  `encounter_type` tinyint NOT NULL DEFAULT '0' COMMENT '就诊类型（1-门诊 2-住院）',
  `encounter_id` bigint NOT NULL DEFAULT '0' COMMENT '就诊标识',
  `encounter_no` varchar(32) COMMENT '就诊标识单号（快照）',
  `bill_type` tinyint NOT NULL DEFAULT '2' COMMENT '账单类型（1-挂号费结算 2-门诊诊间结算 3-住院中途结算 4-出院结算）',
  `fee_count` int NOT NULL DEFAULT '0' COMMENT '纳入本账单的记账行数',
  `total_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '应收合计',
  `discount_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '院内优惠/抹零',
  `settlement_mode` tinyint NOT NULL DEFAULT '1' COMMENT '结算方式（1-自费 2-医保）',
  `insurance_type` varchar(32) COMMENT '医保类型',
  `insurance_mdtrt_id` varchar(64) COMMENT '医保就医登记号：门诊2201/住院2401下发',
  `pool_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '医保统筹支付',
  `account_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '医保个人账户支付',
  `self_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '个人自费',
  `payable_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '患者应缴 = total - discount - pool - account',
  `paid_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '已收合计',
  `refund_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '本账单已退合计',
  `bill_status` tinyint NOT NULL DEFAULT '1' COMMENT '账单状态（1-待支付 2-部分支付 3-已支付 4-已作废 5-已退费）',
  `bill_date` date NOT NULL DEFAULT (curdate()) COMMENT '账务归属日',
  `bill_time` datetime COMMENT '结算生成时间',
  `bill_by_id` bigint COMMENT '结算人员工ID',
  `bill_by_name` varchar(64) COMMENT '结算人姓名（快照）',
  `pay_time` datetime COMMENT '收讫时间',
  `void_by_id` bigint COMMENT '作废操作人',
  `void_by_name` varchar(64) COMMENT '作废操作人姓名（快照）',
  `void_time` datetime COMMENT '作废时间',
  `void_reason` varchar(200) COMMENT '作废原因（必填）',
  `orig_bill_id` bigint COMMENT '红冲指针',
  `close_reason` varchar(200) COMMENT '结清说明',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `remark` varchar(500),
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bill_no` (`bill_no`),
  KEY `idx_bill_patient` (`patient_id`,`bill_date`),
  KEY `idx_bill_encounter` (`encounter_type`,`encounter_id`),
  KEY `idx_bill_status_date` (`bill_status`,`bill_date`),
  KEY `idx_bill_date` (`bill_date`),
  KEY `idx_bill_by` (`bill_by_id`,`bill_time`),
  KEY `idx_bill_pay_time` (`pay_time`,`bill_status`),
  KEY `idx_orig_bill` (`orig_bill_id`),
  KEY `idx_bill_pending` (`encounter_type`,`bill_status`,`del_flag`,`encounter_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='结算账单';

-- ----------------------------
-- biz_settlement_bill_item  结算账单行
-- ----------------------------
CREATE TABLE `biz_settlement_bill_item` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `bill_id` bigint NOT NULL COMMENT '账单ID',
  `bill_no` varchar(32) NOT NULL DEFAULT '' COMMENT '账单号（快照）',
  `fee_record_id` bigint NOT NULL COMMENT '来源记账行ID',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `encounter_type` tinyint NOT NULL DEFAULT '0' COMMENT '就诊类型',
  `encounter_id` bigint NOT NULL DEFAULT '0' COMMENT '就诊标识',
  `dept_id` bigint COMMENT '费用归属科室',
  `dept_name` varchar(100) COMMENT '科室名称（快照）',
  `item_type` tinyint NOT NULL DEFAULT '0' COMMENT '项目类型',
  `item_code` varchar(32) COMMENT '项目编码（快照）',
  `item_name` varchar(200) NOT NULL COMMENT '项目名称（快照）',
  `specification` varchar(100) COMMENT '规格（快照）',
  `unit` varchar(20) COMMENT '单位（快照）',
  `price` decimal(10,4) NOT NULL DEFAULT '0.0000' COMMENT '单价（快照）',
  `quantity` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '数量（快照）',
  `amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '应收金额',
  `discount_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '行级分摊优惠',
  `pool_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '行级医保统筹',
  `account_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '行级医保个账',
  `self_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '行级个人自付',
  `catalog_type` tinyint COMMENT '医保目录类别（1-甲 2-乙 3-丙）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `remark` varchar(500),
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bill_fee` (`bill_id`,`fee_record_id`),
  KEY `idx_bitem_patient` (`patient_id`),
  KEY `idx_bitem_fee` (`fee_record_id`),
  KEY `idx_bitem_dept` (`dept_id`),
  KEY `idx_bitem_code` (`del_flag`,`item_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='结算账单行';

-- ----------------------------
-- biz_stat_daily  日统计汇总
-- ----------------------------
CREATE TABLE `biz_stat_daily` (
  `stat_id` bigint NOT NULL COMMENT '统计ID',
  `stat_date` date NOT NULL COMMENT '统计日期',
  `dept_id` bigint COMMENT '科室ID',
  `visit_count` int NOT NULL DEFAULT '0' COMMENT '门诊量',
  `charge_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '收费金额',
  `prescription_count` int NOT NULL DEFAULT '0' COMMENT '处方数',
  `refund_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '退费金额',
  `drug_ratio` decimal(5,2) COMMENT '药品占比(%)',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`stat_id`),
  UNIQUE KEY `uk_stat_date_dept` (`stat_date`,`dept_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='日统计汇总';

-- ----------------------------
-- biz_stat_dept  科室统计汇总
-- ----------------------------
CREATE TABLE `biz_stat_dept` (
  `stat_id` bigint NOT NULL COMMENT '统计ID',
  `stat_date` date NOT NULL COMMENT '统计日期',
  `dept_id` bigint NOT NULL COMMENT '科室ID',
  `visit_count` int NOT NULL DEFAULT '0' COMMENT '门诊量',
  `charge_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '科室收入',
  `drug_ratio` decimal(5,2) COMMENT '药品占比(%)',
  `avg_visit_time` int COMMENT '平均就诊时长(分钟)',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`stat_id`),
  UNIQUE KEY `uk_stat_date_dept` (`stat_date`,`dept_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='科室统计汇总';

-- ----------------------------
-- sys_charge_policy  收费政策价定义（诊查费等政策类项目）
-- ----------------------------
CREATE TABLE `sys_charge_policy` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `policy_code` varchar(32) NOT NULL COMMENT '政策编码（OPD_CONSULT-门诊诊查费 EMG_CONSULT-急诊诊查费）',
  `policy_name` varchar(64) NOT NULL COMMENT '政策项目名称（物价目录名）',
  `item_code` varchar(32) NOT NULL COMMENT '院内费用行项目编码（biz_fee_record.item_code，如 ZCF/JZCF）',
  `item_name` varchar(64) NOT NULL COMMENT '院内费用行项目名称',
  `unit` varchar(16) NOT NULL DEFAULT '次' COMMENT '计价单位',
  `catalog_type` tinyint COMMENT '支付分类（FeeCatalogTypeEnum：3-丙类，湘医保发〔2025〕58号诊查类全自费）',
  `yb_note` varchar(64) COMMENT '国家医保编码说明（档位子码见价目行 yb_code）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：0-停用 1-启用（停用后运行时按缺行降级）',
  `remark` varchar(255) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_policy_code` (`policy_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='收费政策价定义（诊查费等政策类项目）';

-- ----------------------------
-- sys_charge_policy_price  收费政策价目（政策×档位的价格行）
-- ----------------------------
CREATE TABLE `sys_charge_policy_price` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `policy_code` varchar(32) NOT NULL COMMENT '政策编码（sys_charge_policy.policy_code）',
  `tier_code` tinyint NOT NULL COMMENT '档位码（对齐 ClinicDiagnosisTierEnum：1-普通 2-副主任 3-主任 4-知名专家）',
  `tier_label` varchar(32) NOT NULL COMMENT '档位名称',
  `yb_code` varchar(32) COMMENT '国家医保编码（门诊档位子码 011102020010000~003 / 急诊 110200003）',
  `amount` decimal(10,2) NOT NULL COMMENT '全额（元）',
  `surcharge` decimal(10,2) COMMENT '加收额（元）：门诊副主任及以上拆「主项目+加收」两行用，无加收为 NULL',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序号',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：0-停用 1-启用（停用后该档按缺行降级）',
  `remark` varchar(255) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_policy_tier` (`policy_code`,`tier_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='收费政策价目（政策×档位的价格行）';

-- ----------------------------
-- sys_price_approval_rule  价格审批规则（调整幅度→审批层级）
-- ----------------------------
CREATE TABLE `sys_price_approval_rule` (
  `id` bigint NOT NULL COMMENT '主键（雪花/固定种子）',
  `rule_name` varchar(64) NOT NULL COMMENT '规则名称',
  `price_type` tinyint COMMENT '价格属性：1-政府指导价 2-市场调节价 3-试行价；NULL=不限',
  `max_abs_rate` decimal(6,4) NOT NULL COMMENT '幅度上限（0.0500=5%以内）',
  `approval_level` tinyint NOT NULL COMMENT '审批层级：1-物价科负责人 2-分管副院长 3-价格管理委员会',
  `approve_permission` varchar(64) NOT NULL DEFAULT 'finance:price:approve' COMMENT '该层级所需审批权限码',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：0-停用 1-启用',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-正常 1-删除',
  `remark` varchar(255) COMMENT '备注',
  `create_by` varchar(64) COMMENT '创建人',
  `create_time` datetime COMMENT '创建时间',
  `update_by` varchar(64) COMMENT '更新人',
  `update_time` datetime COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_status_rate` (`status`,`max_abs_rate`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='价格审批规则（调整幅度→审批层级）';

-- ---------------------------------------------------------------------
-- 欠费处置申请单（599 新增）
--   在院期间绿色通道/三无人员付不起的钱怎么落账：挂账待追缴 / 疾病应急救助基金 / 院内减免。
--   申请 → 医务科审临床合理性（role:10036）→ 财务科审金额（role:10058）→ 财务科核销落账。
--   核销**不动支付流水、不动日结班结**（挂账不是收到钱），核销额记在本表 apply_amount，
--   欠费口径（InpatientAccountServiceImpl#arrearsView 与欠费榜 SQL）计算时扣减 apply_status=3 的金额。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_arrears_disposal` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `disposal_no` varchar(40) NOT NULL COMMENT '处置申请号',
  `admission_id` bigint NOT NULL DEFAULT '0' COMMENT '入院ID',
  `admission_no` varchar(40) COMMENT '住院号（快照）',
  `patient_id` bigint COMMENT '患者ID',
  `patient_no` varchar(40) COMMENT '患者号（快照）',
  `patient_name` varchar(50) COMMENT '患者姓名（快照）',
  `dept_name` varchar(100) COMMENT '科室名称（快照）',
  `green_channel` varchar(20) COMMENT '绿色通道（胸痛中心/卒中中心/创伤中心；申请时快照）',
  `arrears_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '申请时欠费额（快照）',
  `apply_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '申请处置金额',
  `disposal_type` tinyint NOT NULL DEFAULT '1' COMMENT '处置方式（1-挂账待追缴 2-疾病应急救助基金 3-院内减免）',
  `reason` varchar(500) NOT NULL DEFAULT '' COMMENT '申请理由',
  `apply_status` tinyint NOT NULL DEFAULT '1' COMMENT '申请状态（1-待审批 2-待核销 3-已核销 4-已驳回 5-已作废）',
  `apply_by` varchar(64) COMMENT '申请人',
  `apply_time` datetime COMMENT '申请时间',
  `audit_by` varchar(64) COMMENT '审批人',
  `audit_time` datetime COMMENT '审批时间',
  `audit_opinion` varchar(500) COMMENT '审批意见',
  `write_off_by` varchar(64) COMMENT '核销人',
  `write_off_time` datetime COMMENT '核销时间',
  `cancel_by` varchar(64) COMMENT '作废人',
  `cancel_time` datetime COMMENT '作废时间',
  `cancel_reason` varchar(200) COMMENT '作废原因',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_disposal_no` (`disposal_no`),
  KEY `idx_disposal_admission` (`admission_id`),
  KEY `idx_disposal_status` (`apply_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='欠费处置申请单';
