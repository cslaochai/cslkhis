-- 领域：01-系统基础（组织·用户·岗位·权限·参数·字典）
-- 库：hn_biz_his    表数：26
-- 说明：DDL 快照（dev 库 SHOW CREATE TABLE 于 2026-12-04 导出，无 DROP / 无数据）。建表语句彼此独立，不含外键约束。
-- 口径：姓名/名称快照列与操作人列（create_by·update_by·*_by·*_name·name）不留 DEFAULT，漏填直接报错；其余 NOT NULL 列保留库上的 DEFAULT。

-- ----------------------------
-- biz_sign_qual_review  签名资格复核单（人事异动触发，医务科决定保留或吊销）
-- ----------------------------
CREATE TABLE `biz_sign_qual_review` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `employee_id` bigint NOT NULL COMMENT '员工ID',
  `emp_name` varchar(64) NOT NULL COMMENT '员工姓名（快照）',
  `from_posts` varchar(500) NOT NULL DEFAULT '' COMMENT '异动前岗位摘要（角色/科室）',
  `to_posts` varchar(500) NOT NULL DEFAULT '' COMMENT '异动后岗位摘要（角色/科室）',
  `new_sign_required` tinyint NOT NULL DEFAULT '0' COMMENT '新岗位是否需要电子签名资格（1-需要 0-不需要）',
  `cert_id` bigint COMMENT '异动时有效证书ID',
  `cert_no` varchar(32) COMMENT '证书编号（快照）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '复核状态（0-待复核 1-保留证书 2-已吊销）',
  `handle_remark` varchar(200) COMMENT '处理意见（吊销时即吊销原因）',
  `handle_by_name` varchar(64) COMMENT '处理人姓名',
  `handle_time` datetime COMMENT '处理时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_qual_review_emp` (`employee_id`),
  KEY `idx_qual_review_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='签名资格复核单（人事异动触发，医务科决定保留或吊销）';

-- ----------------------------
-- biz_tech_auth_override  越权授权事后登记
-- ----------------------------
CREATE TABLE `biz_tech_auth_override` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `source_type` tinyint NOT NULL DEFAULT '0' COMMENT '来源单据类型（1-手术申请 2-日间手术 3-住院医嘱 4-内镜记录）',
  `source_id` bigint NOT NULL DEFAULT '0' COMMENT '来源单据ID',
  `source_no` varchar(64) COMMENT '来源单据号',
  `employee_id` bigint NOT NULL DEFAULT '0' COMMENT '越权操作者（员工ID）',
  `employee_name` varchar(50) NOT NULL COMMENT '越权操作者姓名（快照）',
  `auth_category` tinyint NOT NULL DEFAULT '0' COMMENT '涉及授权类别',
  `required_level` tinyint NOT NULL DEFAULT '0' COMMENT '该操作要求的级别',
  `held_level` tinyint COMMENT '越权者当时的授权级别上限',
  `reason` varchar(500) NOT NULL DEFAULT '' COMMENT '越权原因',
  `occur_time` datetime NOT NULL DEFAULT (now()) COMMENT '越权发生时间',
  `override_status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-待上级确认 2-已确认）',
  `supervisor_id` bigint COMMENT '上级确认人（员工ID）',
  `supervisor_name` varchar(50) COMMENT '上级确认人姓名',
  `confirm_time` datetime COMMENT '确认时间',
  `confirm_opinion` varchar(500) COMMENT '确认意见',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_source` (`source_type`,`source_id`) COMMENT '按单据捞越权记录：一张手术单有几笔越权要能一次看全',
  KEY `idx_emp` (`employee_id`,`occur_time`) COMMENT '抽查某人越权频次（反复越权=准入或排班有问题）'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='越权授权事后登记';

-- ----------------------------
-- sys_attachment  附件
-- ----------------------------
CREATE TABLE `sys_attachment` (
  `attachment_id` bigint NOT NULL COMMENT '附件ID',
  `attachment_name` varchar(256) NOT NULL COMMENT '附件名称',
  `attachment_type` varchar(32) COMMENT '附件类型',
  `file_path` varchar(512) NOT NULL DEFAULT '' COMMENT '文件存储路径',
  `file_size` bigint COMMENT '文件大小(字节)',
  `file_md5` varchar(32) COMMENT '文件MD5校验值',
  `biz_type` varchar(32) COMMENT '业务类型',
  `biz_id` bigint COMMENT '关联业务ID',
  `upload_user_id` bigint COMMENT '上传人ID',
  `upload_time` datetime NOT NULL DEFAULT (now()) COMMENT '上传时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`attachment_id`),
  KEY `idx_biz` (`biz_type`,`biz_id`),
  KEY `idx_upload_time` (`upload_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='附件';

-- ----------------------------
-- sys_config  系统参数
-- ----------------------------
CREATE TABLE `sys_config` (
  `config_id` bigint NOT NULL COMMENT '配置ID',
  `config_name` varchar(64) NOT NULL COMMENT '配置名称',
  `config_key` varchar(64) NOT NULL COMMENT '配置键',
  `config_value` varchar(500) COMMENT '配置值',
  `config_type` tinyint NOT NULL DEFAULT '0' COMMENT '类型（0-系统 1-业务）',
  `is_system` tinyint NOT NULL DEFAULT '0' COMMENT '是否系统内置（0-否 1-是）',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`config_id`),
  UNIQUE KEY `uk_config_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统参数';

-- ----------------------------
-- sys_department  科室
-- ----------------------------
CREATE TABLE `sys_department` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `dept_code` varchar(32) NOT NULL COMMENT '科室编码（唯一）',
  `dept_name` varchar(100) NOT NULL COMMENT '科室名称',
  `display_name` varchar(100) COMMENT '挂号显示名（空表示同科室名；门诊科室显示为XX科门诊）',
  `dept_type` varchar(20) NOT NULL DEFAULT '' COMMENT '科室类型（1-门诊科室 2-医技科室 3-药房 4-住院科室 5-其他 6-急诊科室），多个类型逗号分隔',
  `module_scope` varchar(200) COMMENT '已开通专科模块编码（逗号分隔，空-未开通），见 sys_menu.module_code',
  `subject_code` varchar(10) COMMENT '诊疗科目代码（医疗机构诊疗科目名录一级/二级）',
  `node_type` varchar(2) NOT NULL DEFAULT '2' COMMENT '节点类型（0-医疗机构 1-片区 2-临床科室 3-医技科室 4-药剂科室 5-行政后勤 6-医疗辅助 7-其他）',
  `parent_id` bigint NOT NULL DEFAULT '0' COMMENT '父科室ID',
  `belong_dept_id` bigint COMMENT '业务归属科室ID（门诊单元挂靠的住院科室，如发热门诊→感染性疾病科）',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序号',
  `dept_icon` varchar(200) COMMENT '科室图标',
  `dept_desc` varchar(500) COMMENT '科室描述',
  `contact_phone` varchar(20) COMMENT '联系电话',
  `location` varchar(200) COMMENT '科室位置',
  `dept_leader_id` bigint COMMENT '科室负责人（sys_employee.id)',
  `is_open` tinyint COMMENT '是否开诊（0-否 1-是）',
  `status` tinyint COMMENT '状态（0-停用 1-启用）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  `outpatient_auditor_id` bigint COMMENT '门诊排班审核人 sys_employee.id',
  `nursing_auditor_id` bigint COMMENT '护理排班审核人 sys_employee.id',
  `schedule_auditor_id` bigint COMMENT '全院岗位排班审核人（sys_employee.id）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dept_code` (`dept_code`),
  KEY `idx_parent_id` (`parent_id`),
  KEY `idx_dept_type` (`dept_type`),
  KEY `idx_node_type` (`node_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='科室';

-- ----------------------------
-- sys_dept_subject_map  科室与诊疗科目映射（病案首页/卫统/医保上报的标准科别出口）
-- ----------------------------
CREATE TABLE `sys_dept_subject_map` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `dept_id` bigint NOT NULL COMMENT '院内科室ID（sys_department.id）',
  `subject_code` varchar(16) NOT NULL COMMENT '诊疗科目代码（sys_med_subject.subject_code）',
  `is_primary` tinyint NOT NULL DEFAULT '0' COMMENT '是否上报主科目：1-是（病案首页取这个）0-否',
  `remark` varchar(200) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dept_subject` (`dept_id`,`subject_code`),
  KEY `idx_subject_code` (`subject_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='科室与诊疗科目映射（病案首页/卫统/医保上报的标准科别出口）';

-- ----------------------------
-- sys_dict_data  字典数据
-- ----------------------------
CREATE TABLE `sys_dict_data` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `dict_type` varchar(100) NOT NULL DEFAULT '' COMMENT '字典类型',
  `dict_label` varchar(100) NOT NULL DEFAULT '' COMMENT '字典标签',
  `dict_value` varchar(100) NOT NULL DEFAULT '' COMMENT '字典值',
  `dict_sort` int COMMENT '排序号',
  `dict_class` varchar(100) COMMENT '样式属性',
  `list_class` varchar(100) COMMENT '表格回显样式',
  `is_default` tinyint COMMENT '是否默认（0-否 1-是）',
  `status` tinyint COMMENT '状态（0-停用 1-启用）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `dict_source` tinyint COMMENT '来源（1-系统级 2-自定义）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_dict_type` (`dict_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典数据';

-- ----------------------------
-- sys_dict_type  字典类型
-- ----------------------------
CREATE TABLE `sys_dict_type` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `dict_type` varchar(100) NOT NULL COMMENT '字典类型（唯一）',
  `dict_name` varchar(100) NOT NULL COMMENT '字典名称',
  `status` tinyint COMMENT '状态（0-停用 1-启用）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `dict_source` tinyint COMMENT '来源（1-系统级 2-自定义）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_type` (`dict_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典类型';

-- ----------------------------
-- sys_employee  员工
-- ----------------------------
CREATE TABLE `sys_employee` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `emp_code` varchar(32) NOT NULL COMMENT '员工编号（唯一）',
  `emp_name` varchar(50) NOT NULL COMMENT '员工姓名',
  `emp_type` tinyint NOT NULL DEFAULT '1' COMMENT '员工类型（1-医生 2-护士 3-收费员 4-药剂师 5-管理员 6-其他）',
  `gender` tinyint COMMENT '性别',
  `birth_date` date COMMENT '出生日期',
  `hire_date` date COMMENT '入职日期',
  `id_card` varchar(18) COMMENT '身份证号（必填，18 位；新增必填、编辑不许清空）',
  `phone` varchar(20) COMMENT '手机号码',
  `email` varchar(100) COMMENT '电子邮箱',
  `dept_id` bigint COMMENT '科室ID',
  `dept_name` varchar(200) COMMENT '科室ID',
  `ward_id` bigint COMMENT '病区ID（护理人员用；医生为空，医生归属科室+医疗组）',
  `group_id` bigint COMMENT '医疗组ID（医生用；sys_med_group.id）',
  `title` varchar(50) COMMENT '职称',
  `specialty` varchar(200) COMMENT '专业特长',
  `education` varchar(50) COMMENT '学历',
  `avatar` varchar(200) COMMENT '头像地址',
  `sign_image` longtext COMMENT '签名笔迹（base64 PNG，结诊/报告审核签名引用）',
  `is_expert` tinyint COMMENT '是否专家（0-否 1-是）',
  `is_registered` tinyint COMMENT '本机构注册执业（0-否 1-是 NULL-未登记；非本机构注册执业不得单独值班）',
  `is_fixed` tinyint COMMENT '是否固定医师（0-轮转 1-固定 NULL-未登记；急诊固定医师≥75%评审口径）',
  `expert_price` decimal(10,2) COMMENT '专家号价格',
  `status` tinyint COMMENT '账号状态（0-停用 1-启用）',
  `employment_status` tinyint NOT NULL DEFAULT '1' COMMENT '任职状态（1-在职 2-离职 3-退休）',
  `leave_date` date COMMENT '离职（退休）日期',
  `leave_reason` varchar(200) COMMENT '离职（退休）原因',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_emp_code` (`emp_code`),
  KEY `idx_dept_id` (`dept_id`),
  KEY `idx_emp_type` (`emp_type`),
  KEY `idx_ward_id` (`ward_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='员工';

-- ----------------------------
-- sys_employee_post  员工岗位（角色×科室）
-- ----------------------------
CREATE TABLE `sys_employee_post` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `employee_id` bigint NOT NULL COMMENT '用户ID',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `dept_id` bigint NOT NULL COMMENT '科室ID',
  `is_primary` tinyint COMMENT '是否主科室（0-否 1-是）',
  `effective_date` date COMMENT '岗位生效日期',
  `expire_date` date COMMENT '岗位失效日期',
  `grant_source` tinyint NOT NULL DEFAULT '1' COMMENT '岗位来源（1-人工配置 2-权限申请临时授权）',
  `apply_id` bigint COMMENT '来源权限申请ID',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_emp_role_dept_date` (`employee_id`,`role_id`,`dept_id`,`effective_date`),
  KEY `idx_user_id` (`employee_id`),
  KEY `idx_dept_id` (`dept_id`),
  KEY `idx_role_id` (`role_id`),
  KEY `idx_apply` (`apply_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='员工岗位（角色×科室）';

-- ----------------------------
-- sys_employee_qualification  员工资格证书
-- ----------------------------
CREATE TABLE `sys_employee_qualification` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `employee_id` bigint NOT NULL COMMENT '员工ID',
  `cert_type` varchar(8) NOT NULL COMMENT '证书类型（1-医师资格证 2-医师执业证 3-护士执业证 4-药师资格证 5-技术职称聘书 9-其他）',
  `cert_no` varchar(64) NOT NULL COMMENT '证书编号',
  `issue_org` varchar(8) COMMENT '发证机关',
  `issue_date` date COMMENT '发证日期',
  `valid_until` date COMMENT '有效期至',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `remark` varchar(512) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_emp_cert_type_no` (`employee_id`,`cert_type`,`cert_no`) COMMENT '同一人同类型证书编号唯一；本表删除走物理删，软删会占键',
  KEY `idx_valid_until` (`valid_until`) COMMENT '后续资质到期扫描用（到期提醒清单按有效期筛）'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='员工资格证书';

-- ----------------------------
-- sys_employee_qualification_renewal  员工资格证书换证记录
-- ----------------------------
CREATE TABLE `sys_employee_qualification_renewal` (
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

-- ----------------------------
-- sys_employee_qualification_notify  员工资格证书到期预警发送记录
-- ----------------------------
CREATE TABLE `sys_employee_qualification_notify` (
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

-- ----------------------------
-- sys_employee_tech_auth  医疗技术授权台账
-- ----------------------------
CREATE TABLE `sys_employee_tech_auth` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `employee_id` bigint NOT NULL COMMENT '员工ID',
  `employee_name` varchar(50) NOT NULL COMMENT '员工姓名',
  `dept_id` bigint COMMENT '所属科室ID',
  `dept_name` varchar(200) COMMENT '所属科室名称（快照）',
  `title` varchar(50) COMMENT '职称',
  `auth_category` tinyint NOT NULL COMMENT '授权类别（1-手术 2-麻醉 3-内镜与介入）',
  `tech_level` tinyint NOT NULL DEFAULT '0' COMMENT '可独立操作的手术级别上限',
  `item_scope` varchar(500) COMMENT '限定术式编码白名单',
  `auth_type` tinyint NOT NULL DEFAULT '1' COMMENT '授权方式（1-独立授权 2-上级指导下 3-限制授权须上级在场）',
  `auth_basis` varchar(200) COMMENT '授权依据（技术准入评价/培训考核/累计手术量，评审要看依据）',
  `valid_from` date NOT NULL COMMENT '授权生效日期',
  `valid_until` date COMMENT '授权有效期至',
  `auth_status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-待审批 2-已授权 3-已驳回 4-已收回）',
  `apply_by` varchar(64) COMMENT '申请（登记）',
  `apply_time` datetime COMMENT '申请时间',
  `approver_id` bigint COMMENT '审批人',
  `approver_name` varchar(50) COMMENT '审批人姓名',
  `approve_time` datetime COMMENT '审批时间',
  `approve_opinion` varchar(500) COMMENT '审批意见',
  `revoke_by` varchar(64) COMMENT '收回人',
  `revoke_time` datetime COMMENT '收回时间',
  `revoke_reason` varchar(500) COMMENT '收回原因',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_emp_cat_from` (`employee_id`,`auth_category`,`valid_from`) COMMENT '同一人同类别同生效日只一条；本表删除走物理删，软删会占键',
  KEY `idx_status_valid` (`auth_status`,`valid_until`) COMMENT '闸门按「已授权 + 日期覆盖」捞人，必须走索引',
  KEY `idx_employee` (`employee_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='医疗技术授权台账';

-- ----------------------------
-- sys_field_change_log  字段级修改日志
-- ----------------------------
CREATE TABLE `sys_field_change_log` (
  `id` bigint NOT NULL,
  `biz_type` varchar(32) NOT NULL DEFAULT '' COMMENT '对象类型',
  `biz_id` varchar(64) NOT NULL DEFAULT '' COMMENT '对象ID',
  `biz_no` varchar(64) COMMENT '对象编号快照（患者号/工号/病历号）',
  `biz_name` varchar(128) COMMENT '对象名称快照',
  `field_name` varchar(64) NOT NULL COMMENT '字段英文名',
  `field_label` varchar(64) NOT NULL DEFAULT '' COMMENT '字段中文名',
  `old_value` varchar(500) COMMENT '变更前值',
  `new_value` varchar(500) COMMENT '变更后值',
  `change_type` varchar(16) NOT NULL DEFAULT 'UPDATE' COMMENT '变更类型',
  `batch_no` varchar(48) NOT NULL DEFAULT '' COMMENT '批次号',
  `trace_id` varchar(64) COMMENT '请求追踪号（X-Trace-Id，与 sys_oper_log.trace_id 同值）',
  `operator_id` bigint COMMENT '操作人ID',
  `operator_name` varchar(64) COMMENT '操作人姓名',
  `dept_id` bigint COMMENT '操作人科室ID',
  `dept_name` varchar(64) COMMENT '操作人科室名称',
  `change_time` datetime NOT NULL DEFAULT (now()) COMMENT '变更时间',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()),
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`,`change_time`),
  KEY `idx_fc_time` (`change_time`,`id`),
  KEY `idx_fc_field` (`field_label`,`change_time`,`id`),
  KEY `idx_fc_biz` (`biz_type`,`biz_id`),
  KEY `idx_fc_batch` (`batch_no`),
  KEY `idx_fc_operator` (`operator_name`,`change_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字段级修改日志'
/*!50500 PARTITION BY RANGE  COLUMNS(change_time)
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
-- sys_med_group  医疗组/主诊组（科室下的医师分组，三级查房与主诊医师负责制的落点）
-- ----------------------------
CREATE TABLE `sys_med_group` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `group_code` varchar(32) NOT NULL COMMENT '医疗组编码（唯一）',
  `group_name` varchar(64) NOT NULL COMMENT '医疗组名称（如「呼吸内科一组」）',
  `dept_id` bigint NOT NULL COMMENT '所属科室ID（sys_department.id）',
  `dept_name` varchar(100) NOT NULL COMMENT '科室名称（快照）',
  `ward_id` bigint NOT NULL DEFAULT '0' COMMENT '病区ID（0=跨病区收治）',
  `ward_name` varchar(64) NOT NULL COMMENT '病区名称（快照）',
  `leader_id` bigint COMMENT '主诊医师/医疗组长（sys_employee.id）',
  `leader_name` varchar(50) NOT NULL COMMENT '主诊医师姓名（快照）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-启用）',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序号',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_group_code` (`group_code`),
  KEY `idx_dept_id` (`dept_id`),
  KEY `idx_leader_id` (`leader_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='医疗组/主诊组（科室下的医师分组，三级查房与主诊医师负责制的落点）';

-- ----------------------------
-- sys_med_group_bed  医疗组包干床位（一张床同一时刻只归一个医疗组）
-- ----------------------------
CREATE TABLE `sys_med_group_bed` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `group_id` bigint NOT NULL COMMENT '医疗组ID（sys_med_group.id）',
  `ward_id` bigint NOT NULL COMMENT '病区ID',
  `bed_id` bigint NOT NULL COMMENT '床位ID',
  `bed_no` varchar(16) NOT NULL COMMENT '床位号（快照）',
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
  UNIQUE KEY `uk_med_group_bed` (`ward_id`,`bed_id`),
  KEY `idx_mgb_group` (`group_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='医疗组包干床位（一张床同一时刻只归一个医疗组）';

-- ----------------------------
-- sys_med_subject  诊疗科目主数据（国家卫健委《医疗机构诊疗科目名录》）
-- ----------------------------
CREATE TABLE `sys_med_subject` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `subject_code` varchar(16) NOT NULL COMMENT '诊疗科目代码（如 03 / 03.01）',
  `subject_name` varchar(64) NOT NULL COMMENT '诊疗科目名称（如 内科 / 呼吸内科专业）',
  `parent_code` varchar(16) COMMENT '上级科目代码（一级科目为空）',
  `subject_level` tinyint NOT NULL DEFAULT '1' COMMENT '科目层级：1-一级科目 2-二级科目',
  `is_clinical` tinyint NOT NULL DEFAULT '1' COMMENT '是否临床科目：1-是 0-否（医技/药学等）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：0-停用 1-启用',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序号',
  `remark` varchar(200) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_subject_code` (`subject_code`),
  KEY `idx_parent_code` (`parent_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='诊疗科目主数据（国家卫健委《医疗机构诊疗科目名录》）';

-- ----------------------------
-- sys_menu  菜单
-- ----------------------------
CREATE TABLE `sys_menu` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `menu_name` varchar(100) NOT NULL COMMENT '菜单名称',
  `parent_id` bigint COMMENT '父菜单ID',
  `sort_order` int COMMENT '排序号',
  `menu_type` tinyint COMMENT '菜单类型（1-目录 2-菜单 3-按钮）',
  `path` varchar(200) COMMENT '路由地址',
  `component` varchar(200) COMMENT '组件路径',
  `menu_key` varchar(100) COMMENT '菜单标识（唯一）',
  `icon` varchar(100) COMMENT '图标',
  `permission` varchar(200) COMMENT '权限标识',
  `module_code` varchar(32) COMMENT '所属专科模块编码（空-通用菜单），需科室 module_scope 开通',
  `is_frame` tinyint COMMENT '是否外链（0-否 1-是）',
  `is_cache` tinyint COMMENT '是否缓存（0-否 1-是）',
  `open_type` tinyint NOT NULL DEFAULT '1' COMMENT '打开方式（1-页签 2-弹框）',
  `is_visible` tinyint COMMENT '是否可见（0-隐藏 1-显示）',
  `status` tinyint COMMENT '状态（0-停用 1-启用）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_menu_key` (`menu_key`),
  KEY `idx_parent_id` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='菜单';

-- ----------------------------
-- sys_role  角色
-- ----------------------------
CREATE TABLE `sys_role` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `role_code` varchar(32) NOT NULL COMMENT '角色编码（唯一）',
  `role_name` varchar(100) NOT NULL COMMENT '角色名称',
  `role_type` tinyint COMMENT '角色类型（1-系统角色 2-自定义角色）',
  `staff_type` tinyint COMMENT '岗位类别（1-医生 2-护理 3-医技 4-药学 5-收费 6-行政其他）',
  `data_scope` tinyint COMMENT '数据权限范围（1-全部数据 2-自定义数据 3-本部门数据 4-本部门及以下 5-仅本人数据）',
  `sort_order` int COMMENT '排序号',
  `status` tinyint COMMENT '状态（0-停用 1-启用）',
  `sign_required` tinyint NOT NULL DEFAULT '0' COMMENT '是否需要电子签名资格（1-需要 0-不需要）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`role_code`),
  KEY `idx_role_type` (`role_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色';

-- ----------------------------
-- sys_role_menu  角色菜单关联
-- ----------------------------
CREATE TABLE `sys_role_menu` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `menu_id` bigint NOT NULL COMMENT '菜单ID',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_menu` (`role_id`,`menu_id`),
  KEY `idx_menu_id` (`menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色菜单关联';

-- ----------------------------
-- sys_sign_ca_apply  签名证书CA申请记录
-- ----------------------------
CREATE TABLE `sys_sign_ca_apply` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `cert_id` bigint NOT NULL COMMENT '证书ID',
  `cert_no` varchar(32) NOT NULL COMMENT '证书编号',
  `emp_id` bigint COMMENT '员工ID（证书持有人，冗余落行：按员工直查申请履历）',
  `emp_name` varchar(64) COMMENT '员工姓名（冗余落行，历史单据不随证书行改名变化）',
  `apply_seq` int NOT NULL DEFAULT '1' COMMENT '第几次申请',
  `external_request_id` varchar(64) NOT NULL COMMENT 'HIS侧申请请求号',
  `apply_no` varchar(32) COMMENT 'CA申请单号',
  `template_code` varchar(64) COMMENT 'CA证书模板编码',
  `subject_dn` varchar(255) COMMENT '证书主体DN',
  `apply_status` varchar(16) NOT NULL COMMENT 'CA申请状态（PENDING-待审核 APPROVED-审核通过待签发 ISSUED-已签发 REJECTED-已驳回 CANCELLED-已撤销 FAILED-提交失败）',
  `ca_message` varchar(500) COMMENT 'CA回执说明',
  `ca_issuer` varchar(128) COMMENT '签发CA名称',
  `submitted_at` datetime NOT NULL DEFAULT (now()) COMMENT '提交CA时间',
  `reviewed_at` datetime COMMENT 'CA审核时间',
  `issued_at` datetime COMMENT 'CA签发时间',
  `bound_at` datetime COMMENT '证书回填生效时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-已删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ext_request_id` (`external_request_id`),
  KEY `idx_caapply_cert` (`cert_id`,`submitted_at`),
  KEY `idx_caapply_apply_no` (`apply_no`),
  KEY `idx_caapply_emp` (`emp_id`,`submitted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='签名证书CA申请记录';

-- ----------------------------
-- sys_sign_cert  电子签名证书
-- ----------------------------
CREATE TABLE `sys_sign_cert` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `cert_no` varchar(32) NOT NULL COMMENT '证书编号',
  `emp_id` bigint NOT NULL DEFAULT '0' COMMENT '签名人员工ID',
  `emp_name` varchar(64) NOT NULL COMMENT '签名人姓名（快照）',
  `dept_id` bigint COMMENT '所属科室ID（快照）',
  `dept_name` varchar(64) COMMENT '所属科室名称（快照）',
  `key_algo` varchar(16) NOT NULL DEFAULT 'RSA2048' COMMENT '密钥算法',
  `public_key` text NOT NULL COMMENT '公钥',
  `key_fingerprint` varchar(64) NOT NULL DEFAULT '' COMMENT '公钥指纹',
  `protected_private_key` text NOT NULL COMMENT '私钥密文',
  `key_salt` varchar(64) NOT NULL DEFAULT '' COMMENT '私钥派生盐',
  `key_iterations` int NOT NULL DEFAULT '0' COMMENT '私钥派生迭代次数',
  `issued_mode` tinyint NOT NULL DEFAULT '1' COMMENT '签发方式（1-人工签发 2-系统自动签发 3-CA在线签发）',
  `cert_status` tinyint NOT NULL DEFAULT '1' COMMENT '证书状态（0-待CA签发 1-有效 2-已吊销）',
  `valid_from` datetime NOT NULL DEFAULT (now()) COMMENT '生效时间',
  `valid_to` datetime NOT NULL DEFAULT (now()) COMMENT '失效时间',
  `revoke_reason` varchar(200) COMMENT '吊销原因',
  `revoke_time` datetime COMMENT '吊销时间',
  `revoke_by_name` varchar(64) COMMENT '吊销操作人姓名',
  `revoke_type` tinyint COMMENT '吊销类型（1-业务吊销 2-应急吊销）',
  `last_used_time` datetime COMMENT '最近一次使用时间',
  `sign_count` int NOT NULL DEFAULT '0' COMMENT '累计签名次数',
  `pin_hash` varchar(128) COMMENT '签名PIN哈希（PBKDF2派生，明文不入库）',
  `pin_salt` varchar(64) COMMENT 'PIN哈希派生盐（Base64）',
  `pin_iterations` int COMMENT 'PIN哈希派生迭代次数',
  `ca_apply_no` varchar(32) COMMENT 'CA在线申请单号',
  `ca_apply_status` varchar(16) COMMENT 'CA申请单状态',
  `ca_last_message` varchar(500) COMMENT 'CA最近一次状态说明或提交失败原因',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `cert_pem` text COMMENT 'CA 签发的叶子证书 PEM（外部 CA 模式；序列号与有效期以它为准）',
  `chain_pem` text COMMENT 'CA 证书链 PEM（签发者证书，不含叶子）',
  `ca_serial` varchar(64) COMMENT 'CA证书序列号（外部CA模式回执）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cert_no` (`cert_no`),
  KEY `idx_sigcert_emp` (`emp_id`,`cert_status`),
  KEY `idx_sigcert_status` (`cert_status`,`valid_to`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='电子签名证书';

-- ----------------------------
-- sys_tsa_server  时间戳服务注册
-- ----------------------------
CREATE TABLE `sys_tsa_server` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tsa_code` varchar(32) NOT NULL COMMENT 'TSA服务编码',
  `tsa_name` varchar(64) NOT NULL COMMENT 'TSA服务名称',
  `public_pem` text NOT NULL COMMENT 'TSA公钥',
  `key_fingerprint` varchar(64) NOT NULL DEFAULT '' COMMENT '公钥指纹',
  `protected_private_key` text NOT NULL COMMENT '私钥密文',
  `key_salt` varchar(64) NOT NULL DEFAULT '' COMMENT '私钥派生盐',
  `key_iterations` int NOT NULL DEFAULT '0' COMMENT '私钥派生迭代次数',
  `tsa_status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-启用）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tsa_code` (`tsa_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='时间戳服务注册';

-- ----------------------------
-- sys_user  用户
-- ----------------------------
CREATE TABLE `sys_user` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `user_name` varchar(64) NOT NULL COMMENT '用户名（唯一）',
  `password` varchar(200) NOT NULL DEFAULT '' COMMENT '密码',
  `real_name` varchar(64) COMMENT '真实姓名',
  `emp_id` bigint COMMENT '关联员工ID',
  `user_type` tinyint COMMENT '用户类型（1-系统用户 2-外部用户）',
  `patient_id` bigint COMMENT '关联患者ID',
  `openid` varchar(64) COMMENT '微信openid',
  `avatar` varchar(200) COMMENT '头像地址',
  `last_login_time` datetime COMMENT '最后登录时间',
  `last_login_ip` varchar(50) COMMENT '最后登录IP',
  `login_count` int COMMENT '登录次数',
  `password_update_time` datetime COMMENT '密码更新时间',
  `status` tinyint COMMENT '状态（0-停用 1-启用 2-锁定）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_name` (`user_name`),
  UNIQUE KEY `uk_openid` (`openid`),
  KEY `idx_emp_id` (`emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户';

-- ----------------------------
-- sys_perm_apply  权限申请单（临时授权的审批与到期回收凭证）
-- ----------------------------
CREATE TABLE `sys_perm_apply` (
  `id` bigint NOT NULL COMMENT '主键',
  `apply_no` varchar(32) NOT NULL COMMENT '申请单号（PA+yyyyMMdd+4位当日序号）',
  `apply_type` tinyint NOT NULL DEFAULT '1' COMMENT '申请类型（1-临时角色授权）',
  `employee_id` bigint NOT NULL COMMENT '被授权员工ID',
  `employee_name` varchar(50) NOT NULL COMMENT '被授权员工姓名（快照）',
  `dept_id` bigint NOT NULL COMMENT '授权科室ID（岗位落点）',
  `dept_name` varchar(100) NOT NULL COMMENT '授权科室名称（快照）',
  `role_id` bigint NOT NULL COMMENT '授权角色ID',
  `role_name` varchar(50) NOT NULL COMMENT '授权角色名称（快照）',
  `valid_from` date NOT NULL COMMENT '生效日期',
  `valid_until` date NOT NULL COMMENT '失效日期（含当日）',
  `reason` varchar(500) NOT NULL COMMENT '申请理由',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-待审批 2-已生效 3-已驳回 4-已撤销 5-已到期回收 6-已提前回收）',
  `post_id` bigint COMMENT '落地的员工岗位ID（回收按它下线）',
  `approver_id` bigint COMMENT '审批人ID',
  `approver_name` varchar(50) COMMENT '审批人姓名',
  `approve_time` datetime COMMENT '审批时间',
  `approve_remark` varchar(500) COMMENT '审批意见',
  `remind_time` datetime COMMENT '到期提醒发送时间',
  `recycle_time` datetime COMMENT '回收时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_apply_no` (`apply_no`),
  KEY `idx_emp` (`employee_id`),
  KEY `idx_status_until` (`status`,`valid_until`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='权限申请单（临时授权的审批与到期回收凭证）';
