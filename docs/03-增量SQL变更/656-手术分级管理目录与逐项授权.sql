-- =====================================================================
-- 656 手术分级管理目录（术式级）落库 + 逐项授权入口菜单 + 存量授权明细回填
-- ---------------------------------------------------------------------
-- 背景：《医疗机构手术分级管理办法》（国卫医政发〔2022〕18 号）要求三、四级手术
--       「逐项授予术者手术权限」。原系统只有 sys_employee_tech_auth.tech_level（级别上限），
--       item_scope（限定术式编码白名单）这列虽然在，全院 148 条生效授权一条都没填过，
--       等于按级别一刀切 —— 三级授权的人能做全院任何三级术式。
--       逐项授权要先有「可授的对象」：全院统一的手术分级管理目录。本脚本建目录、铺底、
--       挂菜单（医务科维护、病案质控只读），并把存量三、四级授权按科室目录回填明细。
-- 目录底数：128 条术式（一级 22 / 二级 68 / 三级 26 / 四级 12），来源三处：
--       ① 在跑的三甲仿真术式表 57 条（编码·名称·级别与 ICD-9-CM-3 对齐）；
--       ② 历史手术申请里出现过的编码（补齐仿真没覆盖的专科术式）；
--       ③ 日间手术准入目录 biz_day_surgery_item（同一编码不重复建）。
-- 级别口径：同一编码历史申请出现过不同级别时取**高**（51.2300 曾有二级/三级两种开单，目录定为三级）。
-- 科室口径：dept_scope 存「可开展科室」，一个术式可在多科室开展（腹腔镜下胆囊切除术普通外科与肝胆外科都在做）；
--       dept_id 只记主责科室用于统计。开单科室不在 dept_scope 内即视为「本科室未备案该术式」。
-- 备案/公示：三、四级 filing_status=1（已报卫健备案）、全院 publish_status=1（已院内公示）。
-- 幂等：目录按 item_code 判存在再插；菜单按 id 判存在；回填只动 item_scope 为空的记录。
-- =====================================================================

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


-- ----------------------------
-- 1) 目录铺底（128 条）
-- ----------------------------
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000001, '34.0401', '胸腔闭式引流术', 1, '19580016', '心胸外科', '19580016', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '34.0401');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000002, '38.9302', '颈内静脉穿刺中心静脉置管术', 1, '19580019', '血管外科', '19580019,19580020,19580060', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '38.9302');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000003, '64.0x00', '包皮环切术', 1, '19580017', '泌尿外科', '19580017,19580027', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '64.0x00');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000004, '83.3101', '腱鞘囊肿切除术', 1, NULL, NULL, NULL, 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '83.3101');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000005, '86.0400x011', '皮肤和皮下组织切开引流术', 1, '19580013', '普通外科', '19580013', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '86.0400x011');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000006, '86.2201', '皮肤伤口切除性清创术', 1, '19580018', '烧伤整形外科', '19580018,19580014', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '86.2201');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000007, '86.2300x005', '拔甲术', 1, '19580014', '骨科', '19580014', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '86.2300x005');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000008, '86.3x03', '皮下组织病损切除术', 1, '19580013', '普通外科', '19580013', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '86.3x03');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000009, '86.5900x006', '皮肤缝合术', 1, '19580027', '小儿外科', '19580027', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '86.5900x006');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000010, 'DS005', '体表肿物切除术', 1, '19580013', '普通外科', '19580013', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS005');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000011, 'DS011', '腋臭根治术', 1, '19580013', '普通外科', '19580013', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS011');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000012, 'DS014', '腱鞘囊肿切除术', 1, '19580014', '骨科', '19580014', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS014');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000013, 'DS015', '拔甲术', 1, '19580014', '骨科', '19580014', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS015');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000014, 'DS017', '头皮肿物切除术', 1, '19580015', '神经外科', '19580015', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS017');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000015, 'DS018', '胸腔闭式引流术', 1, '19580016', '心胸外科', '19580016', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS018');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000016, 'DS027', '体表色素痣切除术', 1, '19580018', '烧伤整形外科', '19580018', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS027');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000017, 'DS032', '体表淋巴结活检术', 1, '19580060', '肿瘤外科', '19580060', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS032');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000018, 'DS041', '小儿包皮环切术', 1, '19580027', '小儿外科', '19580027', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS041');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000019, 'DS050', '舌系带矫正术', 1, '19580032', '口腔科', '19580032', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS050');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000020, 'DS051', '皮肤肿物切除术', 1, '19580033', '皮肤科', '19580033', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS051');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000021, 'DS052', '皮肤活检术', 1, '19580033', '皮肤科', '19580033', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS052');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000022, 'DS053', '腋臭微创清除术', 1, '19580033', '皮肤科', '19580033', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS053');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000023, '37.0x00x002', '心包穿刺引流术', 2, '19580016', '心胸外科', '19580016', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '37.0x00x002');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000024, '38.5902', '大隐静脉曲张结扎术', 2, '19580019', '血管外科', '19580019', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '38.5902');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000025, '38.5903', '大隐静脉曲张剥脱术', 2, '19580013', '普通外科', '19580013', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '38.5903');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000026, '39.2700x001', '为肾透析的动静脉造瘘术', 2, '19580019', '血管外科', '19580019', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '39.2700x001');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000027, '47.0101', 'G15已完成无访视（拟施）', 2, '2', NULL, '2,19580013', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '历史手术申请归集'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '47.0101');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000028, '47.0901', '阑尾切除术', 2, '19580013', '普通外科', '19580013,19580027', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '47.0901');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000029, '49.0100x004', '肛周脓肿切开引流术', 2, '19580088', '肛肠外科', '19580088', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '49.0100x004');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000030, '49.4500x002', '混合痔外剥内扎治疗', 2, '19580088', '肛肠外科', '19580088', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '49.4500x002');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000031, '49.4900x003', '吻合器痔上黏膜环切术', 2, '19580088', '肛肠外科', '19580088', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '49.4900x003');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000032, '49.7301', '肛瘘挂线术', 2, '19580088', '肛肠外科', '19580088', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '49.7301');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000033, '51.9800x012', '经皮肝穿刺胆管引流术', 2, '19580020', '肝胆外科', '19580020', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '51.9800x012');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000034, '53.0202', '单侧腹股沟斜疝疝囊高位结扎术', 2, '19580027', '小儿外科', '19580027', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '53.0202');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000035, '53.0501', '单侧腹股沟疝无张力修补术', 2, '19580013', '普通外科', '19580013', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '53.0501');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000036, '54.1100', '开腹探查术', 2, '19580060', '肿瘤外科', '19580060', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '54.1100');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000037, '57.3200x001', '膀胱镜检查', 2, '19580017', '泌尿外科', '19580017', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '57.3200x001');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000038, '61.4904', '睾丸鞘膜翻转术', 2, '19580017', '泌尿外科', '19580017', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '61.4904');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000039, '62.5x00', '睾丸固定术', 2, '19580027', '小儿外科', '19580027', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '62.5x00');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000040, '78.5301', '桡骨内固定术', 2, '19580014', '骨科', '19580014', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '78.5301');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000041, '85.1200x001', '乳腺活检术', 2, '19580087', '甲乳外科', '19580087', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '85.1200x001');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000042, '85.2301', '乳腺部分切除术', 2, '19580087', '甲乳外科', '19580087', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '85.2301');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000043, '86.0401', '创面封闭式负压引流术（VSD)', 2, '19580018', '烧伤整形外科', '19580018', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '86.0401');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000044, '86.9301', '皮肤扩张器植入术', 2, '19580018', '烧伤整形外科', '19580018', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '86.9301');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000045, 'DS001', '腹股沟疝修补术（无张力）', 2, '19580013', '普通外科', '19580013', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS001');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000046, 'DS004', '乳腺良性肿物切除术', 2, '19580013', '普通外科', '19580013', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS004');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000047, 'DS006', '包皮环切术', 2, '19580017', '泌尿外科', '19580017', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS006');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000048, 'DS007', '宫腔镜检查+诊刮术', 2, '19580022', '妇科', '19580022', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS007');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000049, 'DS009', '腹腔镜阑尾切除术', 2, '19580013', '普通外科', '19580013', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS009');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000050, 'DS010', '阑尾切除术', 2, '19580013', '普通外科', '19580013', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS010');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000051, 'DS013', '桡骨远端骨折闭合复位内固定术', 2, '19580014', '骨科', '19580014', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS013');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000052, 'DS016', '拇外翻矫形术', 2, '19580014', '骨科', '19580014', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS016');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000053, 'DS019', '胸腔镜下胸膜活检术', 2, '19580016', '心胸外科', '19580016', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS019');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000054, 'DS022', '精索静脉高位结扎术', 2, '19580017', '泌尿外科', '19580017', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS022');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000055, 'DS023', '睾丸鞘膜翻转术', 2, '19580017', '泌尿外科', '19580017', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS023');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000056, 'DS024', '膀胱镜检查+活检术', 2, '19580017', '泌尿外科', '19580017', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS024');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000057, 'DS026', '皮肤软组织扩张器置入术', 2, '19580018', '烧伤整形外科', '19580018', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS026');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000058, 'DS028', '大隐静脉曲张腔内激光闭合术', 2, '19580019', '血管外科', '19580019', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS028');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000059, 'DS030', '经皮肝穿刺胆道引流术', 2, '19580020', '肝胆外科', '19580020', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS030');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000060, 'DS031', '乳腺肿物麦默通旋切活检术', 2, '19580060', '肿瘤外科', '19580060', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS031');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000061, 'DS033', '输液港置入术', 2, '19580060', '肿瘤外科', '19580060', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS033');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000062, 'DS035', '乳腺区段切除+冰冻活检术', 2, '19580087', '甲乳外科', '19580087', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS035');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000063, 'DS036', '痔上黏膜环切钉合术', 2, '19580088', '肛肠外科', '19580088', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS036');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000064, 'DS037', '混合痔外剥内扎术', 2, '19580088', '肛肠外科', '19580088', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS037');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000065, 'DS038', '肛瘘切开挂线术', 2, '19580088', '肛肠外科', '19580088', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS038');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000066, 'DS039', '肛周脓肿切开引流术', 2, '19580088', '肛肠外科', '19580088', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS039');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000067, 'DS040', '小儿疝囊高位结扎术', 2, '19580027', '小儿外科', '19580027', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS040');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000068, 'DS042', '隐睾下降固定术', 2, '19580027', '小儿外科', '19580027', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS042');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000069, 'DS043', '小儿鞘膜积液手术', 2, '19580027', '小儿外科', '19580027', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS043');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000070, 'DS044', '翼状胬肉切除+自体结膜移植术', 2, '19580030', '眼科', '19580030', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS044');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000071, 'DS045', '玻璃体腔注药术', 2, '19580030', '眼科', '19580030', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS045');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000072, 'DS046', '睑内翻矫正术', 2, '19580030', '眼科', '19580030', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS046');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000073, 'DS047', '斜视矫正术', 2, '19580030', '眼科', '19580030', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS047');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000074, 'DS048', '阻生牙拔除术', 2, '19580032', '口腔科', '19580032', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS048');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000075, 'DS049', '颌面部小肿物切除术', 2, '19580032', '口腔科', '19580032', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS049');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000076, 'DS055', '宫颈LEEP锥切术', 2, '19580022', '妇科', '19580022', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS055');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000077, 'DS056', '外阴肿物切除术', 2, '19580022', '妇科', '19580022', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS056');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000078, 'DS057', '输卵管通液术', 2, '19580022', '妇科', '19580022', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS057');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000079, 'DSL16T01', 'L16验证术式-24h', 2, NULL, NULL, NULL, 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DSL16T01');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000080, 'DSL16T02', 'L16验证术式-停用', 2, NULL, NULL, NULL, 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DSL16T02');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000081, 'DSU32046586', 'UI验证术式 UI1790332046586', 2, NULL, NULL, NULL, 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DSU32046586');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000082, 'DSU32135306', 'UI验证术式 UI1790332135306', 2, NULL, NULL, NULL, 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DSU32135306');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000083, 'DSU32425136', 'UI验证术式 UI1790332425136', 2, NULL, NULL, NULL, 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DSU32425136');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000084, 'DSU32551014', 'UI验证术式 UI1790332551014', 2, NULL, NULL, NULL, 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DSU32551014');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000085, 'DSU32687990', 'UI验证术式 UI1790332687990', 2, NULL, NULL, NULL, 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DSU32687990');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000086, 'DSU32887253', 'UI验证术式 UI1790332887253', 2, NULL, NULL, NULL, 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DSU32887253');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000087, 'DSU33067594', 'UI验证术式 UI1790333067594', 2, NULL, NULL, NULL, 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DSU33067594');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000088, 'DSU33207464', 'UI验证术式 UI1790333207464', 2, NULL, NULL, NULL, 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DSU33207464');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000089, 'DSU33563096', 'UI验证术式 UI1790333563096', 2, NULL, NULL, NULL, 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DSU33563096');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000090, 'LT0002', '腹腔镜下胆囊切除术', 2, '19580004', '消化内科', '19580004,19580086', 0, 0, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '历史手术申请归集'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'LT0002');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000091, '01.3108', '硬脑膜下钻孔引流术', 3, '19580015', '神经外科', '19580015', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '01.3108');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000092, '02.3400x002', '脑室-腹腔分流术', 3, '19580015', '神经外科', '19580015', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '02.3400x002');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000093, '06.3100', '甲状腺病损切除术', 3, '19580087', '甲乳外科', '19580087', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '06.3100');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000094, '06.3900x004', '单侧甲状腺次全切除术', 3, '19580013', '普通外科', '19580013', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '06.3900x004');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000095, '32.2002', '胸腔镜下肺大疱切除术', 3, '19580016', '心胸外科', '19580016', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '32.2002');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000096, '38.7x04', '下腔静脉滤器置入术', 3, '19580019', '血管外科', '19580019', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '38.7x04');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000097, '50.0x03', '腹腔镜下肝囊肿开窗引流术', 3, '19580020', '肝胆外科', '19580020', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '50.0x03');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000098, '51.2300', '腹腔镜下胆囊切除术', 3, '19580013', '普通外科', '19580013,19580020', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '51.2300');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000099, '55.0106', '腹腔镜下肾囊肿去顶术', 3, '19580017', '泌尿外科', '19580017', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '55.0106');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000100, '56.0x00x003', '经尿道输尿管镜输尿管取石术', 3, '19580017', '泌尿外科', '19580017', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '56.0x00x003');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000101, '60.2902', '经尿道前列腺切除术（TURP）', 3, '19580017', '泌尿外科', '19580017', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '60.2902');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000102, '79.3501', '股骨骨折切开复位内固定术', 3, '19580014', '骨科', '19580014', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '79.3501');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000103, '80.5109', '腰椎髓核切除术', 3, '19580014', '骨科', '19580014', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '80.5109');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000104, '80.6x03', '膝半月板部分切除术', 3, '19580014', '骨科', '19580014', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '80.6x03');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000105, '86.3x01', '皮肤瘢痕切除术', 3, '19580018', '烧伤整形外科', '19580018', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '86.3x01');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000106, '86.6902', '中厚皮片移植术', 3, '19580018', '烧伤整形外科', '19580018', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '86.6902');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000107, 'DS002', '腹腔镜胆囊切除术', 3, '19580020', '肝胆外科', '19580020', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS002');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000108, 'DS003', '白内障超声乳化+人工晶体植入术', 3, '19580030', '眼科', '19580030', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS003');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000109, 'DS008', '输尿管镜碎石术', 3, '19580017', '泌尿外科', '19580017', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS008');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000110, 'DS012', '关节镜下膝关节清理术', 3, '19580014', '骨科', '19580014', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS012');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000111, 'DS020', '输尿管镜碎石取石术', 3, '19580017', '泌尿外科', '19580017', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS020');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000112, 'DS021', '经尿道前列腺电切术', 3, '19580017', '泌尿外科', '19580017', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS021');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000113, 'DS025', '瘢痕切除+局部皮瓣转移术', 3, '19580018', '烧伤整形外科', '19580018', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS025');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000114, 'DS029', '肝囊肿开窗引流术', 3, '19580020', '肝胆外科', '19580020', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS029');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000115, 'DS034', '甲状腺腺叶切除术', 3, '19580087', '甲乳外科', '19580087', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS034');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000116, 'DS054', '腹腔镜卵巢囊肿剥除术', 3, '19580022', '妇科', '19580022', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '日间手术准入目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = 'DS054');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000117, '00.6600', '经皮冠状动脉介入治疗（PCI）', 4, '19580005', '心血管内科', '19580005', 1, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '国家限制类技术（心血管疾病介入诊疗），按四级管理并逐例备案'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '00.6600');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000118, '01.2408', '颅内血肿清除术', 4, '19580015', '神经外科', '19580015', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '01.2408');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000119, '03.0900x010', '椎管减压术', 4, '19580015', '神经外科', '19580015', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '03.0900x010');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000120, '36.1300', '三根冠状动脉的(主动脉)冠状动脉旁路移植', 4, '19580016', '心胸外科', '19580016', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '36.1300');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000121, '39.5000x031', '下肢动脉球囊扩张成形术', 4, '19580019', '血管外科', '19580019', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '39.5000x031');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000122, '39.5100', '钳夹动脉瘤', 4, '19580015', '神经外科', '19580015', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '39.5100');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000123, '43.9900x004', '根治性胃切除术', 4, '19580060', '肿瘤外科', '19580060', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '43.9900x004');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000124, '45.7300x007', '右半结肠切除术', 4, '19580060', '肿瘤外科', '19580060', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '45.7300x007');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000125, '48.6900x007', '直肠根治术', 4, '19580060', '肿瘤外科', '19580060', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '48.6900x007');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000126, '50.2205', '腹腔镜下肝部分切除术', 4, '19580020', '肝胆外科', '19580020', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '50.2205');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000127, '51.4100x001', '胆总管切开取石术', 4, '19580020', '肝胆外科', '19580020', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '51.4100x001');
INSERT INTO `sys_operation_catalog` (`id`, `item_code`, `item_name`, `operation_level`, `dept_id`, `dept_name`, `dept_scope`, `is_limited_tech`, `filing_status`, `publish_status`, `adjust_round`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`, `del_flag`, `remark`)
SELECT 9100000000000000128, '81.5100', '全髋关节置换', 4, '19580014', '骨科', '19580014', 0, 1, 1, '2026Q4', 1, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1, 0, '仿真术式目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_operation_catalog` WHERE `item_code` = '81.5100');

COMMIT;

-- ----------------------------
-- 2) 菜单与按钮码：手术分级目录（医务科编辑 / 病案质控只读）
--    挂在「组织与资源」下，与技术授权同一个入口层级
-- ----------------------------
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`,
                         `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`,
                         `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
                         `create_by_id`, `update_by_id`)
SELECT 9190000000000000001, '手术分级目录', 800, 3, 2, '/system/operationCatalog',
       'system/operationCatalog/OperationCatalogView', 'org.operationCatalog', 'List',
       'org:operationCatalog:list', 0, 0, 1, 1, 1,
       'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 0,
       '术式级手术分级目录：级别·可开展科室·限制类技术·备案·公示；三、四级术式是逐项授权的授予对象',
       1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 9190000000000000001);

INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`,
                         `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`,
                         `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
                         `create_by_id`, `update_by_id`)
SELECT 9190000000000000002, '手术分级目录-新增/修改/停用', 9190000000000000001, 1, 3, NULL, NULL,
       'org.operationCatalog.edit', NULL, 'org:operationCatalog:edit', 0, 0, 1, 1, 1,
       'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 0,
       '目录维护归口医务科：增删改术式级别、备案/公示状态；病案质控只读', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 9190000000000000002);

-- 3) 角色授权：超级管理员(1) 与 医务科管理员(26) 可维护；病案质控员(15) 只读
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`,
                             `create_by_id`, `update_by_id`)
SELECT 9190000000000000011, 1, 9190000000000000001, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 1 AND `menu_id` = 9190000000000000001);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`,
                             `create_by_id`, `update_by_id`)
SELECT 9190000000000000012, 1, 9190000000000000002, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 1 AND `menu_id` = 9190000000000000002);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`,
                             `create_by_id`, `update_by_id`)
SELECT 9190000000000000021, 26, 9190000000000000001, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 26 AND `menu_id` = 9190000000000000001);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`,
                             `create_by_id`, `update_by_id`)
SELECT 9190000000000000022, 26, 9190000000000000002, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 26 AND `menu_id` = 9190000000000000002);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`,
                             `create_by_id`, `update_by_id`)
SELECT 9190000000000000031, 15, 9190000000000000001, 'sql656', '2026-12-24 12:00:00', 'sql656', '2026-12-24 12:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 15 AND `menu_id` = 9190000000000000001);

COMMIT;

-- =====================================================================
-- 4) 存量三、四级手术授权回填术式明细（一次性；也可改用
--    POST /system/techAuth/backfillItemScope 由医务科在界面上跑，两种口径一致）
-- ---------------------------------------------------------------------
-- 回填口径：该医师本科室「可开展且级别不超过其授权上限」的术式全集。
--   为什么不是按历史实做回填：全院 40 位三级/四级术者里 27 位一条手术记录都没有（授权是新铺的），
--   按历史回填会留空 → 这批人三、四级台全部被闸门拦死，等于把系统一次打死。
--   按科室目录回填是「科室已备案术式 = 该科室可授范围」的基线，之后由医务科按人加减（页面可多选）。
-- 只动：auth_category=1（手术） + auth_status=2（已授权） + tech_level>=3 + item_scope 为空。
-- 麻醉/介入不按术式授权（麻醉按级别、介入按目录另管），不在本脚本范围。
-- =====================================================================
UPDATE `sys_employee_tech_auth` a
JOIN (
  SELECT a2.`id` AS auth_id,
         GROUP_CONCAT(c.`item_code` ORDER BY c.`operation_level`, c.`item_code`) AS codes,
         COUNT(*) AS cnt
    FROM `sys_employee_tech_auth` a2
    JOIN `sys_operation_catalog` c
      ON c.`status` = 1
     AND c.`operation_level` <= a2.`tech_level`
     AND (c.`dept_scope` IS NULL OR c.`dept_scope` = '' OR FIND_IN_SET(a2.`dept_id`, c.`dept_scope`) > 0)
   WHERE a2.`auth_category` = 1
     AND a2.`auth_status` = 2
     AND a2.`tech_level` >= 3
     AND (a2.`item_scope` IS NULL OR a2.`item_scope` = '')
   GROUP BY a2.`id`
) t ON t.auth_id = a.`id`
SET a.`item_scope` = LEFT(t.codes, 500),
    a.`remark` = CONCAT(IFNULL(a.`remark`, ''), '｜2026Q4 按科室目录回填术式明细（共 ', t.cnt, ' 项，sql656）'),
    a.`update_by` = 'sql656',
    a.`update_time` = '2026-12-24 12:00:00';

COMMIT;

-- =====================================================================
-- 回查（期望：128 条目录；三、四级授权 item_scope 全部非空）
-- =====================================================================
-- SELECT operation_level, COUNT(*) c FROM sys_operation_catalog GROUP BY operation_level;
-- SELECT a.employee_name, a.tech_level, a.dept_name, LENGTH(a.item_scope) len, a.item_scope
--   FROM sys_employee_tech_auth a
--  WHERE a.auth_category = 1 AND a.auth_status = 2 AND a.tech_level >= 3 ORDER BY a.tech_level DESC;
-- SELECT COUNT(*) 仍未登记明细的 FROM sys_employee_tech_auth
--  WHERE auth_category = 1 AND auth_status = 2 AND tech_level >= 3 AND (item_scope IS NULL OR item_scope = '');
