-- =============================================================
-- 14A-手术分级管理目录（术式级主数据）
-- 依据：《医疗机构手术分级管理办法》（国卫医政发〔2022〕18 号）
--   第十三条  医疗机构应当制定手术分级管理目录，一、二级手术目录由本机构制定，
--             三、四级手术目录须报卫生健康行政部门备案，并以适当方式公示
--   第二十条  手术分级管理目录实行动态调整（原则上每年至少一次，本院按季度）
-- 为什么先有这张表：技术授权是「按术式逐项授予」的，授权明细里存的术式编码必须来自统一目录，
--   否则「逐项授权」没有可授的对象，开单方也能自己编一个编码绕过闸门。
-- 生成日期：2026-12-24
-- =============================================================

-- ----------------------------
-- sys_operation_catalog  手术分级管理目录
-- ----------------------------
CREATE TABLE IF NOT EXISTS `sys_operation_catalog` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `item_code` varchar(32) NOT NULL COMMENT '术式编码（ICD-9-CM-3 或院内码，全院唯一；开单/授权明细/闸门都用这一列对齐）',
  `item_name` varchar(128) NOT NULL COMMENT '术式名称（与编码一一对应，开单时按目录回填，防止同码不同名）',
  `operation_level` tinyint NOT NULL COMMENT '手术级别（1-一级 2-二级 3-三级 4-四级）；开单时以此为准，不允许申请单自行降级',
  `dept_id` bigint DEFAULT NULL COMMENT '主责科室ID（目录归属，用于统计与展示；空=全院通用术式）',
  `dept_name` varchar(128) DEFAULT NULL COMMENT '主责科室名称（快照）',
  `dept_scope` varchar(500) DEFAULT NULL COMMENT '可开展科室ID列表（逗号分隔；空=全院通用）。开单科室不在此列即视为未备案该术式',
  `is_limited_tech` tinyint NOT NULL DEFAULT '0' COMMENT '是否限制类技术（1-是；按《医疗技术临床应用管理办法》一律按四级管理并须逐例备案）',
  `filing_status` tinyint NOT NULL DEFAULT '0' COMMENT '卫健备案状态（0-未备案 1-已备案）；三、四级未备案不得开展',
  `publish_status` tinyint NOT NULL DEFAULT '0' COMMENT '院内公示状态（0-未公示 1-已公示）；未公示的术式不得授给医师',
  `adjust_round` varchar(16) DEFAULT NULL COMMENT '目录调整批次（如 2026Q4），季度动态调整留痕',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-启用 0-停用）；停用后不许开单、不再纳入新授权',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注（级别调整依据、限制类技术批件号等）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_opcat_code` (`item_code`) COMMENT '编码唯一：授权明细、申请单、闸门三处按编码对齐，重复编码会让判定结果不确定',
  KEY `idx_opcat_level` (`operation_level`, `status`) COMMENT '授权明细选择与开单校验按「级别+启用」捞',
  KEY `idx_opcat_dept` (`dept_id`) COMMENT '按科室目录回填授权明细时按科室捞'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='手术分级管理目录（术式级：级别·科室·限制类技术·备案·公示）';
