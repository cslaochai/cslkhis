-- 领域：07-预约挂号·排班·分诊·叫号
-- 库：hn_biz_his    表数：27
-- 说明：DDL 快照（dev 库 SHOW CREATE TABLE 于 2026-12-04 导出，无 DROP / 无数据）。建表语句彼此独立，不含外键约束。
-- 口径：姓名/名称快照列与操作人列（create_by·update_by·*_by·*_name·name）不留 DEFAULT，漏填直接报错；其余 NOT NULL 列保留库上的 DEFAULT。

-- ----------------------------
-- biz_appoint_info  挂号信息
-- ----------------------------
CREATE TABLE `biz_appoint_info` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `regist_no` varchar(32) NOT NULL COMMENT '挂号单号（唯一）',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_no` varchar(32) NOT NULL DEFAULT '' COMMENT '患者号',
  `patient_name` varchar(50) NOT NULL COMMENT '患者姓名',
  `gender` tinyint NOT NULL DEFAULT '0' COMMENT '性别（1-男 2-女 3-未知）',
  `age` int COMMENT '年龄',
  `phone` varchar(20) COMMENT '手机号码',
  `dept_id` bigint NOT NULL DEFAULT '0' COMMENT '科室ID',
  `dept_name` varchar(100) NOT NULL COMMENT '科室名称',
  `room_id` bigint COMMENT '诊室ID',
  `room_name` varchar(100) COMMENT '诊室名称',
  `doctor_id` bigint COMMENT '医生ID',
  `doctor_name` varchar(50) COMMENT '医生姓名',
  `schedule_id` bigint COMMENT '排班ID',
  `slot_id` bigint COMMENT '排班时间片段ID',
  `slot_start` char(5) COMMENT '就诊时段开始快照（HH:mm）',
  `slot_end` char(5) COMMENT '就诊时段结束快照（HH:mm）',
  `regist_type` tinyint COMMENT '挂号类型（1-普通号 2-专家号 3-急诊号 4-免费号）',
  `regist_source` tinyint COMMENT '挂号来源（1-窗口挂号 2-自助机挂号 3-网上挂号 4-预约挂号）',
  `regist_time` datetime NOT NULL DEFAULT (now()) COMMENT '挂号时间',
  `visit_date` date NOT NULL DEFAULT (curdate()) COMMENT '就诊日期',
  `arrive_time` datetime COMMENT '到达时间',
  `schedule_type` tinyint COMMENT '时间段（1-上午 2-下午 3-全天 4-凌晨）',
  `slot_time` varchar(8) COMMENT '就诊时段',
  `visit_type` tinyint NOT NULL DEFAULT '0' COMMENT '就诊类型（号别）（1-初诊 2-复诊）',
  `revisit_source` tinyint COMMENT '复诊来源（1-当日回诊 2-医嘱复诊预约 3-患者自助复诊 4-随访计划复诊）',
  `settlement_type` tinyint COMMENT '结算方式（1-全自费 2-医保联网）',
  `medical_insurance_type` varchar(50) COMMENT '费别快照（取自患者主档：自费/城镇职工医保/城乡居民医保/公费医疗/商业医疗保险）',
  `medical_insurance_no` varchar(50) COMMENT '医保卡号（快照自患者主档）',
  `mdtrt_id` varchar(64) COMMENT '医保就医登记号：挂号时2201下发',
  `regist_status` tinyint COMMENT '挂号状态（1-已挂号 2-已签到 3-已接诊 4-已就诊 5-已退号 6-已过号 7-爽约 8-未就诊）',
  `log_status` tinyint COMMENT '门诊日志状态（0-未缴费 1-待签到 2-候诊中 3-就诊中 4-已就诊 5-已退号 6-已过号 7-未就诊 8-爽约）',
  `revisit_type` tinyint COMMENT '【已废置】改用 visit_type',
  `revisit_record_id` bigint COMMENT '复诊关联的病历ID',
  `triage_rule_id` bigint COMMENT '就诊科室指引命中的规则ID（biz_triage_rule.id）',
  `dept_pick_source` tinyint COMMENT '科室选择来源（1-患者自述 2-系统建议 3-导诊建议 4-复诊）',
  `refund_time` datetime COMMENT '退号时间',
  `refund_reason` varchar(200) COMMENT '退号原因',
  `bill_id` bigint COMMENT '挂号费结算账单ID',
  `bill_no` varchar(32) COMMENT '账单号（快照）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_by_id` bigint COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_by_id` bigint COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_regist_no` (`regist_no`),
  KEY `idx_regist_status` (`regist_status`),
  KEY `idx_appoint_bill` (`bill_id`),
  KEY `idx_patient_visit` (`patient_id`,`visit_date`),
  KEY `idx_dept_visit` (`dept_id`,`visit_date`),
  KEY `idx_doctor_visit` (`doctor_id`,`visit_date`),
  KEY `idx_schedule_id` (`schedule_id`),
  KEY `idx_visit_log` (`visit_date`,`del_flag`,`regist_status`,`log_status`,`id`),
  KEY `idx_status_visit` (`log_status`,`del_flag`,`visit_date`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='挂号信息';

-- ----------------------------
-- biz_clinic_source  门诊号源表
-- ----------------------------
CREATE TABLE `biz_clinic_source` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `staff_schedule_id` bigint COMMENT '员工排班ID',
  `schedule_date` date NOT NULL COMMENT '排班日期',
  `week_day` tinyint NOT NULL DEFAULT '0' COMMENT '星期（1-周一 2-周二 3-周三 4-周四 5-周五 6-周六 7-周日）',
  `dept_id` bigint NOT NULL COMMENT '科室ID',
  `dept_name` varchar(100) NOT NULL COMMENT '科室名称',
  `room_id` bigint COMMENT '诊室ID',
  `room_name` varchar(100) COMMENT '诊室名称',
  `doctor_id` bigint NOT NULL COMMENT '医生ID',
  `doctor_name` varchar(50) NOT NULL COMMENT '医生姓名',
  `staff_type` tinyint NOT NULL DEFAULT '1' COMMENT '排班对象岗位类别（1-医生 2-护理 3-医技 4-药学 5-收费 6-行政其他）',
  `schedule_type` tinyint COMMENT '排班类型（1-上午 2-下午 3-全天 4-凌晨）',
  `start_time` varchar(10) NOT NULL COMMENT '开始时间',
  `end_time` varchar(10) NOT NULL COMMENT '结束时间',
  `shift_id` bigint COMMENT '标准班次ID',
  `total_source` int COMMENT '总号源数',
  `used_source` int COMMENT '已挂号数',
  `available_source` int COMMENT '剩余号源数',
  `used_appointment_source` int NOT NULL DEFAULT '0' COMMENT '预约池已用号源',
  `regist_fee` decimal(10,2) COMMENT '挂号费',
  `diagnosis_fee` decimal(10,2) COMMENT '诊查费',
  `diagnosis_tier` tinyint COMMENT '门诊诊查费职级加收档位：1普通 2副主任医师 3主任医师 4知名专家',
  `is_expert` tinyint COMMENT '是否专家号（0-否 1-是）',
  `expert_fee` decimal(10,2) COMMENT '专家号费用',
  `is_appointment` tinyint COMMENT '是否可预约（0-否 1-是）',
  `appointment_source` int COMMENT '预约号源数',
  `added_source` int NOT NULL DEFAULT '0' COMMENT '累计加号数',
  `status` tinyint COMMENT '状态（0-停诊 1-正常 2-已满 3-已过期）',
  `publish_status` tinyint NOT NULL DEFAULT '0' COMMENT '发布态（0-草稿 1-待审核 2-已发布 3-调班中 4-已变更）',
  `consult_status` tinyint COMMENT '就诊状态（0-待开始 1-接诊中 2-暂停）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_schedule_window` (`dept_id`,`doctor_id`,`schedule_date`,`start_time`,`end_time`),
  KEY `idx_schedule_date` (`schedule_date`),
  KEY `idx_dept_id` (`dept_id`),
  KEY `idx_doctor_id` (`doctor_id`),
  KEY `idx_week_day` (`week_day`),
  KEY `idx_room_id` (`room_id`),
  KEY `idx_schedule_shift` (`shift_id`),
  KEY `idx_schedule_dept_date_staff` (`dept_id`,`schedule_date`,`staff_type`,`status`),
  KEY `idx_schedule_staff_schedule` (`staff_schedule_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='门诊号源表';

-- ----------------------------
-- biz_clinic_source_change_log  排班变更记录
-- ----------------------------
CREATE TABLE `biz_clinic_source_change_log` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `staff_schedule_id` bigint COMMENT '员工排班ID（整周级审批记录为空）',
  `action_type` tinyint NOT NULL DEFAULT '0' COMMENT '变更类型（1-换班 2-代班 3-停班 4-加号 5-减号 6-出诊变更 7-提交审核 8-审核发布 9-驳回 10-整周提交 11-整周审核发布 12-撤回 13-进入调班）',
  `from_employee_id` bigint COMMENT '原值班人',
  `to_employee_id` bigint COMMENT '实际值班人',
  `from_shift_id` bigint COMMENT '原班次ID',
  `to_shift_id` bigint COMMENT '新班次ID',
  `amount` int COMMENT '变更数量',
  `reason` varchar(200) COMMENT '变更原因',
  `occur_time` datetime NOT NULL DEFAULT (now()) COMMENT '变更时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_change_schedule` (`staff_schedule_id`,`occur_time`),
  KEY `idx_change_emp` (`to_employee_id`,`occur_time`),
  KEY `idx_change_date` (`action_type`,`occur_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='排班变更记录';

-- ----------------------------
-- biz_clinic_source_log  门诊排班变更日志
-- ----------------------------
CREATE TABLE `biz_clinic_source_log` (
  `id` bigint NOT NULL COMMENT '主键',
  `schedule_id` bigint NOT NULL DEFAULT '0' COMMENT '门诊排班ID',
  `action_type` tinyint NOT NULL DEFAULT '0' COMMENT '变更动作（1-新增排班 2-修改排班 3-删除排班 4-停诊 5-启用 6-加号 7-批量退号 8-段级编辑 9-复刻）',
  `amount` int COMMENT '变更数量（加号数/退号数/批量或复刻条数）',
  `reason` varchar(200) COMMENT '变更原因',
  `occur_time` datetime NOT NULL DEFAULT (now()) COMMENT '发生时间',
  `create_by` varchar(64) COMMENT '创建人',
  `create_time` datetime COMMENT '创建时间',
  `update_by` varchar(64) COMMENT '更新人',
  `update_time` datetime COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint COMMENT '创建人ID',
  `update_by_id` bigint COMMENT '更新人ID',
  `dept_name` varchar(64) COMMENT '科室名称快照',
  `doctor_name` varchar(64) COMMENT '排班人员姓名快照',
  `from_doctor_name` varchar(50) COMMENT '原出诊医生',
  `to_doctor_name` varchar(50) COMMENT '现出诊医生',
  `from_room_name` varchar(100) COMMENT '原诊室',
  `to_room_name` varchar(100) COMMENT '现诊室',
  `from_start_time` varchar(10) COMMENT '原开始时间',
  `from_end_time` varchar(10) COMMENT '原结束时间',
  `to_start_time` varchar(10) COMMENT '现开始时间',
  `to_end_time` varchar(10) COMMENT '现结束时间',
  `schedule_date` date COMMENT '排班日期快照',
  PRIMARY KEY (`id`),
  KEY `idx_schedule_id` (`schedule_id`),
  KEY `idx_occur_time` (`occur_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='门诊排班变更日志';

-- ----------------------------
-- biz_clinic_source_slot  排班时段号源
-- ----------------------------
CREATE TABLE `biz_clinic_source_slot` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `schedule_id` bigint NOT NULL COMMENT '排班ID',
  `seq` int NOT NULL DEFAULT '0' COMMENT '段序',
  `start_time` char(5) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '段开始时间（HH:mm）',
  `end_time` char(5) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '段结束时间（HH:mm）',
  `total_source` int NOT NULL DEFAULT '0' COMMENT '段号源总数',
  `used_source` int NOT NULL DEFAULT '0' COMMENT '段已挂号数（现场+线上）',
  `available_source` int NOT NULL DEFAULT '0' COMMENT '段剩余号源',
  `added_source` int NOT NULL DEFAULT '0' COMMENT '段累计加号数',
  `appointment_source` int NOT NULL DEFAULT '0' COMMENT '段内线上预约预留',
  `used_appointment_source` int NOT NULL DEFAULT '0' COMMENT '段内线上预约已用',
  `status` tinyint COMMENT '段状态（0-停用 1-正常）',
  `create_by` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COLLATE utf8mb4_general_ci COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_slot` (`schedule_id`,`start_time`),
  KEY `idx_slot_schedule` (`schedule_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='排班时段号源';

-- ----------------------------
-- biz_clinic_source_slot_template  排班模板时段
-- ----------------------------
CREATE TABLE `biz_clinic_source_slot_template` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `template_id` bigint NOT NULL COMMENT '排班模板ID',
  `seq` int NOT NULL DEFAULT '0' COMMENT '段序',
  `start_time` char(5) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '段开始时间（HH:mm）',
  `end_time` char(5) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '段结束时间（HH:mm）',
  `total_source` int NOT NULL DEFAULT '0' COMMENT '段号源总数',
  `appointment_source` int NOT NULL DEFAULT '0' COMMENT '段内线上预约预留',
  `create_by` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COLLATE utf8mb4_general_ci COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tpl_slot` (`template_id`,`start_time`),
  KEY `idx_tpl_slot_template` (`template_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='排班模板时段';

-- ----------------------------
-- biz_clinic_source_template  排班周模板
-- ----------------------------
CREATE TABLE `biz_clinic_source_template` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `dept_id` bigint NOT NULL DEFAULT '0' COMMENT '科室ID',
  `dept_name` varchar(64) COLLATE utf8mb4_general_ci COMMENT '科室名称',
  `doctor_id` bigint NOT NULL DEFAULT '0' COMMENT '医生ID',
  `doctor_name` varchar(64) COLLATE utf8mb4_general_ci COMMENT '医生姓名',
  `staff_type` tinyint NOT NULL DEFAULT '1' COMMENT '排班对象岗位类别（2-护理 3-医技 4-药学 5-收费 6-行政其他）',
  `week_day` tinyint NOT NULL DEFAULT '0' COMMENT '星期几（1-周一 7-周日）',
  `week_parity` tinyint NOT NULL DEFAULT '0' COMMENT '单双周（0-每周 1-单周 2-双周）',
  `valid_from` date COMMENT '生效起始日期(空=不限)',
  `valid_until` date COMMENT '生效截止日期(空=不限)',
  `schedule_type` tinyint COMMENT '班次（1-上午 2-下午 3-全天 4-凌晨）',
  `start_time` char(5) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci COMMENT '开始时间（HH:mm）',
  `end_time` char(5) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci COMMENT '结束时间（HH:mm）',
  `shift_id` bigint COMMENT '标准班次ID',
  `total_source` int NOT NULL DEFAULT '20' COMMENT '号源总数',
  `room_id` bigint COMMENT '诊室ID',
  `room_name` varchar(64) COLLATE utf8mb4_general_ci COMMENT '诊室名称',
  `regist_fee` decimal(10,2) COMMENT '挂号费',
  `diagnosis_fee` decimal(10,2) COMMENT '诊疗费',
  `diagnosis_tier` tinyint COMMENT '门诊诊查费职级加收档位：1普通 2副主任医师 3主任医师 4知名专家',
  `is_expert` tinyint COMMENT '是否专家（0-否 1-是）',
  `expert_fee` decimal(10,2) COMMENT '专家费',
  `is_appointment` tinyint COMMENT '是否开放预约（0-否 1-是）',
  `appointment_source` int COMMENT '预约号源数',
  `status` tinyint COMMENT '状态（0-停用 1-启用）',
  `create_by` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COLLATE utf8mb4_general_ci COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_tpl_dept_doctor` (`dept_id`,`doctor_id`),
  KEY `idx_tpl_week` (`week_day`),
  KEY `idx_template_shift` (`shift_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='排班周模板';

-- ----------------------------
-- biz_frontdesk_loan  导诊台便民物品借还记录
-- ----------------------------
CREATE TABLE `biz_frontdesk_loan` (
  `id` bigint NOT NULL COMMENT '主键',
  `item_type` tinyint NOT NULL COMMENT '物品类别（1-轮椅 2-平车 3-拐杖 4-雨伞 5-充电宝 6-小件寄存 9-其他）',
  `item_name` varchar(100) COMMENT '物品名称/编号',
  `borrower_name` varchar(50) NOT NULL COMMENT '借用人姓名',
  `borrower_phone` varchar(20) COMMENT '借用人手机号',
  `borrower_cert_no` varchar(40) COMMENT '借用人证件号',
  `deposit_amount` decimal(10,2) DEFAULT '0.00' COMMENT '押金金额（元）',
  `borrow_time` datetime NOT NULL COMMENT '借出时间',
  `due_time` datetime COMMENT '应归还时间',
  `return_time` datetime COMMENT '实际归还时间',
  `disinfect_by` varchar(50) COMMENT '消毒人',
  `disinfect_time` datetime COMMENT '消毒时间',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-借出中 2-已归还）',
  `operator_name` varchar(50) COMMENT '经办人',
  `remark` varchar(500) COMMENT '备注',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除（0-未删除 1-已删除）',
  `create_by` varchar(64) COMMENT '创建人',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id` bigint DEFAULT '0' COMMENT '创建人ID',
  `update_by_id` bigint DEFAULT '0' COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_loan_status` (`status`,`due_time`),
  KEY `idx_loan_borrower` (`borrower_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='导诊台便民物品借还记录';

-- ----------------------------
-- biz_frontdesk_location  院内位置指引（导诊问路速查）
-- ----------------------------
CREATE TABLE `biz_frontdesk_location` (
  `id` bigint NOT NULL COMMENT '主键',
  `location_name` varchar(100) NOT NULL COMMENT '地点名称',
  `location_alias` varchar(200) COMMENT '速查别名/关键字（逗号分隔）',
  `location_type` tinyint NOT NULL COMMENT '位置类别（1-临床科室 2-检查/检验 3-收费/服务窗口 4-药房 5-病区 6-其他）',
  `building` varchar(50) COMMENT '楼栋',
  `floor` varchar(20) COMMENT '楼层',
  `room_no` varchar(50) COMMENT '房间号/窗口号',
  `route_tip` varchar(500) COMMENT '路线指引',
  `am_start` varchar(5) COMMENT '上午开诊（HH:mm）',
  `am_end` varchar(5) COMMENT '上午结束（HH:mm）',
  `pm_start` varchar(5) COMMENT '下午开诊（HH:mm）',
  `pm_end` varchar(5) COMMENT '下午结束（HH:mm）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-启用 0-停用）',
  `sort_no` int NOT NULL DEFAULT '0' COMMENT '排序号',
  `remark` varchar(500) COMMENT '备注',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除（0-未删除 1-已删除）',
  `create_by` varchar(64) COMMENT '创建人',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id` bigint DEFAULT '0' COMMENT '创建人ID',
  `update_by_id` bigint DEFAULT '0' COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_location_type` (`location_type`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='院内位置指引（导诊问路速查）';

-- ----------------------------
-- biz_frontdesk_service_record  导诊台综合服务登记
-- ----------------------------
CREATE TABLE `biz_frontdesk_service_record` (
  `id` bigint NOT NULL COMMENT '主键',
  `service_type` tinyint NOT NULL COMMENT '服务类型（1-失物招领 2-证明盖章 3-报告补打/邮寄 4-陪诊/志愿者）',
  `item_desc` varchar(500) NOT NULL COMMENT '事项内容',
  `contact_name` varchar(50) COMMENT '联系人姓名',
  `contact_phone` varchar(20) COMMENT '联系人手机号',
  `cert_type` varchar(50) COMMENT '证明类型',
  `copies` int COMMENT '份数',
  `report_no` varchar(64) COMMENT '报告号/检查号',
  `express_company` varchar(50) COMMENT '快递公司',
  `express_no` varchar(64) COMMENT '快递单号',
  `occur_time` datetime COMMENT '发生时间',
  `receiver_name` varchar(50) COMMENT '领用人/认领人',
  `close_time` datetime COMMENT '办结时间',
  `close_by` varchar(50) COMMENT '办结人',
  `close_remark` varchar(500) COMMENT '办结说明',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-待办 2-已办结 3-已作废）',
  `remark` varchar(500) COMMENT '备注',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除（0-未删除 1-已删除）',
  `create_by` varchar(64) COMMENT '创建人',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id` bigint DEFAULT '0' COMMENT '创建人ID',
  `update_by_id` bigint DEFAULT '0' COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_service_status` (`status`,`service_type`),
  KEY `idx_service_report` (`report_no`),
  KEY `idx_service_express` (`express_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='导诊台综合服务登记';

-- ----------------------------
-- biz_nurse_schedule_filing  护理排班周备案
-- ----------------------------
CREATE TABLE `biz_nurse_schedule_filing` (
  `id` bigint NOT NULL COMMENT '主键',
  `unit_type` tinyint NOT NULL COMMENT '排班单元类型（1-病区 2-门诊科室）',
  `ward_id` bigint NOT NULL COMMENT '护理单元ID',
  `ward_name` varchar(128) COMMENT '护理单元名称（快照）',
  `dept_id` bigint COMMENT '所属科室ID',
  `dept_name` varchar(128) COMMENT '所属科室名称（快照）',
  `week_start` date NOT NULL COMMENT '周起始日（周一）',
  `week_end` date NOT NULL COMMENT '周结束日（周日）',
  `filing_status` tinyint NOT NULL DEFAULT '0' COMMENT '备案态（0-待备案 1-已备案 2-已退回）',
  `filer_id` bigint COMMENT '备案人ID',
  `filer_name` varchar(64) COMMENT '备案人姓名（快照）',
  `filing_time` datetime COMMENT '备案时间',
  `opinion` varchar(200) COMMENT '备案意见/退回原因',
  `create_by` varchar(64) COMMENT '创建人',
  `create_time` datetime COMMENT '创建时间',
  `update_by` varchar(64) COMMENT '更新人',
  `update_time` datetime COMMENT '更新时间',
  `create_by_id` bigint COMMENT '创建人ID',
  `update_by_id` bigint COMMENT '更新人ID',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_unit_week` (`unit_type`,`ward_id`,`week_start`),
  KEY `idx_week_start` (`week_start`),
  KEY `idx_filing_status` (`filing_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='护理排班周备案';

-- ----------------------------
-- biz_nurse_schedule_log  护理排班审批与变更留痕
-- ----------------------------
CREATE TABLE `biz_nurse_schedule_log` (
  `id` bigint NOT NULL COMMENT '主键',
  `schedule_id` bigint COMMENT '排班行ID（整周提交/发布/复制等无单行的动作可为空）',
  `action_type` tinyint NOT NULL DEFAULT '0' COMMENT '动作（1-新增排班 2-修改/调班 3-删除排班 4-提交审核 5-审核发布 6-撤回 7-进入调班 8-整周提交 9-整周发布 10-复制上周）',
  `amount` int COMMENT '变更数量（批量铺/复制/整周发布条数）',
  `reason` varchar(200) COMMENT '变更/审批原因或意见',
  `occur_time` datetime NOT NULL DEFAULT (now()) COMMENT '发生时间',
  `schedule_date` date COMMENT '排班日期快照',
  `org_name` varchar(64) COMMENT '排班单元名称快照（病区/门诊科室）',
  `dept_name` varchar(64) COMMENT '科室名称快照',
  `nurse_name` varchar(64) COMMENT '护士姓名快照',
  `from_snapshot` varchar(200) COMMENT '变更前快照（班次/状态文本，调班/改格用）',
  `to_snapshot` varchar(200) COMMENT '变更后快照（班次/状态文本）',
  `create_by` varchar(64) COMMENT '创建人',
  `create_time` datetime COMMENT '创建时间',
  `update_by` varchar(64) COMMENT '更新人',
  `update_time` datetime COMMENT '更新时间',
  `create_by_id` bigint COMMENT '创建人ID',
  `update_by_id` bigint COMMENT '更新人ID',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除；审计只写不删）',
  `remark` varchar(500) COMMENT '备注',
  PRIMARY KEY (`id`),
  KEY `idx_schedule_id` (`schedule_id`),
  KEY `idx_occur_time` (`occur_time`),
  KEY `idx_dept_date` (`dept_name`,`schedule_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='护理排班审批与变更留痕';

-- ----------------------------
-- biz_nurse_schedule_template  护理排班模板（周模板：护士×星期几的固定出勤）
-- ----------------------------
CREATE TABLE `biz_nurse_schedule_template` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `name` varchar(100) NOT NULL COMMENT '模板名称（如「内科一组周模板」）',
  `unit_type` tinyint NOT NULL DEFAULT '1' COMMENT '排班单元类型（1-病区 2-门诊科室；空按1-病区）',
  `ward_id` bigint NOT NULL DEFAULT '0' COMMENT '排班单元ID（unit_type=1 取病区ID，=2 取门诊科室ID）',
  `ward_name` varchar(128) NOT NULL COMMENT '排班单元名称（快照）',
  `week_parity` tinyint NOT NULL DEFAULT '0' COMMENT '单双周（0-每周 1-单周 2-双周，按 ISO 周号奇偶）',
  `valid_from` date COMMENT '生效起始日期（空=不限）',
  `valid_until` date COMMENT '生效截止日期（空=不限）',
  `scope` tinyint NOT NULL DEFAULT '0' COMMENT '共享范围（0-个人 1-权限组共享）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-启用）',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除；手动维护，便于已删除统计）',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_unit` (`unit_type`,`ward_id`),
  KEY `idx_del_status` (`del_flag`,`status`),
  KEY `idx_scope` (`scope`,`del_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='护理排班模板（周模板：护士×星期几的固定出勤）';

-- ----------------------------
-- biz_nurse_schedule_template_apply  护理排班模板套用记录（审计，只写不删）
-- ----------------------------
CREATE TABLE `biz_nurse_schedule_template_apply` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `template_id` bigint COMMENT '套用模板ID',
  `template_name` varchar(128) COMMENT '套用模板名称（快照）',
  `unit_type` tinyint COMMENT '排班单元类型（1-病区 2-门诊科室）',
  `ward_id` bigint COMMENT '排班单元ID',
  `ward_name` varchar(128) COMMENT '排班单元名称（快照）',
  `apply_week_start` date COMMENT '套用目标周起始（周一）',
  `apply_week_end` date COMMENT '套用目标周结束（周日）',
  `applied_by_id` bigint COMMENT '操作人ID',
  `applied_by_name` varchar(50) COMMENT '操作人姓名',
  `generated_count` int NOT NULL DEFAULT '0' COMMENT '实际生成排班格数',
  `skipped_count` int NOT NULL DEFAULT '0' COMMENT '跳过格数（已排/日期已过/单双周不匹配/不在生效期/班次失效等）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态（0-成功 1-部分跳过）',
  `remark` varchar(500) COMMENT '备注（含套用汇总说明）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_template` (`template_id`),
  KEY `idx_ward` (`ward_id`,`apply_week_start`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='护理排班模板套用记录（审计，只写不删）';

-- ----------------------------
-- biz_nurse_schedule_template_item  护理排班模板明细（护士×星期几×出勤/班次）
-- ----------------------------
CREATE TABLE `biz_nurse_schedule_template_item` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `template_id` bigint NOT NULL COMMENT '所属模板ID',
  `employee_id` bigint NOT NULL COMMENT '护士ID',
  `employee_name` varchar(50) NOT NULL COMMENT '护士姓名（快照，报错点名用）',
  `week_day` tinyint NOT NULL COMMENT '星期几（1-周一 … 7-周日）',
  `schedule_status` tinyint NOT NULL COMMENT '出勤状态（1-上班 2-休息 3-请假 4-培训 5-停班）',
  `shift_id` bigint COMMENT '班次ID（仅状态=1-上班时有效；非上班由服务端强制置空）',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除；手动维护）',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_template` (`template_id`),
  KEY `idx_del` (`del_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='护理排班模板明细（护士×星期几×出勤/班次）';

-- ----------------------------
-- biz_nurse_schedule_template_rule  护理排班模板规则（班次实用排班模式：APN/8-8/小组）
-- ----------------------------
CREATE TABLE `biz_nurse_schedule_template_rule` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `rule_name` varchar(100) NOT NULL COMMENT '模式名称（如「APN 三班倒」）',
  `rule_code` varchar(50) NOT NULL COMMENT '模式编码（APN / 8-8 / GROUP，业务约定）',
  `pattern_detail` text COMMENT '班次模式明细（JSON：由哪些班次组成、排班结构说明；前端只读）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-启用）',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除；手动维护）',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_del` (`del_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='护理排班模板规则（班次实用排班模式：APN/8-8/小组）';

-- ----------------------------
-- biz_opd_station  门诊公共工位字典
-- ----------------------------
CREATE TABLE `biz_opd_station` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `station_code` varchar(32) NOT NULL COMMENT '工位编码（全局唯一）',
  `station_name` varchar(64) NOT NULL COMMENT '工位名称（如：门诊总导诊台）',
  `station_kind` tinyint NOT NULL DEFAULT '0' COMMENT '工位类别（1-总导诊 2-门诊分诊台 3-输液室 4-注射室 5-采血室 6-发药窗口 7-治疗室 8-挂号收费窗口 9-其他）',
  `required_staff_type` tinyint NOT NULL DEFAULT '2' COMMENT '应到岗位类别（1-医生 2-护理 3-医技 4-药学 5-收费 6-行政其他 7-护工，默认2护理）',
  `shift_id` bigint COMMENT '标准班次ID（可空，派岗时再选班次）',
  `capacity` int NOT NULL DEFAULT '1' COMMENT '建议同时在岗人数',
  `phone` varchar(32) COMMENT '工位电话',
  `sort_no` int NOT NULL DEFAULT '0' COMMENT '排序号（小的在前）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-启用）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_by_id` bigint COMMENT '创建人ID',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_by_id` bigint COMMENT '更新人ID',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_opd_station_code` (`station_code`),
  KEY `idx_opd_station_kind` (`station_kind`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='门诊公共工位字典';

-- ----------------------------
-- biz_opd_station_assignment  门诊工位派岗记录
-- ----------------------------
CREATE TABLE `biz_opd_station_assignment` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `assign_date` date NOT NULL COMMENT '上岗日期',
  `station_id` bigint NOT NULL COMMENT '工位ID（biz_opd_station.id）',
  `station_name` varchar(64) NOT NULL COMMENT '工位名称快照',
  `station_kind` tinyint NOT NULL DEFAULT '0' COMMENT '工位类别快照（1总导诊 2分诊台 3输液室 4注射室 5采血室 6发药窗口 7治疗室 8挂号收费窗口 9其他）',
  `employee_id` bigint NOT NULL COMMENT '上岗员工ID',
  `employee_name` varchar(50) NOT NULL COMMENT '上岗员工姓名快照',
  `emp_code` varchar(32) COMMENT '员工工号快照',
  `staff_type` tinyint NOT NULL DEFAULT '2' COMMENT '上岗人岗位类别快照（默认2护理）',
  `shift_id` bigint COMMENT '班次ID',
  `start_time` varchar(5) COMMENT '班次开始时间快照 HH:mm',
  `end_time` varchar(5) COMMENT '班次结束时间快照 HH:mm',
  `is_loan` tinyint NOT NULL DEFAULT '0' COMMENT '是否跨单元借调（0-否 1-是）',
  `source_org_type` tinyint COMMENT '借出方单元类型（借调填：1科室 2病区 3全院）',
  `source_org_id` bigint COMMENT '借出方单元ID（借调填）',
  `source_org_name` varchar(100) COMMENT '借出方单元名称快照（借调填）',
  `assign_mode` tinyint NOT NULL DEFAULT '1' COMMENT '派岗方式（1-排班员指定）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-在岗 0-撤销）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_by_id` bigint COMMENT '创建人ID',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_by_id` bigint COMMENT '更新人ID',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_opd_assign_day_station_shift_emp` (`assign_date`,`station_id`,`shift_id`,`employee_id`),
  KEY `idx_opd_assign_date_station` (`assign_date`,`station_id`),
  KEY `idx_opd_assign_emp_date` (`employee_id`,`assign_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='门诊工位派岗记录';

-- ----------------------------
-- biz_previsit_record  患者端预问诊记录（挂号后病史采集）
-- ----------------------------
CREATE TABLE `biz_previsit_record` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `regist_id` bigint NOT NULL COMMENT '挂号ID（一次挂号一份问卷）',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_no` varchar(50) COMMENT '患者号',
  `patient_name` varchar(50) COMMENT '患者姓名',
  `dept_id` bigint COMMENT '就诊科室ID',
  `dept_name` varchar(50) COMMENT '就诊科室名称',
  `main_symptom` varchar(50) COMMENT '主症状',
  `answers_json` text COMMENT '问答明细JSON（题目与作答回显）',
  `free_text` text COMMENT '患者补充描述',
  `summary_ai` text COMMENT '病史摘要（模型凝练或规则模板）',
  `summary_source` tinyint COMMENT '摘要来源（1-模型 2-规则）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_regist` (`regist_id`,`del_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='患者端预问诊记录（挂号后病史采集）';

-- ----------------------------
-- biz_queue  候诊队列
-- ----------------------------
CREATE TABLE `biz_queue` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `queue_no` varchar(20) NOT NULL DEFAULT '' COMMENT '排队序号',
  `regist_id` bigint NOT NULL DEFAULT '0' COMMENT '挂号ID',
  `visit_date` date COMMENT '就诊日期',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_no` varchar(32) NOT NULL DEFAULT '' COMMENT '患者号',
  `patient_name` varchar(50) NOT NULL COMMENT '患者姓名',
  `dept_id` bigint NOT NULL DEFAULT '0' COMMENT '科室ID',
  `dept_name` varchar(100) NOT NULL COMMENT '科室名称',
  `doctor_id` bigint COMMENT '医生ID',
  `doctor_name` varchar(50) COMMENT '医生姓名',
  `queue_type` tinyint COMMENT '队列类型（1-普通队列 2-优先队列 3-过号队列）',
  `regist_type` tinyint COMMENT '挂号类型（1-普通号 2-专家号 3-急诊号 4-免费号）',
  `queue_status` tinyint COMMENT '排队状态（2-候诊中 3-就诊中 4-已就诊 5-已退号 6-已过号 7-已失效）',
  `triage_status` tinyint NOT NULL DEFAULT '0' COMMENT '分诊状态（0-未分诊 1-已分诊）',
  `triage_level` tinyint COMMENT '分诊等级（1-危重 2-急症 3-亚急 4-非急）',
  `room_id` bigint COMMENT '诊室ID',
  `room_name` varchar(64) COMMENT '诊室名称',
  `sequence_no` int NOT NULL DEFAULT '0' COMMENT '顺序号',
  `call_time` datetime COMMENT '叫号时间',
  `call_count` int NOT NULL DEFAULT '0' COMMENT '叫号次数',
  `arrive_time` datetime COMMENT '到达时间',
  `start_time` datetime COMMENT '开始就诊时间',
  `end_time` datetime COMMENT '结束就诊时间',
  `wait_duration` int NOT NULL DEFAULT '0' COMMENT '等待时长（分钟）',
  `is_overdue` tinyint NOT NULL DEFAULT '0' COMMENT '是否过号（0-否 1-是）',
  `overdue_time` datetime COMMENT '过号时间',
  `overdue_reason` varchar(200) COMMENT '过号原因',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_dept_id` (`dept_id`),
  KEY `idx_doctor_id` (`doctor_id`),
  KEY `idx_queue_status` (`queue_status`),
  KEY `idx_queue_regist_log` (`regist_id`,`del_flag`,`id`,`queue_status`,`arrive_time`,`start_time`,`end_time`),
  KEY `idx_queue_visit_time` (`visit_date`,`queue_status`,`del_flag`,`arrive_time`,`start_time`,`end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='候诊队列';

-- ----------------------------
-- biz_revisit_fee_policy  复诊收费策略
-- ----------------------------
CREATE TABLE `biz_revisit_fee_policy` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `policy_name` varchar(100) NOT NULL COMMENT '策略名称',
  `revisit_source` tinyint NOT NULL DEFAULT '0' COMMENT '复诊来源（1-当日回诊 2-医嘱复诊预约 3-患者自助复诊 4-随访计划复诊 0-不限）',
  `same_doctor` tinyint NOT NULL DEFAULT '0' COMMENT '与原就诊医生（0-不限 1-要求同一医生 2-要求不同医生）',
  `same_dept` tinyint NOT NULL DEFAULT '0' COMMENT '与原就诊科室（0-不限 1-要求同一科室 2-要求不同科室）',
  `within_days` int COMMENT '与原就诊日最大间隔天数',
  `charge_mode` tinyint NOT NULL DEFAULT '0' COMMENT '收费方式（1-全额收费 2-免挂号费 3-免挂号费+诊查费）',
  `priority` int NOT NULL DEFAULT '100' COMMENT '匹配优先级',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-启用）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `remark` varchar(500),
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_revisit_source` (`revisit_source`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='复诊收费策略';

-- ----------------------------
-- biz_schedule  员工排班
-- ----------------------------
CREATE TABLE `biz_schedule` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `schedule_date` date NOT NULL COMMENT '排班日期',
  `week_day` tinyint NOT NULL DEFAULT '0' COMMENT '星期（1-周一 7-周日）',
  `org_type` tinyint NOT NULL DEFAULT '1' COMMENT '排班单元类型（1-科室 2-病区 3-全院）',
  `org_id` bigint NOT NULL DEFAULT '0' COMMENT '排班单元ID（全院级为0）',
  `org_name` varchar(128) NOT NULL COMMENT '排班单元名称（快照）',
  `dept_id` bigint NOT NULL DEFAULT '0' COMMENT '科室ID（全院级为0）',
  `dept_name` varchar(128) NOT NULL COMMENT '科室名称（快照）',
  `employee_id` bigint NOT NULL COMMENT '员工ID',
  `emp_code` varchar(32) COMMENT '工号（快照）',
  `employee_name` varchar(50) NOT NULL COMMENT '姓名（快照）',
  `employee_post_id` bigint COMMENT '员工岗位ID（人 × 科室 × 角色）',
  `staff_type` tinyint NOT NULL DEFAULT '1' COMMENT '岗位类别（1-医生 2-护理 3-医技 4-药学 5-收费 6-行政其他）',
  `shift_id` bigint NOT NULL DEFAULT '0' COMMENT '标准班次ID（0-无班次）',
  `start_time` varchar(5) COMMENT '开始时间（HH:mm，班次快照）',
  `end_time` varchar(5) COMMENT '结束时间（HH:mm，班次快照，早于开始时间属次日）',
  `duty_status` tinyint NOT NULL DEFAULT '1' COMMENT '出勤状态（1-上班 2-休息 3-请假 4-培训 5-停班）',
  `publish_status` tinyint NOT NULL DEFAULT '0' COMMENT '发布态（0-草稿 1-待审核 2-已发布 3-调班中 4-已变更）',
  `attend_mode` tinyint NOT NULL DEFAULT '1' COMMENT '响应形态（1-坐班 2-听班 3-留院值班）',
  `clinic_flag` tinyint NOT NULL DEFAULT '0' COMMENT '是否出诊（0-否 1-是）',
  `work_minutes` int NOT NULL DEFAULT '0' COMMENT '工时（分钟）',
  `schedule_source` tinyint NOT NULL DEFAULT '1' COMMENT '生成来源（1-手工 2-模板 3-复制周期 4-换班）',
  `template_id` bigint COMMENT '来源排班周模板ID',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_emp_date_shift` (`employee_id`,`schedule_date`,`shift_id`),
  KEY `idx_org_date` (`org_type`,`org_id`,`schedule_date`,`duty_status`),
  KEY `idx_dept_date_staff` (`dept_id`,`schedule_date`,`staff_type`,`duty_status`),
  KEY `idx_emp_date` (`employee_id`,`schedule_date`),
  KEY `idx_date_status` (`schedule_date`,`duty_status`),
  KEY `idx_shift_id` (`shift_id`),
  KEY `idx_template_id` (`template_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='员工排班';

-- ----------------------------
-- biz_staff_attendance  实际出勤（闭环第3步：计划 vs 实际的对照落点）
-- ----------------------------
CREATE TABLE `biz_staff_attendance` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `staff_schedule_id` bigint COMMENT '关联的排班事实ID（biz_staff_schedule.id）；空=无计划的出勤（加班/支援/替班）',
  `employee_id` bigint NOT NULL COMMENT '员工ID',
  `employee_name` varchar(50) COMMENT '姓名（快照）',
  `emp_code` varchar(32) COMMENT '工号（快照）',
  `schedule_date` date NOT NULL COMMENT '出勤日期（归属哪一天；夜班签退跨到次日也算这天）',
  `org_type` tinyint NOT NULL COMMENT '实际出勤单元类型（1-科室 2-病区 3-全院）',
  `org_id` bigint NOT NULL DEFAULT '0' COMMENT '实际出勤单元ID（全院级为0）',
  `org_name` varchar(128) COMMENT '单元名称（快照）',
  `shift_id` bigint NOT NULL DEFAULT '0' COMMENT '班次ID（0-无班次，如自由工时的加班）',
  `staff_type` tinyint COMMENT '岗位类别（1-医生 2-护理 3-医技 4-药学 5-收费 6-行政）',
  `check_in` datetime COMMENT '签到时间（NULL=没签到：缺勤确认或手工登记的工时）',
  `check_out` datetime COMMENT '签退时间（NULL=还没签退或缺勤）',
  `actual_minutes` int COMMENT '实际工时（分钟）：打卡则算，无打卡由科室确认后手工填',
  `planned_minutes` int NOT NULL DEFAULT '0' COMMENT '计划工时（分钟）：biz_staff_schedule.work_minutes 的快照',
  `overtime_minutes` int NOT NULL DEFAULT '0' COMMENT '超时工时（分钟）：GREATEST(0, 实际-计划)',
  `attendance_status` tinyint NOT NULL DEFAULT '1' COMMENT '出勤状态（1-正常 2-迟到 3-早退 4-缺勤 5-替班 6-加班 7-支援）',
  `substitute_for` bigint COMMENT '替了谁的班（employee_id）',
  `confirm_status` tinyint NOT NULL DEFAULT '0' COMMENT '科室确认（0-待确认 1-已确认 2-有异议）',
  `confirm_by` varchar(64) COMMENT '确认人',
  `confirm_time` datetime COMMENT '确认时间',
  `data_source` tinyint NOT NULL DEFAULT '1' COMMENT '数据来源（1-人工登记 2-考勤机导入 3-系统判定）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-生效）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_attend` (`employee_id`,`schedule_date`,`org_type`,`org_id`,`shift_id`),
  KEY `idx_unit_date` (`org_type`,`org_id`,`schedule_date`),
  KEY `idx_date` (`schedule_date`),
  KEY `idx_ssid` (`staff_schedule_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='实际出勤（闭环第3步：计划 vs 实际的对照落点）';

-- ----------------------------
-- biz_staff_demand  人力需求（需求层：排班的驱动源与分母）
-- ----------------------------
CREATE TABLE `biz_staff_demand` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `demand_date` date NOT NULL COMMENT '需求日期',
  `org_type` tinyint NOT NULL COMMENT '排班单元类型（1-科室 2-病区 3-全院）',
  `org_id` bigint NOT NULL DEFAULT '0' COMMENT '排班单元ID（全院级为0）',
  `org_name` varchar(128) COMMENT '排班单元名称（快照）',
  `period_code` tinyint NOT NULL DEFAULT '0' COMMENT '时段（0-全天 1-上午 2-下午 3-夜间）',
  `shift_id` bigint NOT NULL DEFAULT '0' COMMENT '班次ID（0-不限班次）',
  `staff_type` tinyint NOT NULL COMMENT '岗位类别（1-医生 2-护理 3-医技 4-药学 5-收费 6-行政）',
  `required_count` int NOT NULL DEFAULT '0' COMMENT '需求人数',
  `required_level` tinyint COMMENT '能级下限（0-不限；依赖 G-01，未做前一律 NULL）',
  `demand_source` tinyint NOT NULL DEFAULT '0' COMMENT '来源（1-门诊出诊派生 2-住院患者派生 3-手工调整）',
  `source_biz_id` bigint COMMENT '来源业务ID（出诊计划ID/病区ID）',
  `calc_basis` varchar(500) COMMENT '测算依据（怎么算出来的，写给人看的）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-生效）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `remark` varchar(500),
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_demand` (`demand_date`,`org_type`,`org_id`,`period_code`,`shift_id`,`staff_type`),
  KEY `idx_demand_date` (`demand_date`,`org_type`,`staff_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='人力需求（需求层：排班的驱动源与分母）';

-- ----------------------------
-- biz_staff_plan_rule  人力配置标准
-- ----------------------------
CREATE TABLE `biz_staff_plan_rule` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `org_type` tinyint NOT NULL DEFAULT '1' COMMENT '排班单元类型（1-科室 2-病区 3-全院）',
  `org_id` bigint NOT NULL DEFAULT '0' COMMENT '排班单元ID（全院级为0）',
  `org_name` varchar(128) COMMENT '排班单元名称（快照）',
  `shift_id` bigint NOT NULL DEFAULT '0' COMMENT '标准班次ID（0-该单元全部班次）',
  `staff_type` tinyint NOT NULL COMMENT '岗位类别（1-医生 2-护理 3-医技 4-药学 5-收费 6-行政其他）',
  `min_staff` tinyint NOT NULL DEFAULT '0' COMMENT '最低在岗人数',
  `max_staff` tinyint NOT NULL DEFAULT '0' COMMENT '最高在岗人数',
  `max_week_hours` decimal(5,1) COMMENT '单周工时上限',
  `max_consecutive_night_days` tinyint COMMENT '连续夜班天数上限',
  `max_consecutive_work_days` tinyint COMMENT '连续上班天数上限',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-启用）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_plan_rule` (`org_type`,`org_id`,`shift_id`,`staff_type`),
  KEY `idx_plan_org` (`org_id`,`staff_type`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='人力配置标准';

-- ----------------------------
-- biz_triage_record  门诊分诊记录
-- ----------------------------
CREATE TABLE `biz_triage_record` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `queue_id` bigint NOT NULL DEFAULT '0' COMMENT '队列ID',
  `regist_id` bigint COMMENT '挂号ID',
  `patient_id` bigint COMMENT '患者ID',
  `patient_name` varchar(50) COMMENT '患者姓名（快照）',
  `patient_no` varchar(32) COMMENT '患者号（快照）',
  `temperature` decimal(4,1) COMMENT '体温(℃)',
  `pulse` int COMMENT '脉搏(次/分)',
  `respiration` int COMMENT '呼吸(次/分)',
  `systolic_bp` int COMMENT '收缩压(mmHg)',
  `diastolic_bp` int COMMENT '舒张压(mmHg)',
  `spo2` int COMMENT '血氧饱和度(%)',
  `height` decimal(5,1) COMMENT '身高(cm)',
  `weight` decimal(5,1) COMMENT '体重(kg)',
  `bmi` decimal(4,1) COMMENT 'BMI',
  `pain_score` tinyint COMMENT '疼痛评分',
  `chief_complaint` varchar(500) COMMENT '主诉',
  `triage_level` tinyint COMMENT '分诊等级（1-危重 2-急症 3-亚急 4-非急）',
  `room_id` bigint COMMENT '分配诊室ID',
  `room_name` varchar(64) COMMENT '分配诊室名称',
  `triage_nurse_id` bigint COMMENT '分诊护士员工ID',
  `triage_nurse_name` varchar(50) COMMENT '分诊护士姓名',
  `triage_time` datetime COMMENT '分诊时刻',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_triage_queue` (`queue_id`),
  KEY `idx_triage_regist` (`regist_id`),
  KEY `idx_triage_time` (`triage_time`),
  KEY `idx_triage_nurse_time` (`triage_nurse_id`,`triage_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='门诊分诊记录';

-- ----------------------------
-- biz_triage_rule  智能导诊症状科室映射
-- ----------------------------
CREATE TABLE `biz_triage_rule` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `symptom_code` varchar(32) NOT NULL COMMENT '症状编码',
  `symptom_name` varchar(100) NOT NULL COMMENT '症状名称',
  `keywords` varchar(500) COMMENT '匹配关键词（顿号分隔）',
  `dept_id` bigint NOT NULL COMMENT '推荐科室ID',
  `dept_name` varchar(100) COMMENT '推荐科室名称（快照）',
  `weight` int COMMENT '推荐权重（越大越靠前）',
  `urgent_flag` tinyint COMMENT '急症信号（0-否 1-是）',
  `advice` varchar(500) COMMENT '就诊提示',
  `status` tinyint COMMENT '状态（0-停用 1-启用）',
  `sort_order` int COMMENT '排序号',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_symptom_dept` (`symptom_code`,`dept_id`),
  KEY `idx_symptom` (`symptom_code`),
  KEY `idx_dept` (`dept_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='智能导诊症状科室映射';
