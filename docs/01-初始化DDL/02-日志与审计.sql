-- 领域：02-日志与审计
-- 库：hn_biz_his    表数：7
-- 说明：DDL 快照（dev 库 SHOW CREATE TABLE 于 2026-12-04 导出，无 DROP / 无数据）。建表语句彼此独立，不含外键约束。
-- 口径：姓名/名称快照列与操作人列（create_by·update_by·*_by·*_name·name）不留 DEFAULT，漏填直接报错；其余 NOT NULL 列保留库上的 DEFAULT。

-- ----------------------------
-- biz_tsa_token  时间戳令牌台账
-- ----------------------------
CREATE TABLE `biz_tsa_token` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `serial` varchar(64) NOT NULL COMMENT '令牌序列号',
  `digest_hex` char(64) NOT NULL DEFAULT '' COMMENT '被盖时间戳的内容摘要',
  `tsa_time` datetime NOT NULL DEFAULT (now()) COMMENT 'TSA 授时时刻',
  `token_value` text NOT NULL COMMENT '令牌值',
  `algo` varchar(32) NOT NULL DEFAULT 'SHA256withRSA' COMMENT '令牌签名算法',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tsa_serial` (`serial`),
  KEY `idx_tsa_token_time` (`tsa_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='时间戳令牌台账';

-- ----------------------------
-- sys_ai_call_log  AI 调用日志
-- ----------------------------
CREATE TABLE `sys_ai_call_log` (
  `id` bigint NOT NULL COMMENT '主键',
  `capability_key` varchar(64) NOT NULL DEFAULT '' COMMENT '能力标识',
  `biz_type` varchar(32) COMMENT '业务类型',
  `biz_id` bigint COMMENT '业务ID',
  `provider` varchar(32) COMMENT '提供方标识',
  `model` varchar(64) COMMENT '模型名',
  `prompt_version` varchar(32) COMMENT '提示词版本号',
  `input_digest` varchar(512) COMMENT '输入摘要',
  `output_digest` varchar(512) COMMENT '输出摘要',
  `prompt_tokens` int COMMENT '输入 token 数',
  `completion_tokens` int COMMENT '输出 token 数',
  `latency_ms` int COMMENT '调用耗时（毫秒）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1-成功 2-失败 3-超时 4-降级 5-熔断（1-成功 2-失败 3-超时 4-降级 5-熔断）',
  `error_msg` varchar(500) COMMENT '失败原因',
  `operator` varchar(64) COMMENT '调用人',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '调用时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_capability_time` (`capability_key`,`create_time`),
  KEY `idx_biz` (`biz_type`,`biz_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 调用日志';

-- ----------------------------
-- sys_audit_archive_index  审计归档文件台账
-- ----------------------------
CREATE TABLE `sys_audit_archive_index` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `table_name` varchar(64) NOT NULL COMMENT '源表名',
  `partition_name` varchar(64) NOT NULL COMMENT '源分区名',
  `period_start` datetime NOT NULL COMMENT '覆盖起始（含）',
  `period_end` datetime NOT NULL COMMENT '覆盖截止（不含）',
  `row_count` bigint NOT NULL COMMENT '导出行数',
  `file_path` varchar(500) NOT NULL COMMENT '归档文件绝对路径（CSV.gz）',
  `file_size` bigint NOT NULL COMMENT '文件字节数',
  `sha256` char(64) NOT NULL COMMENT '归档文件 SHA-256',
  `archived_by` varchar(64) NOT NULL COMMENT '归档执行人（系统任务固定 system:auditArchive）',
  `archived_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '归档时间',
  `retention_months` int NOT NULL COMMENT '归档时的热层保留月数',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_archive_partition` (`table_name`,`partition_name`),
  KEY `idx_archive_time` (`archived_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='审计归档文件台账';

-- ----------------------------
-- sys_audit_log  审计日志
-- ----------------------------
CREATE TABLE `sys_audit_log` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `user_id` bigint COMMENT '操作人ID',
  `user_name` varchar(64) COMMENT '操作人姓名',
  `module` varchar(50) COMMENT '模块名称',
  `operation` varchar(50) COMMENT '操作类型',
  `target_id` varchar(50) COMMENT '操作对象ID',
  `target_type` varchar(50) COMMENT '操作对象类型',
  `content` text COMMENT '操作内容',
  `ip` varchar(50) COMMENT 'IP地址',
  `status` tinyint COMMENT '状态（1-成功 0-失败）',
  `error_msg` varchar(500) COMMENT '错误信息',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500),
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_module` (`module`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_audit_time_status` (`create_time`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='审计日志';

-- ----------------------------
-- sys_login_log  登录日志
-- ----------------------------
CREATE TABLE `sys_login_log` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `user_name` varchar(64) COMMENT '用户名',
  `user_id` bigint COMMENT '用户ID',
  `real_name` varchar(64) COMMENT '真实姓名',
  `login_ip` varchar(50) COMMENT '登录IP',
  `login_location` varchar(200) COMMENT '登录地点',
  `browser` varchar(100) COMMENT '浏览器类型',
  `os` varchar(100) COMMENT '操作系统',
  `user_agent` varchar(500) COMMENT '用户代理',
  `login_status` tinyint COMMENT '登录状态（0-成功 1-失败）',
  `msg` varchar(200) COMMENT '提示消息',
  `login_time` datetime COMMENT '登录时间',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  PRIMARY KEY (`id`),
  KEY `idx_user_name` (`user_name`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_login_time` (`login_time`),
  KEY `idx_login_status` (`login_status`),
  KEY `idx_login_time_status` (`login_time`,`login_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='登录日志';

-- ----------------------------
-- sys_oper_log  操作日志
-- ----------------------------
CREATE TABLE `sys_oper_log` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `module` varchar(50) COMMENT '业务模块码值（OperModuleEnum code，对齐一级业务域；空=存量记录）',
  `title` varchar(100) COMMENT '功能名（Controller @Tag 名称，粒度为功能点/流程）',
  `business_type` tinyint COMMENT '业务类型（0-其他 1-新增 2-修改 3-删除 4-授权 5-导出 6-导入 7-清空）',
  `method` varchar(200) COMMENT '方法名称',
  `request_method` varchar(10) COMMENT '请求方式（GET/POST/PUT/DELETE）',
  `oper_name` varchar(50) COMMENT '操作人员',
  `oper_id` bigint COMMENT '操作人员ID',
  `dept_name` varchar(100) COMMENT '部门名称',
  `dept_id` bigint COMMENT '部门ID',
  `oper_url` varchar(500) COMMENT '请求URL',
  `oper_ip` varchar(50) COMMENT '操作IP',
  `oper_location` varchar(200) COMMENT '操作地点',
  `oper_param` text COMMENT '请求参数',
  `json_result` text COMMENT '返回参数',
  `status` tinyint COMMENT '操作状态（0-正常 1-异常）',
  `error_msg` text COMMENT '错误消息',
  `oper_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  `trace_id` varchar(64) COMMENT '请求追踪号（X-Trace-Id，与 trace 日志/MDC 同值）',
  `cost_time` bigint COMMENT '消耗时间（毫秒）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`,`oper_time`),
  KEY `idx_oper_time` (`oper_time`),
  KEY `idx_oper_id` (`oper_id`),
  KEY `idx_oper_time_status` (`oper_time`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志'
/*!50500 PARTITION BY RANGE  COLUMNS(oper_time)
(PARTITION p_hist VALUES LESS THAN ('2026-01-01') ENGINE = InnoDB,
 PARTITION p202601 VALUES LESS THAN ('2026-02-01') ENGINE = InnoDB,
 PARTITION p202602 VALUES LESS THAN ('2026-03-01') ENGINE = InnoDB,
 PARTITION p202603 VALUES LESS THAN ('2026-04-01') ENGINE = InnoDB,
 PARTITION p202604 VALUES LESS THAN ('2026-05-01') ENGINE = InnoDB,
 PARTITION p202605 VALUES LESS THAN ('2026-06-01') ENGINE = InnoDB,
 PARTITION p202606 VALUES LESS THAN ('2026-07-01') ENGINE = InnoDB,
 PARTITION p202607 VALUES LESS THAN ('2026-08-01') ENGINE = InnoDB,
 PARTITION p202608 VALUES LESS THAN ('2026-09-01') ENGINE = InnoDB,
 PARTITION p202609 VALUES LESS THAN ('2026-10-01') ENGINE = InnoDB,
 PARTITION p202610 VALUES LESS THAN ('2026-11-01') ENGINE = InnoDB,
 PARTITION p202611 VALUES LESS THAN ('2026-12-01') ENGINE = InnoDB,
 PARTITION p202612 VALUES LESS THAN ('2027-01-01') ENGINE = InnoDB,
 PARTITION p202701 VALUES LESS THAN ('2027-02-01') ENGINE = InnoDB,
 PARTITION p202702 VALUES LESS THAN ('2027-03-01') ENGINE = InnoDB,
 PARTITION p202703 VALUES LESS THAN ('2027-04-01') ENGINE = InnoDB,
 PARTITION p202704 VALUES LESS THAN ('2027-05-01') ENGINE = InnoDB,
 PARTITION p202705 VALUES LESS THAN ('2027-06-01') ENGINE = InnoDB,
 PARTITION p202706 VALUES LESS THAN ('2027-07-01') ENGINE = InnoDB,
 PARTITION p202707 VALUES LESS THAN ('2027-08-01') ENGINE = InnoDB,
 PARTITION p202708 VALUES LESS THAN ('2027-09-01') ENGINE = InnoDB,
 PARTITION p202709 VALUES LESS THAN ('2027-10-01') ENGINE = InnoDB,
 PARTITION p202710 VALUES LESS THAN ('2027-11-01') ENGINE = InnoDB,
 PARTITION p202711 VALUES LESS THAN ('2027-12-01') ENGINE = InnoDB,
 PARTITION p202712 VALUES LESS THAN ('2028-01-01') ENGINE = InnoDB,
 PARTITION p202801 VALUES LESS THAN ('2028-02-01') ENGINE = InnoDB,
 PARTITION p202802 VALUES LESS THAN ('2028-03-01') ENGINE = InnoDB,
 PARTITION p202803 VALUES LESS THAN ('2028-04-01') ENGINE = InnoDB,
 PARTITION p202804 VALUES LESS THAN ('2028-05-01') ENGINE = InnoDB,
 PARTITION p202805 VALUES LESS THAN ('2028-06-01') ENGINE = InnoDB,
 PARTITION p202806 VALUES LESS THAN ('2028-07-01') ENGINE = InnoDB,
 PARTITION p202807 VALUES LESS THAN ('2028-08-01') ENGINE = InnoDB,
 PARTITION p202808 VALUES LESS THAN ('2028-09-01') ENGINE = InnoDB,
 PARTITION p202809 VALUES LESS THAN ('2028-10-01') ENGINE = InnoDB,
 PARTITION p202810 VALUES LESS THAN ('2028-11-01') ENGINE = InnoDB,
 PARTITION p202811 VALUES LESS THAN ('2028-12-01') ENGINE = InnoDB,
 PARTITION p202812 VALUES LESS THAN ('2029-01-01') ENGINE = InnoDB,
 PARTITION pmax VALUES LESS THAN (MAXVALUE) ENGINE = InnoDB) */;

-- ----------------------------
-- sys_print_record  打印台账（标签打印留痕）
-- ----------------------------
CREATE TABLE `sys_print_record` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `biz_type` tinyint NOT NULL COMMENT '业务类型（1-腕带 2-检验标本管 3-血袋 4-静配输液贴 5-口服药袋 6-CSSD器械包 7-病理标本 8-检查影像袋 9-出院记录 10-诊断证明 11-出院证 12-出院结算确认单 13-医疗费用汇总清单 14-出院交接单 15-休息证明）',
  `biz_id` bigint NOT NULL DEFAULT '0' COMMENT '业务对象ID（住院记录/标本管/血袋/静配主单/器械包等业务表主键）',
  `code_value` varchar(64) NOT NULL DEFAULT '' COMMENT '标签码值（腕带住院号/标本号/血袋号/器械包条码）',
  `patient_id` bigint NOT NULL DEFAULT '0' COMMENT '患者ID（按患者聚合查询用，非患者对象填0）',
  `print_no` int NOT NULL DEFAULT '1' COMMENT '第几次打印（1-首次，2起为补打）',
  `print_reason` varchar(200) NOT NULL DEFAULT '' COMMENT '补打原因（print_no>=2 必填）',
  `render_code` varchar(32) NOT NULL DEFAULT '' COMMENT '渲染器标识（代码内写死的版式ID，审计对版用）',
  `paper_spec` varchar(32) NOT NULL DEFAULT '' COMMENT '纸张规格（如 50x25、80x60，取自 sys_config）',
  `printer_name` varchar(64) NOT NULL COMMENT '打印机名称（终端绑定）',
  `terminal_ip` varchar(50) NOT NULL DEFAULT '' COMMENT '打印终端IP',
  `snapshot_json` json COMMENT '打印时字段快照（当时纸上内容的字段值与版式版本）',
  `operator_id` bigint NOT NULL DEFAULT '0' COMMENT '打印人ID',
  `operator_name` varchar(64) NOT NULL COMMENT '打印人姓名',
  `print_time` datetime NOT NULL DEFAULT (now()) COMMENT '打印时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) NOT NULL DEFAULT '' COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_print_no` (`biz_type`,`biz_id`,`print_no`),
  KEY `idx_code_value` (`code_value`),
  KEY `idx_patient_id` (`patient_id`),
  KEY `idx_print_time` (`print_time`),
  KEY `idx_operator_id` (`operator_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='打印台账（标签打印留痕）';
