-- 领域：16-急诊与全院总值班
-- 库：hn_biz_his    表数：10
-- 说明：DDL 快照（dev 库 SHOW CREATE TABLE 于 2026-12-04 导出，无 DROP / 无数据）。建表语句彼此独立，不含外键约束。
-- 口径：姓名/名称快照列与操作人列（create_by·update_by·*_by·*_name·name）不留 DEFAULT，漏填直接报错；其余 NOT NULL 列保留库上的 DEFAULT。

-- ----------------------------
-- biz_duty_call  临床值班听班呼叫单
-- ----------------------------
CREATE TABLE `biz_duty_call` (
  `id` bigint NOT NULL COMMENT '主键',
  `call_no` varchar(32) NOT NULL COMMENT '呼叫单号',
  `duty_date` date NOT NULL COMMENT '值班日期',
  `shift_type` tinyint NOT NULL DEFAULT '1' COMMENT '班次（1-白班 2-夜班 00-次日08）',
  `dept_id` bigint NOT NULL COMMENT '呼叫发起科室ID',
  `dept_name` varchar(100) COMMENT '呼叫发起科室名称（快照）',
  `target_level` tinyint NOT NULL COMMENT '被叫层级（2-二线 3-三线）',
  `target_post_id` bigint NOT NULL COMMENT '被叫值班点位ID',
  `target_post_name` varchar(100) COMMENT '被叫值班点位名称（快照）',
  `target_emp_id` bigint COMMENT '被叫值班人',
  `target_emp_name` varchar(50) COMMENT '被叫值班人姓名（快照）',
  `target_phone` varchar(32) COMMENT '被叫值班联系电话',
  `call_reason` varchar(500) NOT NULL COMMENT '呼叫事由',
  `patient_name` varchar(50) COMMENT '患者姓名',
  `patient_location` varchar(100) COMMENT '患者所在位置（病区/床号）',
  `call_time` datetime NOT NULL COMMENT '呼叫时间',
  `arrive_time` datetime COMMENT '到岗时间',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态（0-待到岗 1-已到岗 2-已超时升级 3-已取消）',
  `escalate_status` tinyint NOT NULL DEFAULT '0' COMMENT '升级状态（0-未升级 1-已升级）',
  `escalate_time` datetime COMMENT '升级时间',
  `escalate_from_level` tinyint COMMENT '升级前的层级（2-二线 3-三线）',
  `cancel_reason` varchar(200) COMMENT '取消事由',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_duty_call_no` (`call_no`),
  KEY `idx_duty_call_date` (`duty_date`),
  KEY `idx_duty_call_target` (`target_emp_id`),
  KEY `idx_duty_call_dept` (`dept_id`),
  KEY `idx_duty_call_status` (`status`,`escalate_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='临床值班听班呼叫单';

-- ----------------------------
-- biz_duty_call_log  听班呼叫流水
-- ----------------------------
CREATE TABLE `biz_duty_call_log` (
  `id` bigint NOT NULL COMMENT '主键',
  `call_id` bigint NOT NULL COMMENT '呼叫单ID',
  `call_no` varchar(32) NOT NULL COMMENT '呼叫单号',
  `action_type` tinyint NOT NULL COMMENT '动作（1-呼叫 2-到岗 3-超时升级 4-取消 5-通知失败）',
  `action_time` datetime NOT NULL COMMENT '动作时间',
  `from_status` tinyint COMMENT '动作前状态',
  `to_status` tinyint COMMENT '动作后状态',
  `operator_id` bigint COMMENT '操作人ID（系统触发为空）',
  `operator_name` varchar(50) COMMENT '操作人姓名（系统触发为空）',
  `action_note` varchar(500) COMMENT '动作说明',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_call_log_call` (`call_id`),
  KEY `idx_call_log_time` (`action_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='听班呼叫流水';

-- ----------------------------
-- biz_duty_log  总值班值班日志
-- ----------------------------
CREATE TABLE `biz_duty_log` (
  `id` bigint NOT NULL COMMENT '主键',
  `duty_date` date NOT NULL DEFAULT (curdate()) COMMENT '值班日期',
  `shift_type` tinyint NOT NULL DEFAULT '0' COMMENT '班次 1-白班 2-夜班（1-白班 2-夜班）',
  `roster_id` bigint COMMENT '所属排班行 biz_duty_roster.id',
  `employee_id` bigint NOT NULL DEFAULT '0' COMMENT '值班人',
  `employee_name` varchar(64) COMMENT '值班人姓名（快照）',
  `log_type` tinyint NOT NULL DEFAULT '1' COMMENT '记录类型 1-值班事件 2-遗留事项 3-巡查记录（1-值班事件 2-遗留事项 3-巡查记录）',
  `happen_time` datetime COMMENT '事件发生时间',
  `title` varchar(200) NOT NULL DEFAULT '' COMMENT '标题',
  `content` varchar(2000) COMMENT '事件经过',
  `handle_result` varchar(1000) COMMENT '处理情况',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态 0-待处理 1-已处理 2-已交班（0-待处理 1-已处理 2-已交班）',
  `handover_emp_id` bigint COMMENT '接班人',
  `handover_emp_name` varchar(64) COMMENT '接班人姓名（快照）',
  `handover_time` datetime COMMENT '交班时间',
  `ack_time` datetime COMMENT '接班人签收时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_log_duty` (`duty_date`,`shift_type`),
  KEY `idx_log_emp` (`employee_id`),
  KEY `idx_log_handover` (`handover_emp_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='总值班值班日志';

-- ----------------------------
-- biz_duty_post  值班点位
-- ----------------------------
CREATE TABLE `biz_duty_post` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `post_code` varchar(32) NOT NULL COMMENT '点位编码',
  `post_name` varchar(64) NOT NULL COMMENT '点位名称',
  `duty_scope` tinyint NOT NULL DEFAULT '1' COMMENT '责任范围（1-全院行政 2-急诊 3-感染 4-总务 5-信息）',
  `org_type` tinyint NOT NULL DEFAULT '3' COMMENT '排班单元类型（1-科室 2-病区 3-全院）',
  `org_id` bigint NOT NULL DEFAULT '0' COMMENT '排班单元ID（全院级为0）',
  `role_type` tinyint NOT NULL DEFAULT '1' COMMENT '班内角色（1-主班 2-副班）',
  `duty_level` tinyint NOT NULL DEFAULT '0' COMMENT '值班层级（0-不适用 1-一线 2-二线 3-三线）',
  `attend_mode` tinyint NOT NULL DEFAULT '3' COMMENT '响应形态（1-坐班 2-听班 3-留院值班）',
  `shift_id` bigint NOT NULL DEFAULT '0' COMMENT '标准班次ID',
  `required_staff_type` tinyint COMMENT '应到岗位类别（1-医生 2-护理 3-医技 4-药学 5-收费 6-行政其他，空-不限）',
  `phone` varchar(32) COMMENT '点位值班电话',
  `sort_no` int NOT NULL DEFAULT '0' COMMENT '排序号',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-启用）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  `duty_type_id` bigint COMMENT '值班类型ID（院级点位挂类型，科室点位为空）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_duty_post_code` (`post_code`),
  KEY `idx_duty_post_org` (`org_type`,`org_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='值班点位';

-- ----------------------------
-- biz_duty_roster  全院总值班排班
-- ----------------------------
CREATE TABLE `biz_duty_roster` (
  `id` bigint NOT NULL COMMENT '主键',
  `duty_date` date NOT NULL COMMENT '值班日期',
  `shift_type` tinyint NOT NULL DEFAULT '1' COMMENT '班次（1-白班 2-夜班 00-次日08）',
  `role_type` tinyint NOT NULL DEFAULT '1' COMMENT '班内角色（1-主班 2-副班）',
  `employee_id` bigint NOT NULL DEFAULT '0' COMMENT '值班人',
  `employee_name` varchar(50) COMMENT '值班人姓名',
  `dept_id` bigint COMMENT '值班人原属科室ID',
  `dept_name` varchar(100) COMMENT '值班人原属科室名称（快照）',
  `phone` varchar(32) COMMENT '值班联系电话',
  `start_time` varchar(5) COMMENT '班次开始时间（HH:mm）',
  `end_time` varchar(5) COMMENT '班次结束时间（HH:mm）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-有效 0-停用）',
  `publish_status` tinyint NOT NULL DEFAULT '0' COMMENT '发布态（0-草稿 1-待审核 2-已发布 3-调班中 4-已变更）',
  `substitute_emp_id` bigint COMMENT '临时换班后的实际值班人',
  `substitute_emp_name` varchar(50) COMMENT '换班后实际值班人姓名（快照）',
  `substitute_time` datetime COMMENT '换班时间',
  `substitute_reason` varchar(200) COMMENT '换班原因',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `shift_id` bigint COMMENT '标准班次ID',
  `post_id` bigint COMMENT '值班点位ID',
  `staff_schedule_id` bigint COMMENT '员工排班ID',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  `duty_type_id` bigint COMMENT '值班类型ID（院级值守行冗余一列，列表按线筛）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_duty_post_date` (`post_id`,`duty_date`),
  KEY `idx_duty_date` (`duty_date`),
  KEY `idx_duty_emp` (`employee_id`),
  KEY `idx_duty_sub` (`substitute_emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='全院总值班排班';

-- ----------------------------
-- biz_duty_type  值班类型（值班线）
-- ----------------------------
CREATE TABLE `biz_duty_type` (
  `id` bigint NOT NULL COMMENT '主键',
  `type_code` varchar(32) NOT NULL COMMENT '类型编码',
  `type_name` varchar(64) NOT NULL COMMENT '类型名称（医疗总值班/护理总值班/行政总值班/院领导带班…）',
  `manage_dept_id` bigint NOT NULL COMMENT '归口科室ID（这一条值班线由哪个部门排班）',
  `manage_dept_name` varchar(100) COMMENT '归口科室名称（快照）',
  `required_staff_type` tinyint COMMENT '应到岗位类别（1-医生 2-护理 3-医技 4-药学 5-收费 6-行政其他，空-不限）',
  `required_roles` varchar(200) COMMENT '允许的角色ID（逗号分隔，空-不限）',
  `leader_layer` tinyint COMMENT '是否需要院领导带班层（1-是 0-否）',
  `sort_no` int COMMENT '排序号',
  `status` tinyint COMMENT '状态（1-启用 0-停用）',
  `remark` varchar(200) COMMENT '备注',
  `create_by` varchar(64) COMMENT '创建人',
  `create_time` datetime COMMENT '创建时间',
  `update_by` varchar(64) COMMENT '更新人',
  `update_time` datetime COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-已删除）',
  `create_by_id` bigint COMMENT '创建人ID',
  `update_by_id` bigint COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_duty_type_code` (`type_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='值班类型（值班线）';

-- ----------------------------
-- biz_emergency  急诊记录
-- ----------------------------
CREATE TABLE `biz_emergency` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `emergency_no` varchar(32) NOT NULL COMMENT '急诊号',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_no` varchar(32) NOT NULL DEFAULT '' COMMENT '患者号',
  `patient_name` varchar(50) NOT NULL COMMENT '患者姓名',
  `gender` tinyint COMMENT '性别（1-男 2-女 9-未知）',
  `age` int COMMENT '年龄',
  `phone` varchar(20) COMMENT '联系电话',
  `chief_complaint` text COMMENT '主诉',
  `triage_level` tinyint NOT NULL DEFAULT '3' COMMENT '分诊级别（1-I级濒危 2-II级危重 3-III级急症 4-IV级非急症）',
  `zone` varchar(20) COMMENT '区域（红区/黄区/绿区）',
  `green_channel` varchar(50) COMMENT '绿色通道（胸痛中心/卒中中心/创伤中心/无）',
  `dept_id` bigint COMMENT '接诊科室ID',
  `dept_name` varchar(100) COMMENT '接诊科室',
  `doctor_id` bigint COMMENT '接诊医生ID',
  `doctor_name` varchar(50) COMMENT '接诊医生',
  `assign_type` tinyint NOT NULL DEFAULT '0' COMMENT '派单方式',
  `unassigned_reason` varchar(200) COMMENT '未派单原因',
  `target_see_minutes` int COMMENT '该分诊级别的应接诊时限',
  `vital_signs` text COMMENT '生命体征',
  `consciousness` tinyint COMMENT '意识状态（1-清楚 2-对声音有反应 3-对疼痛有反应 4-无反应）',
  `mews_score` int COMMENT 'MEWS 评分（0-14，WS/T 810—2022 五项版现算快照）',
  `last_reeval_time` datetime COMMENT '最近一次分诊复评时间',
  `reeval_count` int NOT NULL DEFAULT '0' COMMENT '分诊复评次数',
  `diagnosis` text COMMENT '初步诊断',
  `treatment` text COMMENT '处理措施',
  `emergency_status` tinyint COMMENT '急诊状态（1-候诊 2-诊治中 3-留观 4-转住院 5-离院 6-死亡）',
  `observation_bed` varchar(20) COMMENT '留观床位号',
  `observation_ward_id` bigint COMMENT '留观病区ID',
  `observation_bed_id` bigint COMMENT '留观床位ID',
  `observation_start_time` datetime COMMENT '开始留观时间',
  `observation_end_time` datetime COMMENT '结束留观时间（转住院/离院/死亡时写入）',
  `admission_id` bigint COMMENT '转住院产生的入院记录ID',
  `admission_time` datetime COMMENT '入急诊时间',
  `diagnosis_time` datetime COMMENT '开始诊治时间',
  `finish_time` datetime COMMENT '结束时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500),
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_emergency_no` (`emergency_no`),
  KEY `idx_patient_id` (`patient_id`),
  KEY `idx_triage_level` (`triage_level`),
  KEY `idx_emergency_status` (`emergency_status`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_observation_bed_id` (`observation_bed_id`),
  KEY `idx_admission_id` (`admission_id`),
  KEY `idx_emg_status_admit` (`emergency_status`,`admission_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='急诊记录';

-- ----------------------------
-- biz_emergency_handover  急诊交班单
-- ----------------------------
CREATE TABLE `biz_emergency_handover` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `handover_no` varchar(32) NOT NULL COMMENT '交班单号',
  `dept_id` bigint NOT NULL DEFAULT '0' COMMENT '交班科室ID',
  `dept_name` varchar(100) NOT NULL COMMENT '交班科室名称（快照）',
  `from_emp_id` bigint NOT NULL DEFAULT '0' COMMENT '交出人员工ID',
  `from_emp_name` varchar(50) NOT NULL COMMENT '交出人姓名（快照）',
  `take_emp_id` bigint NOT NULL DEFAULT '0' COMMENT '接班人员工ID',
  `take_emp_name` varchar(50) NOT NULL COMMENT '接班人姓名',
  `shift_name` varchar(32) COMMENT '班次名',
  `handover_type` tinyint NOT NULL DEFAULT '1' COMMENT '交班类型（0-班次交班 1-班内过户）',
  `shift_id` bigint DEFAULT NULL COMMENT '班次ID（按交出人排班取，查不到为空）',
  `schedule_date` date DEFAULT NULL COMMENT '班次所属排班日期（跨零点班归起班日）',
  `shift_handover_key` varchar(64) GENERATED ALWAYS AS (CASE WHEN `handover_type` = 0 AND `shift_id` IS NOT NULL AND `schedule_date` IS NOT NULL THEN CONCAT(`dept_id`, '-', `shift_id`, '-', `schedule_date`) END) STORED COMMENT '班次交班唯一键（科室-班次-排班日；过户行为 NULL 不参与判重）',
  `period_begin` datetime NOT NULL DEFAULT (now()) COMMENT '本班区间起',
  `period_end` datetime NOT NULL DEFAULT (now()) COMMENT '本班区间止',
  `pending_count` int NOT NULL DEFAULT '0' COMMENT '本次移交未闭环人数（定格）',
  `pool_count` int NOT NULL DEFAULT '0' COMMENT '其中交班前无人指派的条数',
  `overdue_count` int NOT NULL DEFAULT '0' COMMENT '其中候诊已超时的条数（定格）',
  `observation_count` int NOT NULL DEFAULT '0' COMMENT '其中留观中的条数（定格）',
  `obs_over_limit_count` int NOT NULL DEFAULT '0' COMMENT '其中留观已超时限的条数（定格）',
  `remark` varchar(500) COMMENT '整单交代备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标记（0-未删除 1-已删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_handover_no` (`handover_no`),
  UNIQUE KEY `uk_shift_handover` (`shift_handover_key`),
  KEY `idx_ho_dept_time` (`dept_id`,`period_end`),
  KEY `idx_ho_shift` (`dept_id`,`shift_id`,`schedule_date`),
  KEY `idx_ho_from` (`from_emp_id`,`period_end`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='急诊交班单';

-- ----------------------------
-- biz_emergency_handover_item  急诊交班明细
-- ----------------------------
CREATE TABLE `biz_emergency_handover_item` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `handover_id` bigint NOT NULL COMMENT '交班单ID',
  `emergency_id` bigint NOT NULL COMMENT '急诊记录ID',
  `emergency_no` varchar(32) NOT NULL DEFAULT '' COMMENT '急诊号（快照）',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID',
  `patient_name` varchar(50) NOT NULL COMMENT '患者姓名（快照）',
  `triage_level` tinyint COMMENT '分诊级别',
  `mews_score` int COMMENT 'MEWS 评分（交班时定格）',
  `reeval_due` tinyint COMMENT '交班时是否待复评（0-否 1-是）',
  `emergency_status` tinyint NOT NULL DEFAULT '0' COMMENT '交班时该患者的急诊状态（1-候诊 2-诊治中 3-留观）',
  `from_doctor_id` bigint COMMENT '交班时的负责医生ID',
  `from_doctor_name` varchar(50) COMMENT '交班时的负责医生姓名（快照）',
  `take_doctor_id` bigint NOT NULL DEFAULT '0' COMMENT '接续责任人',
  `take_doctor_name` varchar(50) NOT NULL COMMENT '接续责任人姓名（快照）',
  `disposition` varchar(100) NOT NULL DEFAULT '' COMMENT '去向/处置交代',
  `handover_note` varchar(300) COMMENT '逐条补充交代（过敏史/管路/家属联系方式等，截到 300）',
  `wait_minutes` bigint COMMENT '候诊已等多久',
  `obs_hours` int COMMENT '已留观小时数',
  `overdue_level` tinyint NOT NULL DEFAULT '0' COMMENT '超时档位定格（0-未超时 1-超时 2-严重超时）',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标记（0-未删除 1-已删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_handover_item` (`handover_id`,`emergency_id`),
  KEY `idx_hi_emergency` (`emergency_id`),
  KEY `idx_hi_take` (`take_doctor_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='急诊交班明细';

-- ----------------------------
-- biz_emergency_reeval  急诊分诊复评流水
-- ----------------------------
CREATE TABLE `biz_emergency_reeval` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `emergency_id` bigint NOT NULL COMMENT '急诊记录ID',
  `emergency_no` varchar(32) NOT NULL COMMENT '急诊号（快照）',
  `patient_name` varchar(50) NOT NULL COMMENT '患者姓名（快照）',
  `triage_level_before` tinyint COMMENT '复评前分诊级别（1-I级濒危 2-II级危重 3-III级急症 4-IV级非急症）',
  `triage_level_after` tinyint NOT NULL COMMENT '复评后分诊级别（只升不降）',
  `mews_score` int COMMENT '复评时 MEWS 评分（0-14）',
  `consciousness` tinyint COMMENT '复评时意识状态（1-清楚 2-对声音有反应 3-对疼痛有反应 4-无反应）',
  `vital_signs` text COMMENT '复评时生命体征（JSON 快照）',
  `reason` varchar(500) NOT NULL COMMENT '复评原因',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_reeval_emergency` (`emergency_id`),
  KEY `idx_reeval_no` (`emergency_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='急诊分诊复评流水';
