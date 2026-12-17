-- 564-员工资格证书到期预警与换证留痕
-- 目的：支持资格证书到期预警（定时扫描→站内信通知医务科/护理部）与换证登记留痕。
-- 说明：预警记录按 (qualification_id, stage, valid_until) 唯一，换证更新有效期后可重新触发。

CREATE TABLE IF NOT EXISTS `sys_employee_qualification_renewal` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `qualification_id` bigint NOT NULL COMMENT '资格证书ID',
  `employee_id` bigint NOT NULL COMMENT '员工ID',
  `cert_type` varchar(8) NOT NULL COMMENT '证书类型（1-医师资格证 2-医师执业证 3-护士执业证 4-药师资格证 5-技术职称聘书 9-其他）',
  `old_cert_no` varchar(64) NOT NULL COMMENT '原证书编号',
  `new_cert_no` varchar(64) NOT NULL COMMENT '新证书编号',
  `old_issue_date` date COMMENT '原发证日期',
  `new_issue_date` date COMMENT '新发证日期',
  `old_valid_until` date COMMENT '原有效期至',
  `new_valid_until` date COMMENT '新有效期至',
  `issue_org` varchar(8) COMMENT '发证机关',
  `remark` varchar(512) COMMENT '换证备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_qualification` (`qualification_id`),
  KEY `idx_employee` (`employee_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='员工资格证书换证记录';

CREATE TABLE IF NOT EXISTS `sys_employee_qualification_notify` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `qualification_id` bigint NOT NULL COMMENT '资格证书ID',
  `employee_id` bigint NOT NULL COMMENT '员工ID',
  `cert_type` varchar(8) NOT NULL COMMENT '证书类型（1-医师资格证 2-医师执业证 3-护士执业证 4-药师资格证 5-技术职称聘书 9-其他）',
  `stage` tinyint NOT NULL COMMENT '预警阶段（1-临期 2-已过期）',
  `valid_until` date NOT NULL COMMENT '发送时的证书有效期至',
  `receiver_scope` varchar(16) NOT NULL COMMENT '接收范围（MEDICAL-医务科 NURSING-护理部）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cert_stage_valid` (`qualification_id`,`stage`,`valid_until`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='员工资格证书到期预警发送记录';