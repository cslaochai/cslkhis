-- 689 手术器械包正向需求链：排台带出需求 → 供应室配包/发放 → 手术间签收 → 术中清点 → 术后回收
-- 背景：现有 biz_cssd_pack 只能从「0-待回收」起点建单（护士用完发起回收），
--       正向「这台手术要哪几个包」在系统里没有任何承载：biz_operation_apply 没有器械包字段，
--       94 个包模板 / 752 条模板明细从未被手术申请引用过。结果就是器械清点、回收都成了孤立手工动作，
--       跟哪台手术对不上，护士做不做都看不出来。
-- 做法：新建 biz_cssd_demand（台次器械包需求单，一行一只包，同台多只包共用 demand_group_no），
--       并在 sys_operation_catalog 上挂「默认器械包编码」，排台时按术式带出需求。
--       包实例（biz_cssd_pack）仍只负责物理周转（回收→清洗→打包→灭菌→发放→签收），
--       需求单负责「谁要、要几只、到没到、签没签」，两者用 pack_id 一对一挂接。
--       不新增包状态码值，不动 biz_cssd_pack 现有 0-7 的历史数据。
-- 幂等：建表 IF NOT EXISTS；加列先查 information_schema 再执行。

CREATE TABLE IF NOT EXISTS `biz_cssd_demand` (
  `id` bigint NOT NULL COMMENT '器械包需求单ID',
  `demand_group_no` varchar(20) NOT NULL COMMENT '需求批次号（同台手术多只包共用，yyyyMMdd+4位流水）',
  `apply_id` bigint NOT NULL COMMENT '手术申请单ID',
  `apply_no` varchar(32) NOT NULL COMMENT '手术申请单号（快照）',
  `admission_id` bigint DEFAULT NULL COMMENT '住院就诊ID',
  `patient_id` bigint DEFAULT NULL COMMENT '患者ID',
  `patient_name` varchar(64) DEFAULT NULL COMMENT '患者姓名（快照）',
  `dept_id` bigint DEFAULT NULL COMMENT '申请科室ID',
  `dept_name` varchar(100) DEFAULT NULL COMMENT '申请科室名称（快照）',
  `operation_room` varchar(64) DEFAULT NULL COMMENT '手术间（快照）',
  `planned_operation_name` varchar(200) DEFAULT NULL COMMENT '计划术式（快照）',
  `planned_start_time` datetime DEFAULT NULL COMMENT '计划开始时间（排台时间）',
  `template_id` bigint DEFAULT NULL COMMENT '器械包模板ID',
  `template_code` varchar(32) DEFAULT NULL COMMENT '器械包编码（快照）',
  `pack_name` varchar(128) DEFAULT NULL COMMENT '器械包名称（快照）',
  `qty` int NOT NULL DEFAULT '1' COMMENT '需求数量',
  `pack_id` bigint DEFAULT NULL COMMENT '配包后绑定的器械包实例ID',
  `pack_no` varchar(32) DEFAULT NULL COMMENT '器械包条码（快照）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '需求状态（0-待配包 1-已配包 2-已发放 3-已签收 4-已回收 5-已取消）',
  `delivery_type` tinyint DEFAULT NULL COMMENT '送达方式（1-人工 2-机器人 3-气动物流）',
  `prep_by` varchar(64) DEFAULT NULL COMMENT '配包人',
  `prep_time` datetime DEFAULT NULL COMMENT '配包完成时间',
  `issue_by` varchar(64) DEFAULT NULL COMMENT '发放人',
  `issue_time` datetime DEFAULT NULL COMMENT '发放时间',
  `sign_by` varchar(64) DEFAULT NULL COMMENT '签收人（手术间护士）',
  `sign_time` datetime DEFAULT NULL COMMENT '签收时间',
  `receive_by` varchar(64) DEFAULT NULL COMMENT '回收确认人',
  `receive_time` datetime DEFAULT NULL COMMENT '回收确认时间',
  `cancel_reason` varchar(200) DEFAULT NULL COMMENT '取消原因',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_bcd_apply` (`apply_id`),
  KEY `idx_bcd_group` (`demand_group_no`),
  KEY `idx_bcd_status` (`status`),
  KEY `idx_bcd_pack` (`pack_id`),
  KEY `idx_bcd_plan` (`planned_start_time`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='CSSD 器械包需求单';

-- 术式目录挂默认器械包：排台时按术式带出需求，避免每台手术手工挑包。
-- 存 template_code 逗号分隔（与 sys_employee_tech_auth.item_scope 同口径，≤500 字符）。
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_operation_catalog' AND COLUMN_NAME = 'pack_template_ids');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `sys_operation_catalog` ADD COLUMN `pack_template_ids` varchar(500) DEFAULT NULL COMMENT ''默认器械包编码（逗号分隔）'' AFTER `status`',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
