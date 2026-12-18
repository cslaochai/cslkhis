-- =====================================================================================
-- 593 市场调节价备案加财务复核 · 撤销浮动定价遗留死链
-- 背景：
--   1) 备案登记原是物价员单人闭环（登记 → 公示 → 生效，中间无第二人），市场调节价虽由医院
--      自主定价，但备案价高低直接决定患者负担与院内毛利，内控上必须由非经办人复核。
--      本文件给 biz_price_filing 加财务复核维度，并新增流程 PRICE_FILING_REVIEW（role:10058）。
--   2) POST /system/price/floatAudit 依赖 finance:price:approve，该按钮码全库无任何角色持有，
--      前端也无调用方（调价审批早已收口到统一待办 PRICE_CHANGE_APPROVAL），接口与菜单一并撤销，
--      避免日后有人授码后绕过工作流直接回写价表。
-- 影响表：biz_price_filing、sys_flow_definition、sys_flow_node、sys_flow_skip、sys_menu、sys_role_menu
-- =====================================================================================

-- ---------------------------------------------------------------- 1. 备案件加财务复核列
-- 用动态 SQL 判存在再加列，重复执行不报错（MySQL 8 不支持 ADD COLUMN IF NOT EXISTS）
SET @add_review_status = (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE biz_price_filing ADD COLUMN review_status TINYINT NOT NULL DEFAULT 0 COMMENT ''财务复核状态（0-待复核 1-复核通过 2-复核驳回）'' AFTER lock_until',
              'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_price_filing' AND COLUMN_NAME = 'review_status');
PREPARE stmt FROM @add_review_status;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @add_submit_time = (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE biz_price_filing ADD COLUMN review_submit_time DATETIME NULL COMMENT ''提交复核时间（待复核且非空视为在审）'' AFTER review_status',
              'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_price_filing' AND COLUMN_NAME = 'review_submit_time');
PREPARE stmt FROM @add_submit_time;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @add_review_by_id = (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE biz_price_filing ADD COLUMN review_by_id BIGINT NULL COMMENT ''复核人ID'' AFTER review_submit_time',
              'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_price_filing' AND COLUMN_NAME = 'review_by_id');
PREPARE stmt FROM @add_review_by_id;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @add_review_by = (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE biz_price_filing ADD COLUMN review_by VARCHAR(64) NULL COMMENT ''复核人姓名'' AFTER review_by_id',
              'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_price_filing' AND COLUMN_NAME = 'review_by');
PREPARE stmt FROM @add_review_by;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @add_review_time = (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE biz_price_filing ADD COLUMN review_time DATETIME NULL COMMENT ''复核时间'' AFTER review_by',
              'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_price_filing' AND COLUMN_NAME = 'review_time');
PREPARE stmt FROM @add_review_time;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @add_review_opinion = (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE biz_price_filing ADD COLUMN review_opinion VARCHAR(500) NULL COMMENT ''复核意见（驳回时必填）'' AFTER review_time',
              'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_price_filing' AND COLUMN_NAME = 'review_opinion');
PREPARE stmt FROM @add_review_opinion;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 存量回填：本次加列之前的备案件都已登记并可能已公示，规则只对今后生效，一律置「复核通过」
UPDATE biz_price_filing
SET review_status = 1,
    review_opinion = '历史备案（复核关加于本次升级前）'
WHERE review_status = 0;

-- ---------------------------------------------------------------- 2. 新增流程定义 PRICE_FILING_REVIEW
-- id 基数 296430000000000010 为本文件专属段，守卫同时判 id 与 flow_code
INSERT INTO sys_flow_definition
(id, flow_code, flow_name, flow_desc, status, version, model_json, create_by, create_time, update_by, update_time)
SELECT 296430000000000010,
       'PRICE_FILING_REVIEW',
       '市场调节价备案复核',
       '物价员登记备案件后提交复核，由财务科负责人（role 10058）核对成本测算能否支撑备案价、是否低于成本销售；通过后物价员才可对外公示，驳回则退回重新提交。审批动作在统一待办处理。',
       1, 1, '{"nodes":["START","APPROVE_FILING_FINANCE","END"]}', 'admin', NOW(), 'admin', NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_flow_definition WHERE id = 296430000000000010)
  AND NOT EXISTS (SELECT 1 FROM sys_flow_definition WHERE flow_code = 'PRICE_FILING_REVIEW');

-- 节点：START → APPROVE_FILING_FINANCE → END
INSERT INTO sys_flow_node
(id, definition_id, node_code, node_name, node_type, permission_flag, node_ratio, sort_no, coordinate, timeout_hours)
SELECT 296431000000000063, 296430000000000010, 'START', '开始', 0, NULL, NULL, 1, '0,0', NULL
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_flow_node WHERE id = 296431000000000063)
  AND NOT EXISTS (SELECT 1 FROM sys_flow_node WHERE definition_id = 296430000000000010 AND node_code = 'START');

INSERT INTO sys_flow_node
(id, definition_id, node_code, node_name, node_type, permission_flag, node_ratio, sort_no, coordinate, timeout_hours)
SELECT 296431000000000064, 296430000000000010, 'APPROVE_FILING_FINANCE', '财务科负责人复核', 1, 'role:10058', '0', 2, '200,0', 24
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_flow_node WHERE id = 296431000000000064)
  AND NOT EXISTS (SELECT 1 FROM sys_flow_node WHERE definition_id = 296430000000000010 AND node_code = 'APPROVE_FILING_FINANCE');

INSERT INTO sys_flow_node
(id, definition_id, node_code, node_name, node_type, permission_flag, node_ratio, sort_no, coordinate, timeout_hours)
SELECT 296431000000000065, 296430000000000010, 'END', '结束', 2, NULL, NULL, 3, '400,0', NULL
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_flow_node WHERE id = 296431000000000065)
  AND NOT EXISTS (SELECT 1 FROM sys_flow_node WHERE definition_id = 296430000000000010 AND node_code = 'END');

-- 跳转：START → APPROVE_FILING_FINANCE → END（单节点，无分档）
INSERT INTO sys_flow_skip
(id, definition_id, now_node_code, next_node_code, skip_type, condition_expr, sort_no)
SELECT 296432000000000062, 296430000000000010, 'START', 'APPROVE_FILING_FINANCE', 'PASS', NULL, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_flow_skip WHERE id = 296432000000000062);

INSERT INTO sys_flow_skip
(id, definition_id, now_node_code, next_node_code, skip_type, condition_expr, sort_no)
SELECT 296432000000000063, 296430000000000010, 'APPROVE_FILING_FINANCE', 'END', 'PASS', NULL, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_flow_skip WHERE id = 296432000000000063);

-- ---------------------------------------------------------------- 3. 撤销浮动定价审批死链
-- 接口 /system/price/floatAudit 已从代码删除；菜单保留只会让人以为「这里能审批」
DELETE FROM sys_role_menu WHERE menu_id = 9210000000000002147;
DELETE FROM sys_menu WHERE id = 9210000000000002147 AND permission = 'finance:price:approve';
