-- =============================================================================
-- 495 体检中心四期：报告两级签发（总检 → 终检）· 体检项目下医技执行单
-- 依赖：494（体检中心三期：总检归医生、结果拆到单项）
-- 执行：mysql -h192.168.88.132 -uxz_feng -p hn_biz_his < 495-....sql
--
-- 一、报告独立成表 biz_checkup_report
--   总检只写结论/建议并提交（1-待审核），终检医师审核签发（2-已签发）才回写登记 4-已出报告；
--   退回（3-已退回）留意见，主检改完重新提交。一卷一报告（record_id 唯一），重出升 version。
--
-- 二、体检结果行与医技执行记录挂钩
--   biz_checkup_result 增 tech_record_id/type/no/status（医技回传快照）、result_source（1-体检录入 2-医技回传）、
--   public_health_flag（防疫/传染病项目标记，签发前做报卡硬闸）。
--   biz_inspection_record / biz_laboratory_record 增 source_type/source_id（2-体检，source_id=体检登记ID），
--   体检登记时检验/检查项目直接生成医技执行单，结果审核后回填体检结果，不再两边各录一遍。
--
-- 三、口径
--   登记状态 3 由「已完成」改称「待总检」（码值不变，历史数据零迁移）；4 仍是已出报告，但只能由签发写入。
-- =============================================================================

SET NAMES utf8mb4;

-- §1 体检报告表
CREATE TABLE IF NOT EXISTS `biz_checkup_report` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `report_no` varchar(32) NOT NULL COMMENT '体检报告编号（唯一）',
  `record_id` bigint NOT NULL COMMENT '体检登记ID',
  `record_no` varchar(32) NOT NULL DEFAULT '' COMMENT '体检编号（快照）',
  `patient_id` bigint NOT NULL DEFAULT 0 COMMENT '体检人ID',
  `patient_name` varchar(50) NOT NULL DEFAULT '' COMMENT '体检人姓名（快照）',
  `gender` tinyint DEFAULT NULL COMMENT '性别（1-男 2-女 9-未知）',
  `age` int DEFAULT NULL COMMENT '年龄（快照）',
  `package_name` varchar(100) NOT NULL DEFAULT '' COMMENT '套餐名称（快照）',
  `checkup_date` date DEFAULT NULL COMMENT '体检日期',
  `report_status` tinyint NOT NULL DEFAULT 0 COMMENT '报告状态（0-草稿 1-待审核 2-已签发 3-已退回）',
  `conclusion` varchar(1000) DEFAULT NULL COMMENT '总检结论',
  `suggestion` varchar(1000) DEFAULT NULL COMMENT '总检建议',
  `abnormal_summary` varchar(2000) DEFAULT NULL COMMENT '异常项目汇总（签发时快照）',
  `infectious_summary` varchar(1000) DEFAULT NULL COMMENT '防疫/传染病项目阳性汇总（签发时快照）',
  `write_by` varchar(64) DEFAULT NULL COMMENT '总检医师（提交人）',
  `write_by_id` bigint DEFAULT NULL COMMENT '总检医师员工ID',
  `write_time` datetime DEFAULT NULL COMMENT '总检提交时间',
  `audit_by` varchar(64) DEFAULT NULL COMMENT '终检医师（审核签发人）',
  `audit_by_id` bigint DEFAULT NULL COMMENT '终检医师员工ID',
  `audit_time` datetime DEFAULT NULL COMMENT '审核时间',
  `audit_opinion` varchar(500) DEFAULT NULL COMMENT '审核意见',
  `issue_time` datetime DEFAULT NULL COMMENT '签发时间',
  `pdf_path` varchar(300) DEFAULT NULL COMMENT '签名报告PDF路径',
  `pdf_hash` varchar(64) DEFAULT NULL COMMENT 'PDF文件SHA-256',
  `pdf_sign` text COMMENT 'PDF文件签名值（Base64）',
  `pdf_cert_id` bigint DEFAULT NULL COMMENT 'PDF签名证书ID',
  `pdf_signed_time` datetime DEFAULT NULL COMMENT 'PDF签名时刻',
  `version` int NOT NULL DEFAULT 1 COMMENT '报告版本（退回重出递增）',
  `create_by` varchar(64) NOT NULL DEFAULT '' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL DEFAULT '' COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by_id` bigint NOT NULL DEFAULT 0 COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL DEFAULT 0 COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_checkup_report_no` (`report_no`),
  UNIQUE KEY `uk_checkup_report_record` (`record_id`),
  KEY `idx_checkup_report_status` (`report_status`, `checkup_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='体检报告（总检-终检两级签发）';

-- §2 结果行：医技回填与防疫标记
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_checkup_result' AND COLUMN_NAME = 'tech_record_id');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_checkup_result ADD COLUMN tech_record_id bigint NOT NULL DEFAULT 0 COMMENT ''医技执行记录ID（0-未下医技单）'' AFTER checker_name',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_checkup_result' AND COLUMN_NAME = 'tech_record_type');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_checkup_result ADD COLUMN tech_record_type tinyint DEFAULT NULL COMMENT ''医技记录类型（1-检验 2-检查）'' AFTER tech_record_id',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_checkup_result' AND COLUMN_NAME = 'tech_record_no');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_checkup_result ADD COLUMN tech_record_no varchar(32) DEFAULT NULL COMMENT ''医技执行记录号（快照）'' AFTER tech_record_type',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_checkup_result' AND COLUMN_NAME = 'tech_record_status');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_checkup_result ADD COLUMN tech_record_status tinyint DEFAULT NULL COMMENT ''医技记录状态快照（检查1-7，检验1-8）'' AFTER tech_record_no',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_checkup_result' AND COLUMN_NAME = 'result_source');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_checkup_result ADD COLUMN result_source tinyint NOT NULL DEFAULT 1 COMMENT ''结果来源（1-体检录入 2-医技回传）'' AFTER tech_record_status',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_checkup_result' AND COLUMN_NAME = 'public_health_flag');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_checkup_result ADD COLUMN public_health_flag tinyint NOT NULL DEFAULT 0 COMMENT ''防疫/传染病项目（0-否 1-是）'' AFTER result_source',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 医技回填查询按记录号走
SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_checkup_result' AND INDEX_NAME = 'idx_checkup_result_tech');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_checkup_result ADD INDEX idx_checkup_result_tech (tech_record_type, tech_record_id)',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- §3 医技记录：来源标记
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_inspection_record' AND COLUMN_NAME = 'source_type');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_inspection_record ADD COLUMN source_type tinyint NOT NULL DEFAULT 1 COMMENT ''来源（1-门急诊/住院申请 2-体检）'' AFTER clinical_diagnosis',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_inspection_record' AND COLUMN_NAME = 'source_id');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_inspection_record ADD COLUMN source_id bigint NOT NULL DEFAULT 0 COMMENT ''来源单据ID（source_type=2 时为体检登记ID）'' AFTER source_type',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_inspection_record' AND INDEX_NAME = 'idx_inspection_source');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_inspection_record ADD INDEX idx_inspection_source (source_type, source_id)',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_laboratory_record' AND COLUMN_NAME = 'source_type');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_laboratory_record ADD COLUMN source_type tinyint NOT NULL DEFAULT 1 COMMENT ''来源（1-门急诊/住院申请 2-体检）'' AFTER diagnosis',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_laboratory_record' AND COLUMN_NAME = 'source_id');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_laboratory_record ADD COLUMN source_id bigint NOT NULL DEFAULT 0 COMMENT ''来源单据ID（source_type=2 时为体检登记ID）'' AFTER source_type',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_laboratory_record' AND INDEX_NAME = 'idx_laboratory_source');
SET @s := IF(@c = 0,
    'ALTER TABLE biz_laboratory_record ADD INDEX idx_laboratory_source (source_type, source_id)',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- §4 字典：3 的展示口径改成「待总检」
UPDATE sys_dict_data
   SET dict_label = '待总检', update_by = 'sql495', update_time = NOW()
 WHERE dict_type = 'his_checkup_record_status' AND dict_value = '3';

-- §5 菜单：终检审核签发 / 退回（终检是科主任/门诊办动作，不再塞给总检医师本人）
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, menu_key, permission, icon, sort_order,
                      is_visible, status, create_by, create_time, update_by, update_time, del_flag, remark,
                      create_by_id, update_by_id)
SELECT 9210000000000014001, 905, '体检报告-审核签发', 3, '', '', 'checkup.report.audit', 'checkup:report:audit', '', 51,
       1, 1, 'sql495', NOW(), 'sql495', NOW(), 0, '终检医师审核并签发出具报告，与总检人不得为同一人',
       1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 9210000000000014001)
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE permission = 'checkup:report:audit' AND del_flag = 0);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, menu_key, permission, icon, sort_order,
                      is_visible, status, create_by, create_time, update_by, update_time, del_flag, remark,
                      create_by_id, update_by_id)
SELECT 9210000000000014002, 905, '体检报告-退回', 3, '', '', 'checkup.report.reject', 'checkup:report:reject', '', 52,
       1, 1, 'sql495', NOW(), 'sql495', NOW(), 0, '终检退回总检修改，退回意见必填',
       1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 9210000000000014002)
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE permission = 'checkup:report:reject' AND del_flag = 0);

-- §6 授权：医生(2) 可终检（双签由「不同人」闸门保证），门诊办管理员(25) 终检+退回
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000049511, 2, 9210000000000014001, 'sql495', NOW(), 'sql495', NOW(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 9210000000000014001);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000049512, 25, 9210000000000014001, 'sql495', NOW(), 'sql495', NOW(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 25 AND menu_id = 9210000000000014001);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000049513, 25, 9210000000000014002, 'sql495', NOW(), 'sql495', NOW(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 25 AND menu_id = 9210000000000014002);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000049514, 2, 9210000000000014002, 'sql495', NOW(), 'sql495', NOW(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 9210000000000014002);

-- §7 存量：已出报告（4）补一份「已签发」报告档案，保证列表报告列不缺档
INSERT INTO biz_checkup_report (id, report_no, record_id, record_no, patient_id, patient_name, gender, age,
                                package_name, checkup_date, report_status, conclusion, suggestion,
                                write_by, write_time, audit_by, audit_time, issue_time,
                                create_by, create_time, update_by, update_time, del_flag, version,
                                create_by_id, update_by_id)
SELECT r.id + 1000000000000, CONCAT('CV', DATE_FORMAT(COALESCE(r.report_time, r.checkup_date), '%Y%m%d'),
                                    LPAD(ROW_NUMBER() OVER (ORDER BY r.id), 4, '0')),
       r.id, r.record_no, r.patient_id, r.patient_name, r.gender, r.age, r.package_name, r.checkup_date,
       2, r.conclusion, NULL, COALESCE(r.doctor_name, ''), r.report_time, COALESCE(r.doctor_name, ''),
       r.report_time, r.report_time, 'sql495', NOW(), 'sql495', NOW(), 0, 1, 1, 1
FROM biz_checkup_record r
WHERE r.del_flag = 0 AND r.record_status = 4
  AND NOT EXISTS (SELECT 1 FROM biz_checkup_report p WHERE p.record_id = r.id);

-- §8 回查
SELECT report_status, COUNT(*) AS cnt FROM biz_checkup_report GROUP BY report_status;
SELECT r.record_status, COUNT(*) AS cnt FROM biz_checkup_record r WHERE r.del_flag = 0 GROUP BY r.record_status;
SELECT role_id, COUNT(*) AS report_btn_cnt
FROM sys_role_menu
WHERE menu_id IN (9210000000000014001, 9210000000000014002)
GROUP BY role_id ORDER BY role_id;

-- §9 清权限缓存（应用侧 10 分钟 TTL；执行后可等 TTL 或手工清 Redis）
-- DEL his:perm:role:*  /  DEL his:user:identity:*