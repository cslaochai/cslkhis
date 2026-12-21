-- ----------------------------
-- 601 ICD 医保贯标对照表与双码列
--
-- 背景（这是本次改造的根因，不是补丁）：
--   医生在病历/首页/手术单上选的是院内临床码（sys_icd10 / sys_icd9cm3），
--   而医保 4101 报文的诊断位、手术位只认「医保版贯标码」。
--   改造前链路是：病历 diagnosisCode → 结算清单 → 报盘，全程原样搬运、一次都没换过码，
--   于是报上去的码医保端要么判「不存在」，要么落进低权重组，医院少收钱且现场查不出原因。
--
-- 本脚本做三件事：
--   ① 建 sys_icd_mapping：唯一真相就这一张表（临床码 → 医保码 / 无对应码），
--      不做字符串推导、不写死映射规则 —— J18.001 既可能是官方码，也可能是 J18.000x001 的缩写，
--      规则猜不出来，只能由病案编码员核对确认。
--   ② 四张存码的表各加 yb_code：临床码与上传码分列存，临床码永不被覆盖（病案首页是法律文本，
--      更不能为了让报盘好看去改诊断码）；空 yb_code 表示「尚未解析出贯标码」，
--      由结算前编码规则 A02/A09 拦下并提示去补对照，绝不回退临床码冒充贯标码上传。
--   ③ 从对照表派生存量 yb_code（可重复执行）：对照未录入时不回填任何数据，
--      宁可拦住，不可猜码。
--
-- 幂等：建表 IF NOT EXISTS；加列先查 information_schema；回填按对照表 join，重复跑结果一致。
--
-- 跑完回查：
--   SELECT COUNT(*) FROM sys_icd_mapping;                                  -- 对照了多少条
--   SELECT src_kind, verified, COUNT(*) FROM sys_icd_mapping GROUP BY 1,2; -- 待核对候选有多少
--   SELECT COUNT(*) FROM biz_inpatient_diagnosis WHERE del_flag=0 AND (yb_code IS NULL OR yb_code='');
--   SELECT COUNT(*) FROM biz_inpatient_operation WHERE del_flag=0 AND (yb_code IS NULL OR yb_code='');
-- ----------------------------
SET NAMES utf8mb4;

-- ① 对照表
CREATE TABLE IF NOT EXISTS `sys_icd_mapping` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `src_kind` tinyint NOT NULL DEFAULT '1' COMMENT '码类别（1-诊断 2-手术操作）',
  `src_code` varchar(32) NOT NULL COMMENT '临床码（院内码）',
  `src_name` varchar(200) COMMENT '临床码名称（快照）',
  `yb_code` varchar(32) DEFAULT NULL COMMENT '医保版贯标码（无对应码时为空）',
  `yb_name` varchar(200) COMMENT '医保码名称（快照）',
  `relation` tinyint NOT NULL DEFAULT '1' COMMENT '对照关系（1-一对一 2-一对多 3-无对应码）',
  `verified` tinyint NOT NULL DEFAULT '0' COMMENT '确认标志（0-候选待核 1-已核对）',
  `verifier` varchar(64) COMMENT '核对人',
  `verify_time` datetime COMMENT '核对时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_icd_map_src` (`src_kind`,`src_code`,`yb_code`),
  KEY `idx_icd_map_lookup` (`src_kind`,`src_code`,`verified`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='ICD 医保贯标对照（临床码→医保版贯标码）';
-- 注意：唯一键不含 del_flag，本表删除必须物理删（SysIcdMappingMapper#purgeById 已按此实现）。

-- ② 四张表加 yb_code（MySQL 8 不支持 ADD COLUMN IF NOT EXISTS，逐表查列后动态执行）
SET @has_col := (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_inpatient_diagnosis'
                   AND COLUMN_NAME = 'yb_code');
SET @ddl := IF(@has_col > 0, 'DO 0',
  'ALTER TABLE `biz_inpatient_diagnosis` ADD COLUMN `yb_code` varchar(32) DEFAULT NULL COMMENT ''医保版贯标编码（上传医保用，空=未解析出对照）'' AFTER `icd_code`');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @has_col := (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_inpatient_operation'
                   AND COLUMN_NAME = 'yb_code');
SET @ddl := IF(@has_col > 0, 'DO 0',
  'ALTER TABLE `biz_inpatient_operation` ADD COLUMN `yb_code` varchar(32) DEFAULT NULL COMMENT ''医保版贯标编码（上传医保用，空=未解析出对照）'' AFTER `operation_code`');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @has_col := (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_yb_settlement_diagnosis'
                   AND COLUMN_NAME = 'yb_code');
SET @ddl := IF(@has_col > 0, 'DO 0',
  'ALTER TABLE `biz_yb_settlement_diagnosis` ADD COLUMN `yb_code` varchar(32) DEFAULT NULL COMMENT ''医保版贯标编码（上传医保用，空=未解析出对照）'' AFTER `icd_code`');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @has_col := (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_yb_settlement_operation'
                   AND COLUMN_NAME = 'yb_code');
SET @ddl := IF(@has_col > 0, 'DO 0',
  'ALTER TABLE `biz_yb_settlement_operation` ADD COLUMN `yb_code` varchar(32) DEFAULT NULL COMMENT ''医保版贯标编码（上传医保用，空=未解析出对照）'' AFTER `oper_code`');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ③ 从对照表派生存量 yb_code（对照为空时本段不更新任何行，可重复执行）
-- 只认 verified=1 且 relation=1 的已核对一对一；一对多必须由编码员在页面上选定后才落一条一对一。
UPDATE `biz_inpatient_diagnosis` d
    JOIN `sys_icd_mapping` m
    ON m.`src_kind` = 1 AND m.`src_code` = d.`icd_code`
       AND m.`verified` = 1 AND m.`relation` = 1 AND m.`yb_code` IS NOT NULL AND m.`del_flag` = 0
SET d.`yb_code` = m.`yb_code`
WHERE d.`del_flag` = 0 AND (d.`yb_code` IS NULL OR d.`yb_code` = '');

UPDATE `biz_inpatient_operation` o
    JOIN `sys_icd_mapping` m
    ON m.`src_kind` = 2 AND m.`src_code` = o.`operation_code`
       AND m.`verified` = 1 AND m.`relation` = 1 AND m.`yb_code` IS NOT NULL AND m.`del_flag` = 0
SET o.`yb_code` = m.`yb_code`
WHERE o.`del_flag` = 0 AND (o.`yb_code` IS NULL OR o.`yb_code` = '');

UPDATE `biz_yb_settlement_diagnosis` d
    JOIN `sys_icd_mapping` m
    ON m.`src_kind` = 1 AND m.`src_code` = d.`icd_code`
       AND m.`verified` = 1 AND m.`relation` = 1 AND m.`yb_code` IS NOT NULL AND m.`del_flag` = 0
SET d.`yb_code` = m.`yb_code`
WHERE d.`del_flag` = 0 AND (d.`yb_code` IS NULL OR d.`yb_code` = '');

UPDATE `biz_yb_settlement_operation` o
    JOIN `sys_icd_mapping` m
    ON m.`src_kind` = 2 AND m.`src_code` = o.`oper_code`
       AND m.`verified` = 1 AND m.`relation` = 1 AND m.`yb_code` IS NOT NULL AND m.`del_flag` = 0
SET o.`yb_code` = m.`yb_code`
WHERE o.`del_flag` = 0 AND (o.`yb_code` IS NULL OR o.`yb_code` = '');

-- ----------------------------
-- ④ 只读核对段（不写库，供病案室定优先顺序）
--    这两条 SELECT 出来的是「真实在用的、但还没有对照」的临床码，按出现次数排序，
--    先做高频，报盘闸门的拦截量下降最快。
-- ----------------------------
-- 待维护诊断码（按实际使用频次）
-- SELECT d.icd_code, MAX(d.icd_name) AS icd_name, COUNT(*) AS used_times
--   FROM biz_inpatient_diagnosis d
--   LEFT JOIN sys_icd_mapping m
--     ON m.src_kind = 1 AND m.src_code = d.icd_code AND m.verified = 1 AND m.del_flag = 0
--  WHERE d.del_flag = 0 AND d.icd_code IS NOT NULL AND d.icd_code <> '' AND m.id IS NULL
--  GROUP BY d.icd_code ORDER BY used_times DESC;

-- 待维护手术码（按实际使用频次）
-- SELECT o.operation_code, MAX(o.operation_name) AS operation_name, COUNT(*) AS used_times
--   FROM biz_inpatient_operation o
--   LEFT JOIN sys_icd_mapping m
--     ON m.src_kind = 2 AND m.src_code = o.operation_code AND m.verified = 1 AND m.del_flag = 0
--  WHERE o.del_flag = 0 AND o.operation_code IS NOT NULL AND o.operation_code <> '' AND m.id IS NULL
--  GROUP BY o.operation_code ORDER BY used_times DESC;

-- ⑤ 新增编码规则 A09（手术操作未贯标）登记到规则目录表（若规则目录由表驱动）
--    本系统规则目录为 Java 枚举 RuleCatalogEnum（唯一落点），无需插库；
--    此处仅说明：A09 与 A02 同为 level 3（严重），命中即报盘闸门拦截。
