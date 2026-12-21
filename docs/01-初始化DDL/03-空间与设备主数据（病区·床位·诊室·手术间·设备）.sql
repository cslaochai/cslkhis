-- 领域：03-空间与设备主数据（病区·床位·诊室·手术间·设备）
-- 库：hn_biz_his    表数：20
-- 说明：DDL 快照（dev 库 SHOW CREATE TABLE 于 2026-12-04 导出，无 DROP / 无数据）。建表语句彼此独立，不含外键约束。
-- 口径：姓名/名称快照列与操作人列（create_by·update_by·*_by·*_name·name）不留 DEFAULT，漏填直接报错；其余 NOT NULL 列保留库上的 DEFAULT。

-- ----------------------------
-- biz_device_rental_item  设备共享调配申请明细
-- ----------------------------
CREATE TABLE `biz_device_rental_item` (
  `id` bigint NOT NULL COMMENT '主键',
  `order_id` bigint NOT NULL COMMENT '申请单ID',
  `equipment_id` bigint NOT NULL COMMENT '设备台账ID',
  `equipment_code` varchar(32) COMMENT '设备台账编码',
  `equipment_name` varchar(200) COMMENT '设备名称',
  `requested_brand` varchar(100) COMMENT '期望品牌（可空）',
  `requested_model` varchar(100) COMMENT '期望型号（可空）',
  `device_no` varchar(32) COMMENT '实际发放设备编号（IoT 泵为 PUMP-xx，普通设备为资产编码）',
  `device_type` varchar(32) COMMENT '设备类型（IoT 设备才有，用于绑定遥测）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-待发放 2-使用中 3-待验收 4-已归还 5-已取消）',
  `issue_time` datetime COMMENT '发放时间',
  `return_time` datetime COMMENT '归还时间',
  `accept_time` datetime COMMENT '验收时间',
  `bind_id` bigint COMMENT 'IoT 设备—患者绑定ID（普通设备为空）',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人员工ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人员工ID',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-已删除）',
  PRIMARY KEY (`id`),
  KEY `idx_device_rental_item_order` (`order_id`),
  KEY `idx_device_rental_item_device` (`device_no`),
  KEY `idx_device_rental_item_equipment` (`equipment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备共享调配申请明细';

-- ----------------------------
-- biz_device_rental_order  设备共享调配申请单
-- ----------------------------
CREATE TABLE `biz_device_rental_order` (
  `id` bigint NOT NULL COMMENT '主键',
  `order_no` varchar(40) NOT NULL COMMENT '申请单号',
  `applicant_dept_id` bigint NOT NULL COMMENT '申请科室ID',
  `applicant_dept_name` varchar(100) NOT NULL COMMENT '申请科室名称',
  `applicant_id` bigint NOT NULL COMMENT '申请人员工ID',
  `applicant_name` varchar(64) NOT NULL COMMENT '申请人姓名',
  `patient_id` bigint COMMENT '患者ID（科室级借用可为空）',
  `admission_id` bigint COMMENT '住院就诊ID（患者级借用）',
  `patient_name` varchar(100) COMMENT '患者姓名快照',
  `bed_no` varchar(20) COMMENT '床位号快照',
  `ward_id` bigint COMMENT '病区ID快照',
  `ward_name` varchar(100) COMMENT '病区名称快照',
  `purpose` varchar(500) COMMENT '临床用途/借用原因',
  `urgency` tinyint NOT NULL DEFAULT '1' COMMENT '紧急程度（1-普通 2-紧急 3-急救）',
  `expect_return_time` datetime COMMENT '预计归还时间',
  `delivery_place` varchar(200) COMMENT '送达地点',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-待审批 2-待发放 3-使用中 4-待验收 5-已完成 6-已取消 7-已驳回）',
  `approve_by` varchar(64) COMMENT '审批人',
  `approve_by_id` bigint COMMENT '审批人员工ID',
  `approve_time` datetime COMMENT '审批时间',
  `approve_remark` varchar(500) COMMENT '审批意见',
  `issue_by` varchar(64) COMMENT '发放人',
  `issue_by_id` bigint COMMENT '发放人员工ID',
  `issue_time` datetime COMMENT '发放时间',
  `return_by` varchar(64) COMMENT '归还申请人',
  `return_by_id` bigint COMMENT '归还申请人员工ID',
  `return_time` datetime COMMENT '申请归还时间',
  `return_reason` varchar(500) COMMENT '归还原因/设备状态',
  `accept_by` varchar(64) COMMENT '验收人',
  `accept_by_id` bigint COMMENT '验收人员工ID',
  `accept_time` datetime COMMENT '验收时间',
  `accept_remark` varchar(500) COMMENT '验收意见',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人员工ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人员工ID',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-已删除）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_device_rental_order_no` (`order_no`),
  KEY `idx_device_rental_status` (`status`),
  KEY `idx_device_rental_admission` (`admission_id`),
  KEY `idx_device_rental_dept` (`applicant_dept_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备共享调配申请单';

-- ----------------------------
-- biz_equipment_maintain  设备维保记录
-- ----------------------------
CREATE TABLE `biz_equipment_maintain` (
  `id` bigint NOT NULL COMMENT '维保记录ID',
  `equipment_id` bigint NOT NULL DEFAULT '0' COMMENT '设备ID',
  `equipment_code` varchar(32) COMMENT '设备编码（快照）',
  `equipment_name` varchar(200) COMMENT '设备名称（快照）',
  `maintain_type` tinyint NOT NULL DEFAULT '0' COMMENT '维保类型（1-保养 2-维修 3-巡检）',
  `maintain_date` date NOT NULL DEFAULT (curdate()) COMMENT '维保日期',
  `next_maintain_date` date COMMENT '下次维保日期',
  `cost` decimal(12,2) COMMENT '费用（元）',
  `fault_desc` varchar(500) COMMENT '故障描述',
  `handle_result` varchar(500) COMMENT '处理结果',
  `maintain_result` tinyint NOT NULL DEFAULT '1' COMMENT '维保结果（0-异常 1-正常）',
  `handler_name` varchar(50) COMMENT '维保人',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_bem_equipment` (`equipment_id`),
  KEY `idx_bem_date` (`maintain_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备维保记录';

-- ----------------------------
-- biz_equipment_maintain_plan  设备维保计划
-- ----------------------------
CREATE TABLE `biz_equipment_maintain_plan` (
  `id` bigint NOT NULL COMMENT '维保计划ID',
  `plan_year` smallint NOT NULL COMMENT '计划年度',
  `plan_month` tinyint NOT NULL COMMENT '计划月份（1-12）',
  `equipment_id` bigint NOT NULL DEFAULT '0' COMMENT '设备ID',
  `equipment_code` varchar(32) COMMENT '设备编码（快照）',
  `equipment_name` varchar(200) COMMENT '设备名称（快照）',
  `dept_id` bigint COMMENT '使用科室ID（快照）',
  `dept_name` varchar(100) COMMENT '使用科室名称（快照）',
  `maintain_type` tinyint NOT NULL DEFAULT '1' COMMENT '计划类型（1-保养 2-维修 3-巡检）',
  `cycle_days` int NOT NULL DEFAULT '180' COMMENT '本次计划周期（天）',
  `plan_date` date NOT NULL COMMENT '计划执行日期',
  `responsible` tinyint NOT NULL DEFAULT '1' COMMENT '责任方（1-原厂保修 2-第三方维保 3-自修）',
  `budget` decimal(12,2) COMMENT '预算费用（元）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '计划状态（1-待执行 2-已派工 3-已完成 4-已取消）',
  `order_id` bigint COMMENT '最新派工单ID',
  `remark` varchar(255) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pm_plan` (`equipment_id`,`plan_year`,`plan_month`,`maintain_type`,`del_flag`),
  KEY `idx_pm_plan_date` (`plan_date`),
  KEY `idx_pm_plan_status` (`status`,`plan_year`,`plan_month`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备维保计划';

-- ----------------------------
-- biz_equipment_maintain_order  设备维保派工单
-- ----------------------------
CREATE TABLE `biz_equipment_maintain_order` (
  `id` bigint NOT NULL COMMENT '派工单ID',
  `order_no` varchar(32) NOT NULL COMMENT '工单号',
  `plan_id` bigint COMMENT '维保计划ID',
  `equipment_id` bigint NOT NULL DEFAULT '0' COMMENT '设备ID',
  `equipment_code` varchar(32) COMMENT '设备编码（快照）',
  `equipment_name` varchar(200) COMMENT '设备名称（快照）',
  `dept_id` bigint COMMENT '使用科室ID（快照）',
  `dept_name` varchar(100) COMMENT '使用科室名称（快照）',
  `maintain_type` tinyint NOT NULL DEFAULT '1' COMMENT '维保类型（1-保养 2-维修 3-巡检）',
  `responsible` tinyint NOT NULL DEFAULT '1' COMMENT '责任方（1-原厂保修 2-第三方维保 3-设备科自修）',
  `assigner_name` varchar(50) COMMENT '派单人',
  `handler_name` varchar(50) COMMENT '执行人',
  `plan_date` date NOT NULL COMMENT '计划日期',
  `finish_date` date COMMENT '完工日期',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '工单状态（1-待派工 2-已派工 3-已完成 4-已作废）',
  `maintain_id` bigint COMMENT '完工生成的维保记录ID',
  `cost` decimal(12,2) COMMENT '实际费用（元）',
  `maintain_result` tinyint COMMENT '维保结果（0-异常 1-正常）',
  `overdue_days` int NOT NULL DEFAULT '0' COMMENT '建单时已逾期天数',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pm_order_no` (`order_no`),
  KEY `idx_pm_order_plan` (`plan_id`),
  KEY `idx_pm_order_status` (`status`,`plan_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备维保派工单';

-- ----------------------------
-- biz_equipment_metering  设备计量记录
-- ----------------------------
CREATE TABLE `biz_equipment_metering` (
  `id` bigint NOT NULL COMMENT '计量记录ID',
  `equipment_id` bigint NOT NULL DEFAULT '0' COMMENT '设备ID',
  `equipment_code` varchar(32) COMMENT '设备编码（快照）',
  `equipment_name` varchar(200) COMMENT '设备名称（快照）',
  `metering_type` tinyint NOT NULL DEFAULT '0' COMMENT '计量类型（1-强检 2-校准）',
  `metering_date` date NOT NULL DEFAULT (curdate()) COMMENT '计量日期',
  `valid_until` date NOT NULL DEFAULT (curdate()) COMMENT '有效期至',
  `metering_result` tinyint NOT NULL DEFAULT '1' COMMENT '计量结果（1-合格 2-不合格）',
  `cert_no` varchar(64) COMMENT '证书编号',
  `agency` varchar(128) COMMENT '检定/校准机构',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_bemeter_equipment` (`equipment_id`),
  KEY `idx_bemeter_valid` (`valid_until`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备计量记录';

-- ----------------------------
-- biz_infusion_seat  输液室座位
-- ----------------------------
CREATE TABLE `biz_infusion_seat` (
  `id` bigint NOT NULL COMMENT '主键（雪花）',
  `seat_no` varchar(32) NOT NULL COMMENT '座位号',
  `area` varchar(50) NOT NULL DEFAULT '普通区' COMMENT '区域（成人区/儿童区/隔离区等）',
  `seat_status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-空闲 2-占用 3-停用）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `remark` varchar(500),
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_seat_no` (`seat_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='输液室座位';

-- ----------------------------
-- biz_iot_device  物联网设备档案
-- ----------------------------
CREATE TABLE `biz_iot_device` (
  `id` bigint NOT NULL,
  `device_no` varchar(64) NOT NULL,
  `device_type` varchar(32) NOT NULL,
  `power_type` varchar(20) NOT NULL DEFAULT 'mains' COMMENT '供电方式：mains 插电 / mains_backup 插电+后备电池 / battery 电池·换电 / battery_dock 电池·回桩充电',
  `device_name` varchar(128) NOT NULL,
  `dept_id` bigint,
  `dept_name` varchar(64) NOT NULL,
  `location` varchar(128) NOT NULL DEFAULT '',
  `point_level` tinyint NOT NULL DEFAULT '1' COMMENT '点位层级（1-区域报警 2-终端监测）',
  `area_type` tinyint COMMENT '气体区域类型（1-手术部 2-重症医学科 3-抢救室 4-麻醉恢复室 5-内镜中心 6-产房 7-新生儿科 8-血液透析 9-介入导管室 10-高压氧 11-普通病区 12-气源站）',
  `room_id` bigint COMMENT '手术间ID（sys_operation_room.id，区域点为空）',
  `point_no` varchar(32) COMMENT '点位位号（支路/吊塔/治疗带）',
  `supply_source` varchar(64) COMMENT '气源支路（二级减压箱/立管）',
  `bed_no` varchar(32) COMMENT '固定安装床位号（床垫/在床监测类设备专用，其他类型为空）',
  `equipment_id` bigint COMMENT '资产台账绑定的设备台账ID（asset 标签类与 robot 物流机器人共用）',
  `bind_type` varchar(32),
  `bind_id` bigint,
  `fw_version` varchar(64),
  `online` tinyint NOT NULL DEFAULT '0',
  `last_seen` datetime,
  `last_state` varchar(32) NOT NULL DEFAULT '',
  `alarm_flag` tinyint NOT NULL DEFAULT '0',
  `enabled` tinyint NOT NULL DEFAULT '1',
  `create_by` varchar(64) NOT NULL,
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL,
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `remark` varchar(500),
  `create_by_id` bigint NOT NULL,
  `update_by_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_iot_device_no` (`device_no`,`del_flag`),
  KEY `idx_iot_device_dept` (`dept_id`),
  KEY `idx_iot_device_type_online` (`device_type`,`online`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物联网设备档案';

-- ----------------------------
-- biz_iot_device_bind  物联网设备—患者绑定关系
-- ----------------------------
CREATE TABLE `biz_iot_device_bind` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `device_no` varchar(64) NOT NULL COMMENT '设备编号（扫码得到）',
  `device_type` varchar(32) NOT NULL COMMENT '设备类型（coldchain-药品冷藏 infusion-输液泵 asset-定位信标 env-环境监测 gas-医用气体 bed-智能床垫 dialysis-透析机 cabinet-智能药柜 baby-婴儿腕带 uv-空气消毒机 robot-送药机器人）',
  `patient_id` bigint NOT NULL COMMENT '患者ID',
  `admission_id` bigint NOT NULL COMMENT '住院就诊ID（绑定对象，转床不变）',
  `bed_id` bigint COMMENT '绑定时的床位ID',
  `bed_no` varchar(32) COMMENT '绑定时的床位号',
  `ward_id` bigint COMMENT '绑定时的病区ID',
  `dept_id` bigint COMMENT '绑定时的科室ID',
  `bind_source` tinyint NOT NULL DEFAULT '1' COMMENT '绑定来源（1-扫码 2-手工 3-共享调配）',
  `bind_time` datetime NOT NULL COMMENT '绑定时间',
  `bind_by` varchar(64) NOT NULL COMMENT '绑定人',
  `bind_by_id` bigint NOT NULL COMMENT '绑定人ID',
  `unbind_time` datetime COMMENT '解绑时间',
  `unbind_by` varchar(64) COMMENT '解绑人',
  `unbind_by_id` bigint COMMENT '解绑人ID',
  `unbind_reason` varchar(128) COMMENT '解绑原因（换泵/治疗结束/出院/设备回收）',
  `bind_status` tinyint NOT NULL DEFAULT '1' COMMENT '绑定状态（1-在用 2-已解绑）',
  `remark` varchar(255) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_iot_bind_device` (`device_no`,`bind_status`),
  KEY `idx_iot_bind_admission` (`admission_id`,`bind_status`),
  KEY `idx_iot_bind_status_time` (`bind_status`,`bind_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物联网设备—患者绑定关系';

-- ----------------------------
-- biz_iot_event  物联网设备事件
-- ----------------------------
CREATE TABLE `biz_iot_event` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `device_no` varchar(64) NOT NULL COMMENT '设备编号',
  `device_type` varchar(32) NOT NULL COMMENT '设备类型',
  `dept_id` bigint COMMENT '归属科室ID',
  `event_code` varchar(64) NOT NULL COMMENT '事件码',
  `level` tinyint NOT NULL DEFAULT '1' COMMENT '事件级别（1-提示 2-警告 3-严重）',
  `detail` varchar(500) NOT NULL DEFAULT '' COMMENT '事件描述',
  `data_json` json COMMENT '事件明细数据',
  `seq` bigint NOT NULL DEFAULT '0' COMMENT '设备侧报文序号',
  `ts` datetime NOT NULL COMMENT '事件发生时间',
  `handled_flag` tinyint NOT NULL DEFAULT '0' COMMENT '处理标志（0-未处理 1-已处理 2-已忽略）',
  `handle_by_id` bigint COMMENT '处理人ID',
  `handle_by` varchar(64) COMMENT '处理人',
  `handle_time` datetime COMMENT '处理时间',
  `handle_remark` varchar(500) COMMENT '处理说明',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `ward_id` bigint COMMENT '告警发生时病区ID快照',
  `bed_no` varchar(32) COMMENT '告警发生时床号快照',
  `dept_name` varchar(64) COMMENT '归属科室名称快照',
  `ward_name` varchar(64) COMMENT '病区名称快照',
  `location` varchar(128) COMMENT '设备档案位置快照',
  PRIMARY KEY (`id`,`ts`),
  UNIQUE KEY `uk_iot_event_idem` (`device_no`,`seq`,`ts`),
  KEY `idx_iot_event_dev_ts` (`device_no`,`ts`),
  KEY `idx_iot_event_code_ts` (`event_code`,`ts`),
  KEY `idx_iot_event_handle_ts` (`handled_flag`,`ts`),
  KEY `idx_iot_level` (`level`,`handled_flag`,`device_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物联网设备事件'
/*!50500 PARTITION BY RANGE  COLUMNS(ts)
(PARTITION p202611 VALUES LESS THAN ('2026-12-01') ENGINE = InnoDB,
 PARTITION p202612 VALUES LESS THAN ('2027-01-01') ENGINE = InnoDB,
 PARTITION p202701 VALUES LESS THAN ('2027-02-01') ENGINE = InnoDB,
 PARTITION pmax VALUES LESS THAN (MAXVALUE) ENGINE = InnoDB) */;

-- ----------------------------
-- biz_robot_dispatch_order  物流机器人配送任务单
-- ----------------------------
CREATE TABLE `biz_robot_dispatch_order` (
  `id` bigint NOT NULL COMMENT '主键',
  `order_no` varchar(40) NOT NULL COMMENT '配送单号（RB+yyyyMMdd+5位序列）',
  `source_type` varchar(16) NOT NULL DEFAULT 'MANUAL' COMMENT '发起来源：PIVAS静配中心/PHARMACY住院药房/LAB检验科/WAREHOUSE中心库房/CSSD消毒供应/LAUNDRY洗涤中心/MANUAL手工派单',
  `source_dept_name` varchar(100) NOT NULL COMMENT '发起科室/站点名称快照',
  `apply_station_id` bigint COMMENT '发起站点ID',
  `requester_id` bigint COMMENT '发起人员工ID（手工派单取当前登录人，仿真来源可空）',
  `requester_name` varchar(64) COMMENT '发起人姓名快照',
  `goods_type` varchar(16) NOT NULL COMMENT '品类：药品/标本/耗材/器械包/被服',
  `goods_name` varchar(200) NOT NULL COMMENT '物品明细',
  `from_station` varchar(100) NOT NULL COMMENT '取货点（如 B1 中心药房）',
  `from_station_id` bigint COMMENT '取货站点ID',
  `to_floor` int NOT NULL COMMENT '目标楼层',
  `to_station` varchar(100) NOT NULL COMMENT '收货站点（如 12F 护士站）',
  `to_station_id` bigint COMMENT '收货站点ID',
  `priority` tinyint NOT NULL DEFAULT '1' COMMENT '优先级：1-常规 2-批量补货 3-急送',
  `box_count` int NOT NULL DEFAULT '1' COMMENT '箱数',
  `load_kg` double NOT NULL DEFAULT '0' COMMENT '本单总重(kg)',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：1-待调度 2-已派单 3-配送中 4-已签收 5-已取消 6-异常',
  `robot_no` varchar(32) COMMENT '分配机器人编号',
  `signer` varchar(64) COMMENT '签收人',
  `dispatch_by` varchar(64) COMMENT '派单人姓名',
  `dispatch_by_id` bigint COMMENT '派单人员工ID',
  `dispatch_time` datetime COMMENT '派单时间',
  `complete_time` datetime COMMENT '签收完成时间',
  `total_sec` int COMMENT '全程用时(秒)',
  `elevator_sec` int COMMENT '乘梯用时(秒，含排队)',
  `queue_sec` int COMMENT '梯口排队(秒)',
  `ride_sec` int COMMENT '轿厢运行(秒)',
  `odometer_m` double COMMENT '本单里程(米)',
  `cancel_reason` varchar(500) COMMENT '取消原因',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人员工ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人员工ID',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-已删除）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_robot_dispatch_no` (`order_no`),
  KEY `idx_robot_dispatch_status` (`status`),
  KEY `idx_robot_dispatch_robot` (`robot_no`),
  KEY `idx_robot_dispatch_source` (`source_type`),
  KEY `idx_robot_dispatch_to_station` (`to_station_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物流机器人配送任务单';

-- ----------------------------
-- biz_robot_station  物流机器人收发站点
-- ----------------------------
CREATE TABLE `biz_robot_station` (
  `id` bigint NOT NULL COMMENT '主键',
  `station_code` varchar(32) NOT NULL COMMENT '站点编码',
  `station_name` varchar(64) NOT NULL COMMENT '站点名称',
  `station_type` tinyint NOT NULL DEFAULT '9' COMMENT '站点类型（1-护士站 2-药房 3-静配 4-医技 5-消毒供应 6-库房 7-被服 8-充电桩 9-中转驿站）',
  `building` varchar(32) NOT NULL DEFAULT '' COMMENT '楼栋',
  `floor_no` int NOT NULL DEFAULT '1' COMMENT '楼层（B1 为 -1）',
  `dept_id` bigint COMMENT '归属科室ID（仅归属参考，不参与调度）',
  `dept_name` varchar(100) NOT NULL COMMENT '归属科室名称快照',
  `pickup_enabled` tinyint NOT NULL DEFAULT '1' COMMENT '可作取货点（1-是 0-否）',
  `receive_enabled` tinyint NOT NULL DEFAULT '1' COMMENT '可作收货点（1-是 0-否）',
  `dock_code` varchar(64) COMMENT '机器人停靠点位编码（厂商地图 point）',
  `service_window` varchar(32) COMMENT '服务时间窗，空为全天',
  `map_x` double COMMENT '仿真地图横坐标',
  `map_y` double COMMENT '仿真地图纵坐标',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-启用 0-停用）',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人员工ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人员工ID',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-已删除）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_robot_station_code` (`station_code`),
  KEY `idx_robot_station_type` (`station_type`),
  KEY `idx_robot_station_floor` (`building`,`floor_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物流机器人收发站点';

-- ----------------------------
-- sys_bed  床位
-- ----------------------------
CREATE TABLE `sys_bed` (
  `bed_id` bigint NOT NULL COMMENT '床位ID',
  `bed_no` varchar(16) NOT NULL COMMENT '床位号',
  `ward_id` bigint NOT NULL COMMENT '病区ID',
  `room_id` bigint COMMENT '病室ID（sys_ward_room.id）',
  `dept_id` bigint NOT NULL DEFAULT '0' COMMENT '科室ID',
  `bed_type` varchar(32) COMMENT '床位类型（normal-普通 RESCUE-抢救 OBSERVE-留观 MONITOR-监护 ICU-重症 VIP-特需）',
  `bed_status` tinyint NOT NULL DEFAULT '1' COMMENT '床位状态（0-维修 1-空闲 2-占用 3-锁定）',
  `patient_id` bigint COMMENT '当前占用患者ID',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`bed_id`),
  UNIQUE KEY `uk_bed_no` (`ward_id`,`bed_no`),
  KEY `idx_ward_id` (`ward_id`),
  KEY `idx_bed_status` (`bed_status`),
  KEY `idx_bed_room` (`room_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='床位';

-- ----------------------------
-- sys_clinic_room  诊室
-- ----------------------------
CREATE TABLE `sys_clinic_room` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `name` varchar(100) NOT NULL COMMENT '诊室名称',
  `queue_prefix` varchar(2) COMMENT '呼叫代号（队列号前缀，如A/B/C…）',
  `code` varchar(100) NOT NULL DEFAULT '' COMMENT '诊室编号（科室内部顺序号 A01、A02…）',
  `location` varchar(200) NOT NULL DEFAULT '' COMMENT '地理位置',
  `dept_id` bigint NOT NULL DEFAULT '0' COMMENT '所属科室ID',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '诊室状态（1-启用 0-停用）',
  `remark` varchar(255) COMMENT '备注信息',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='诊室';

-- ----------------------------
-- sys_equipment  医疗设备台账
-- ----------------------------
CREATE TABLE `sys_equipment` (
  `id` bigint NOT NULL COMMENT '主键',
  `equipment_code` varchar(32) NOT NULL COMMENT '设备编码',
  `equipment_name` varchar(200) NOT NULL COMMENT '设备名称',
  `category` tinyint NOT NULL DEFAULT '0' COMMENT '设备类别（1-大型影像设备 2-检验分析设备 3-生命支持设备 4-手术室设备 5-监护急救设备 6-康复理疗设备 7-其他设备 8-物流设备 9-消毒供应设备 10-后勤保障设备）',
  `dept_id` bigint COMMENT '使用科室ID',
  `dept_name` varchar(100) COMMENT '使用科室名称',
  `brand` varchar(100) COMMENT '品牌',
  `model` varchar(100) COMMENT '型号',
  `serial_no` varchar(64) COMMENT '设备序列号（一机一号）',
  `supplier_id` bigint COMMENT '供应商ID',
  `supplier_name` varchar(128) COMMENT '供应商名称（快照）',
  `purchase_date` date COMMENT '购置日期',
  `purchase_price` decimal(14,2) COMMENT '购置价格(元)',
  `purchase_order_id` bigint COMMENT '来源采购订单ID（采购验收生成时写入）',
  `purchase_detail_id` bigint COMMENT '来源采购明细ID',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-在用 2-停用 3-维修中 4-报废）',
  `rentable` tinyint NOT NULL DEFAULT '0' COMMENT '是否进入共享池（0-否 1-是）',
  `maintain_cycle_days` int COMMENT '维保周期(天)',
  `last_maintain_date` date COMMENT '最近维保日期',
  `warranty_end` date COMMENT '保修到期日',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_equipment_code` (`equipment_code`),
  KEY `idx_purchase_order` (`purchase_order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='医疗设备台账';

-- ----------------------------
-- sys_operation_room  手术间
-- ----------------------------
CREATE TABLE `sys_operation_room` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `room_code` varchar(32) NOT NULL COMMENT '手术间编码',
  `room_name` varchar(64) NOT NULL COMMENT '手术间名称',
  `location` varchar(200) COMMENT '位置',
  `sort_order` int NOT NULL DEFAULT '1' COMMENT '总表列顺序（升序）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-启用 0-停用）',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_room_code` (`room_code`),
  UNIQUE KEY `uk_room_name` (`room_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='手术间';

-- ----------------------------
-- sys_ward  病区
-- ----------------------------
CREATE TABLE `sys_ward` (
  `ward_id` bigint NOT NULL COMMENT '病区ID',
  `ward_code` varchar(32) NOT NULL COMMENT '病区编码',
  `ward_name` varchar(64) NOT NULL COMMENT '病区名称',
  `dept_id` bigint NOT NULL DEFAULT '0' COMMENT '所属科室ID',
  `total_beds` int NOT NULL DEFAULT '0' COMMENT '总床位数',
  `occupied_beds` int NOT NULL DEFAULT '0' COMMENT '已占用床位数',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-正常）',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`ward_id`),
  UNIQUE KEY `uk_ward_code` (`ward_code`),
  KEY `idx_dept_id` (`dept_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='病区';

-- ----------------------------
-- sys_ward_dept  病区-科室多对多（病区收治范围）。可跨科收治，床位可分专科优先床与机动床
-- ----------------------------
CREATE TABLE `sys_ward_dept` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `ward_id` bigint NOT NULL COMMENT '病区ID（sys_ward.ward_id）',
  `dept_id` bigint NOT NULL COMMENT '科室ID（sys_department.id）',
  `is_primary` tinyint NOT NULL DEFAULT '0' COMMENT '是否本位科室（1-是 0-否）。每个病区有且仅有一条为 1，且必须与 sys_ward.dept_id 一致',
  `bed_quota` int COMMENT '该科室在本病区的专科优先床数（NULL=不限额，剩余为机动床）',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序号（越小越靠前，影响病区下科室展示顺序）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ward_dept` (`ward_id`,`dept_id`) COMMENT '同一病区同一科室只允许一条',
  KEY `idx_dept_id` (`dept_id`) COMMENT '按科室反查可收治的病区'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='病区-科室多对多（病区收治范围）。可跨科收治，床位可分专科优先床与机动床';

-- ----------------------------
-- sys_ward_room  病室（病区 → 病室 → 床位三级空间）
-- 删除一律物理删：唯一键 uk_ward_room_no 不含 del_flag，软删的行会继续占着房间号键位
-- ----------------------------
CREATE TABLE `sys_ward_room` (
  `id` bigint NOT NULL COMMENT '病室ID（雪花）',
  `ward_id` bigint NOT NULL COMMENT '病区ID（sys_ward.ward_id）',
  `dept_id` bigint NOT NULL COMMENT '科室ID',
  `room_no` varchar(16) NOT NULL COMMENT '房间号（病区内唯一）',
  `room_name` varchar(64) NOT NULL COMMENT '房间名称',
  `room_type` tinyint NOT NULL DEFAULT '3' COMMENT '房间类型（1-单人间 2-双人间 3-三人间 4-四人间及以上 5-隔离间）',
  `sort_no` int NOT NULL DEFAULT '0' COMMENT '排序号（病区内展示顺序）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-启用）',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ward_room_no` (`ward_id`,`room_no`),
  KEY `idx_room_ward_sort` (`ward_id`,`sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='病室（病区下的空间单元）';

-- ----------------------------
-- sys_ward_nurse_bed  责任护士包干床位（按床位分片到人，可按班次分套）
-- ----------------------------
CREATE TABLE `sys_ward_nurse_bed` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `ward_id` bigint NOT NULL COMMENT '病区ID',
  `bed_id` bigint NOT NULL COMMENT '床位ID',
  `bed_no` varchar(16) NOT NULL COMMENT '床位号（快照）',
  `nurse_id` bigint NOT NULL COMMENT '责任护士ID（员工ID）',
  `nurse_name` varchar(50) NOT NULL COMMENT '责任护士姓名（快照）',
  `shift` tinyint NOT NULL DEFAULT '0' COMMENT '班次（0-不限 1-白班 2-夜班）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-生效 0-停用）',
  `effective_time` datetime COMMENT '生效时间',
  `expire_time` datetime COMMENT '失效时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_nurse_bed_shift` (`ward_id`,`bed_id`,`shift`),
  KEY `idx_wnb_nurse` (`nurse_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='责任护士包干床位（按床位分片到人，可按班次分套）';
