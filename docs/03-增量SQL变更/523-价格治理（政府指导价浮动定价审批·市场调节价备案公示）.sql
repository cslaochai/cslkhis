-- =====================================================================
-- 523-价格治理：政府指导价浮动定价（含审批流）+ 市场调节价备案公示
-- 日期：2026-12-15
-- 前置：521-手术费价格项目铺底 已执行（OP_L1~L4 已在 sys_treatment_item）
--
-- 为什么要做：
--   ① 手术费、治疗费这类项目，价格不是医院自己定的。省医保局出《医疗服务价格项目》定
--      「基准价 + 浮动区间」，医院只能在区间内申报本院执行价，超出必须报批。
--      原先系统里价格管理只有「直接改价」一个动作，谁改的、依据什么文件、浮了百分之几
--      全无留痕，飞检一调就是「无依据调价」。
--   ② 体检套餐这类属于市场调节价，医院可以自己定，但规矩是「成本可查、价格报备、
--      对外公示」。体检定价页已有「草稿→待审核→已生效」的院内审批，缺的是备案与公示
--      这两个对外的动作，也就是这次补的 biz_price_filing。
--
-- 本次改动：
--   §1 sys_treatment_item 增加价格属性与浮动区间 4 列
--   §2 字典：价格属性 / 浮动申请状态 / 备案状态 / 备案标的类型
--   §3 价格属性铺底（手术费按 ±10%/±15% 配置区间，其余治疗项目默认不可浮动）
--   §4 新表 biz_price_float_apply（浮动定价申请单）
--   §5 新表 biz_price_filing（市场调节价备案件）
--   §6 菜单按钮：浮动定价审批权限 finance:price:approve
--   §7 授权与回查
--
-- 幂等：建表 IF NOT EXISTS；加列走 information_schema 判断；字典/菜单/铺底数据均带 NOT EXISTS。
-- 注意：§3 的浮动幅度是**演示口径**（手术费 -10% ~ +15%），正式上线必须按省局文件逐类替换，
--       区间不对就等于给了医院越权定价的口子。
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- §1 sys_treatment_item 增加价格属性与浮动区间
--    price_type      1-政府指导价 2-市场调节价 3-试行价
--    base_price      省级基准价（浮动区间以它为分母）
--    float_low_rate  区间下限系数，0.9000 = 最多下浮 10%
--    float_high_rate 区间上限系数，1.1500 = 最多上浮 15%
--    两端都为 1.0000 表示「区间未配置」→ 服务端拒绝浮动申请（默认不许浮动，要动必须显式配）
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS tmp_add_treatment_col;
DELIMITER $$
CREATE PROCEDURE tmp_add_treatment_col(IN p_col VARCHAR(64), IN p_ddl TEXT)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_treatment_item'
                     AND COLUMN_NAME = p_col) THEN
        SET @ddl = CONCAT('ALTER TABLE sys_treatment_item ADD COLUMN ', p_ddl);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL tmp_add_treatment_col('price_type',
    "price_type TINYINT NOT NULL DEFAULT 1 COMMENT '价格属性：1-政府指导价 2-市场调节价 3-试行价' AFTER price");
CALL tmp_add_treatment_col('base_price',
    "base_price DECIMAL(10,2) NULL COMMENT '省级价格基准（政府指导价项目）' AFTER price_type");
CALL tmp_add_treatment_col('float_low_rate',
    "float_low_rate DECIMAL(6,4) NOT NULL DEFAULT 1.0000 COMMENT '浮动区间下限系数，1.0000=不允许下浮' AFTER base_price");
CALL tmp_add_treatment_col('float_high_rate',
    "float_high_rate DECIMAL(6,4) NOT NULL DEFAULT 1.0000 COMMENT '浮动区间上限系数，1.0000=不允许上浮' AFTER float_low_rate");

DROP PROCEDURE IF EXISTS tmp_add_treatment_col;

-- ---------------------------------------------------------------------
-- §2 字典
-- ---------------------------------------------------------------------
INSERT INTO `sys_dict_data` (`id`, `dict_type`, `dict_label`, `dict_value`, `dict_sort`,
                             `status`, `create_by`, `create_time`, `update_by`, `update_time`,
                             `del_flag`, `remark`, `dict_source`)
SELECT * FROM (
  SELECT 89000000000000921 AS id, 'his_price_type' AS dict_type, '政府指导价' AS dict_label, '1' AS dict_value, 1 AS dict_sort,
         1 AS status, 'sql523' AS create_by, NOW() AS create_time, 'sql523' AS update_by, NOW() AS update_time,
         0 AS del_flag, '省医保局定基准与浮动区间，医院在区间内申报执行价' AS remark, 1 AS dict_source
  UNION ALL SELECT 89000000000000922, 'his_price_type', '市场调节价', '2', 2, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '医院自主定价，须备案并公示后执行', 1
  UNION ALL SELECT 89000000000000923, 'his_price_type', '试行价', '3', 3, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '新增项目试行期价格，期满转正式价', 1

  UNION ALL SELECT 89000000000000931, 'his_price_float_status', '草稿', '0', 1, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '浮动定价申请：未提交', 1
  UNION ALL SELECT 89000000000000932, 'his_price_float_status', '待审批', '1', 2, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '浮动定价申请：已提交待院办审批', 1
  UNION ALL SELECT 89000000000000933, 'his_price_float_status', '已通过', '2', 3, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '浮动定价申请：审批通过，价格已回写', 1
  UNION ALL SELECT 89000000000000934, 'his_price_float_status', '已驳回', '3', 4, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '浮动定价申请：审批驳回，价格不变', 1
  UNION ALL SELECT 89000000000000935, 'his_price_float_status', '已撤回', '4', 5, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '浮动定价申请：申请人撤回', 1

  UNION ALL SELECT 89000000000000941, 'his_price_filing_status', '草稿', '0', 1, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '备案件：未登记', 1
  UNION ALL SELECT 89000000000000942, 'his_price_filing_status', '已备案', '1', 2, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '备案件：已取得备案机关回执，待公示', 1
  UNION ALL SELECT 89000000000000943, 'his_price_filing_status', '公示中', '2', 3, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '备案件：公示期未满，不得对外执行', 1
  UNION ALL SELECT 89000000000000944, 'his_price_filing_status', '已生效', '3', 4, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '备案件：公示期满，可对外执行', 1
  UNION ALL SELECT 89000000000000945, 'his_price_filing_status', '已失效', '4', 5, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '备案件：调价或标的停用后作废', 1

  UNION ALL SELECT 89000000000000951, 'his_price_filing_subject', '诊疗项目', '1', 1, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '自主定价的诊疗/治疗项目', 1
  UNION ALL SELECT 89000000000000952, 'his_price_filing_subject', '体检套餐', '2', 2, 1, 'sql523', NOW(), 'sql523', NOW(), 0, '体检套餐（市场调节价）', 1
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` d WHERE d.dict_type = t.dict_type AND d.del_flag = 0
                  AND d.dict_value = t.dict_value);

-- ---------------------------------------------------------------------
-- §3 价格属性铺底
--   ① 全部治疗/手术项目：基准价 = 当前价，区间 1.0000~1.0000（默认不可浮动，必须显式配置才能报）
--   ② 手术费 OP_L1~OP_L4：按演示口径配置 ±10% / +15% 的浮动区间
--   重复执行不会覆盖已配置过的区间（带 base_price IS NULL 条件）
-- ---------------------------------------------------------------------
UPDATE `sys_treatment_item`
SET price_type      = 1,
    base_price      = price,
    float_low_rate  = 1.0000,
    float_high_rate = 1.0000
WHERE del_flag = 0 AND base_price IS NULL;

UPDATE `sys_treatment_item`
SET float_low_rate  = 0.9000,
    float_high_rate = 1.1500
WHERE del_flag = 0 AND item_code LIKE 'OP_L%';

-- ---------------------------------------------------------------------
-- §4 浮动定价申请单
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_price_float_apply` (
  `id`              BIGINT       NOT NULL COMMENT '主键（雪花）',
  `apply_no`        VARCHAR(32)  NOT NULL COMMENT '申请单号：FP+yyyyMMdd+4位',
  `item_type`       VARCHAR(20)  NOT NULL COMMENT '价表类型：DRUG/CONSUMABLE/INSPECTION/LABORATORY/TREATMENT',
  `item_id`         BIGINT       NOT NULL COMMENT '价表行ID',
  `item_code`       VARCHAR(64)  NOT NULL COMMENT '项目编码',
  `item_name`       VARCHAR(200) NOT NULL COMMENT '项目名称（冗余）',
  `price_type`      TINYINT      NOT NULL DEFAULT 1 COMMENT '价格属性：1-政府指导价 2-市场调节价 3-试行价',
  `base_price`      DECIMAL(10,2) NOT NULL COMMENT '省级基准价（快照）',
  `current_price`   DECIMAL(10,2) NULL COMMENT '申请前本院执行价',
  `apply_price`     DECIMAL(10,2) NOT NULL COMMENT '申请执行价',
  `float_rate`      DECIMAL(6,4) NOT NULL COMMENT '浮动率=申请价/基准价，1.0000=不浮动',
  `low_rate`        DECIMAL(6,4) NOT NULL DEFAULT 1.0000 COMMENT '区间下限系数（快照）',
  `high_rate`       DECIMAL(6,4) NOT NULL DEFAULT 1.0000 COMMENT '区间上限系数（快照）',
  `basis_doc`       VARCHAR(200) NULL COMMENT '定价依据文号（如湘医保发〔2026〕XX号）',
  `reason`          VARCHAR(500) NOT NULL COMMENT '浮动理由',
  `status`          TINYINT      NOT NULL DEFAULT 0 COMMENT '0-草稿 1-待审批 2-已通过 3-已驳回 4-已撤回',
  `submit_by_id`    BIGINT       NULL COMMENT '提交人ID（员工ID）',
  `submit_by`       VARCHAR(64)  NULL COMMENT '提交人姓名',
  `submit_time`     DATETIME     NULL COMMENT '提交时间',
  `approve_by_id`   BIGINT       NULL COMMENT '审批人ID（员工ID）',
  `approve_by`      VARCHAR(64)  NULL COMMENT '审批人姓名',
  `approve_time`    DATETIME     NULL COMMENT '审批时间',
  `approve_opinion` VARCHAR(500) NULL COMMENT '审批意见',
  `effective_time`  DATETIME     NULL COMMENT '生效时间',
  `del_flag`        TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-正常 1-删除',
  `remark`          VARCHAR(500) NULL COMMENT '备注',
  `create_by`       VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '创建人',
  `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`       VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '更新人',
  `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id`    BIGINT       NOT NULL DEFAULT 0 COMMENT '创建人ID',
  `update_by_id`    BIGINT       NOT NULL DEFAULT 0 COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_price_float_no` (`apply_no`),
  KEY `idx_price_float_item` (`item_type`, `item_id`),
  KEY `idx_price_float_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '政府指导价浮动定价申请单';

-- ---------------------------------------------------------------------
-- §5 市场调节价备案件
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_price_filing` (
  `id`               BIGINT        NOT NULL COMMENT '主键（雪花）',
  `filing_no`        VARCHAR(32)   NOT NULL COMMENT '备案件号：BF+yyyyMMdd+4位',
  `subject_type`     TINYINT       NOT NULL COMMENT '标的类型：1-诊疗项目 2-体检套餐',
  `subject_id`       BIGINT        NOT NULL COMMENT '标的主键',
  `subject_code`     VARCHAR(64)   NOT NULL COMMENT '标的编码',
  `subject_name`     VARCHAR(200)  NOT NULL COMMENT '标的名称',
  `price_type`       TINYINT       NOT NULL DEFAULT 2 COMMENT '价格属性：2-市场调节价 3-试行价',
  `price`            DECIMAL(10,2) NOT NULL COMMENT '备案价格（拟执行价）',
  `cost_amount`      DECIMAL(10,2) NULL COMMENT '成本测算金额',
  `filing_authority` VARCHAR(100)  NOT NULL COMMENT '备案机关',
  `ext_filing_no`    VARCHAR(64)   NULL COMMENT '备案机关编号',
  `filing_date`      DATE          NOT NULL COMMENT '备案日期',
  `publish_channel`  VARCHAR(100)  NULL COMMENT '公示渠道',
  `publish_start`    DATE          NULL COMMENT '公示开始日',
  `publish_end`      DATE          NULL COMMENT '公示结束日（≥开始+7个工作日）',
  `status`           TINYINT       NOT NULL DEFAULT 0 COMMENT '0-草稿 1-已备案 2-公示中 3-已生效 4-已失效',
  `lock_until`       DATE          NULL COMMENT '锁价截止日（备案日+12个月）',
  `attachment_url`   VARCHAR(500)  NULL COMMENT '公示快照/附件地址',
  `expire_time`      DATETIME      NULL COMMENT '失效时间',
  `del_flag`         TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-正常 1-删除',
  `remark`           VARCHAR(500)  NULL COMMENT '备注',
  `create_by`        VARCHAR(64)   NOT NULL DEFAULT '' COMMENT '创建人',
  `create_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`        VARCHAR(64)   NOT NULL DEFAULT '' COMMENT '更新人',
  `update_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by_id`     BIGINT        NOT NULL DEFAULT 0 COMMENT '创建人ID',
  `update_by_id`     BIGINT        NOT NULL DEFAULT 0 COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_price_filing_no` (`filing_no`),
  KEY `idx_price_filing_subject` (`subject_type`, `subject_id`),
  KEY `idx_price_filing_status` (`status`, `lock_until`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '市场调节价备案与公示';

-- ---------------------------------------------------------------------
-- §6 菜单按钮：浮动定价审批（finance:price:approve）
--    页面不新增菜单——两个功能都是「价格管理」页内的页签，沿用 1007 的查看权限，
--    只把「审批」这一个动作单独抽成权限点，避免物价员自己提自己批。
-- ---------------------------------------------------------------------
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`,
                        `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`,
                        `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`)
SELECT 9210000000000002147, '价格管理-浮动定价审批', 1007, 3, 3, NULL, NULL, 'finance.price.approve',
       NULL, 'finance:price:approve', 0, 0, 0, 1, 1,
       'sql523', NOW(), 'sql523', NOW(), 0, '浮动定价申请审批（sql/523）'
WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM `sys_menu` WHERE id = 9210000000000002147) t)
  AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM `sys_menu` WHERE permission = 'finance:price:approve' AND del_flag = 0) t);

-- ---------------------------------------------------------------------
-- §7 授权：审批权只给「院领导 / 院办值班管理员」，不给物价员
--     理由：浮动定价是物价员提、院办批；同一角色既能提又能批，审批流形同虚设。
--     两个角色原本没有「价格管理」页面（1007），一并补查看权限，否则进不了页面也就点不到审批按钮。
--     系统管理员（role_id=1）按既有约定只授审批点、不授修改权：它不承担业务操作。
-- ---------------------------------------------------------------------
-- 7.1 院领导(18)、院办值班管理员(36)：补价格管理页面查看权限
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`)
SELECT 9210000000000052310 + ROW_NUMBER() OVER (ORDER BY r.id), r.id, 1007
FROM `sys_role` r
WHERE r.id IN (18, 36)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm WHERE rm.role_id = r.id AND rm.menu_id = 1007);

-- 7.2 院领导(18)、院办值班管理员(36)、系统管理员(1)：授审批点
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`)
SELECT 9210000000000052320 + ROW_NUMBER() OVER (ORDER BY r.id), r.id, 9210000000000002147
FROM `sys_role` r
WHERE r.id IN (1, 18, 36)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm
                  WHERE rm.role_id = r.id AND rm.menu_id = 9210000000000002147);

-- 7.3 回收物价员(40)的审批点：复核「提交-审批」不落在同一角色上
DELETE FROM `sys_role_menu` WHERE role_id = 40 AND menu_id = 9210000000000002147;

-- ---------------------------------------------------------------------
-- §8 演示数据：手术费四档各一张「已通过」的浮动单（现执行价 = 基准价，浮动率 1.0000）
--    这样价格管理页一进去就能看到单据长什么样、审批轨迹怎么留，
--    也证明现有执行价确实落在允许区间内。重复执行不会重复插入。
-- ---------------------------------------------------------------------
INSERT INTO `biz_price_float_apply` (`id`, `apply_no`, `item_type`, `item_id`, `item_code`, `item_name`,
                                     `price_type`, `base_price`, `current_price`, `apply_price`, `float_rate`,
                                     `low_rate`, `high_rate`, `basis_doc`, `reason`, `status`,
                                     `submit_by`, `submit_time`, `approve_by`, `approve_time`, `approve_opinion`,
                                     `effective_time`, `del_flag`, `remark`,
                                     `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT * FROM (
  SELECT 89000000000000601 AS id, 'FP20261215001' AS apply_no, 'TREATMENT' AS item_type,
         89000000000000401 AS item_id, 'OP_L1' AS item_code, '一级手术费' AS item_name,
         1 AS price_type, 600.00 AS base_price, 600.00 AS current_price, 600.00 AS apply_price,
         1.0000 AS float_rate, 0.9000 AS low_rate, 1.1500 AS high_rate,
         '演示口径（待按湘医保发手术类项目核对）' AS basis_doc,
         '按省级基准价执行，暂不上浮' AS reason, 2 AS status,
         '周敏' AS submit_by, '2026-12-01 09:10:00' AS submit_time,
         '刘建国' AS approve_by, '2026-12-02 15:20:00' AS approve_time,
         '同意按基准价执行' AS approve_opinion, '2026-12-02 15:20:00' AS effective_time,
         0 AS del_flag, '演示数据（sql/523）' AS remark,
         'sql523' AS create_by, NOW() AS create_time, 'sql523' AS update_by, NOW() AS update_time,
         0 AS create_by_id, 0 AS update_by_id
  UNION ALL SELECT 89000000000000602, 'FP20261215002', 'TREATMENT', 89000000000000402, 'OP_L2', '二级手术费',
         1, 1500.00, 1500.00, 1500.00, 1.0000, 0.9000, 1.1500,
         '演示口径（待按湘医保发手术类项目核对）', '按省级基准价执行，暂不上浮', 2,
         '周敏', '2026-12-01 09:12:00', '刘建国', '2026-12-02 15:22:00',
         '同意按基准价执行', '2026-12-02 15:22:00', 0, '演示数据（sql/523）',
         'sql523', NOW(), 'sql523', NOW(), 0, 0
  UNION ALL SELECT 89000000000000603, 'FP20261215003', 'TREATMENT', 89000000000000403, 'OP_L3', '三级手术费',
         1, 2800.00, 2800.00, 2800.00, 1.0000, 0.9000, 1.1500,
         '演示口径（待按湘医保发手术类项目核对）', '按省级基准价执行，暂不上浮', 2,
         '周敏', '2026-12-01 09:15:00', '刘建国', '2026-12-02 15:25:00',
         '同意按基准价执行', '2026-12-02 15:25:00', 0, '演示数据（sql/523）',
         'sql523', NOW(), 'sql523', NOW(), 0, 0
  UNION ALL SELECT 89000000000000604, 'FP20261215004', 'TREATMENT', 89000000000000404, 'OP_L4', '四级手术费',
         1, 4200.00, 4200.00, 4200.00, 1.0000, 0.9000, 1.1500,
         '演示口径（待按湘医保发手术类项目核对）', '按省级基准价执行，暂不上浮', 2,
         '周敏', '2026-12-01 09:18:00', '刘建国', '2026-12-02 15:28:00',
         '同意按基准价执行', '2026-12-02 15:28:00', 0, '演示数据（sql/523）',
         'sql523', NOW(), 'sql523', NOW(), 0, 0
) t
WHERE NOT EXISTS (SELECT 1 FROM `biz_price_float_apply` a WHERE a.apply_no = t.apply_no);

-- ---------------------------------------------------------------------
-- §9 演示数据：前两个体检套餐的备案与公示（已生效 / 公示中）
--    体检套餐的实际执行价仍由体检定价流程维护，本表只做备案与公示留痕。
-- ---------------------------------------------------------------------
INSERT INTO `biz_price_filing` (`id`, `filing_no`, `subject_type`, `subject_id`, `subject_code`, `subject_name`,
                                 `price_type`, `price`, `cost_amount`, `filing_authority`, `ext_filing_no`,
                                 `filing_date`, `publish_channel`, `publish_start`, `publish_end`,
                                 `status`, `lock_until`, `attachment_url`, `del_flag`, `remark`,
                                 `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT * FROM (
  SELECT 89000000000000701 AS id, 'BF20261120001' AS filing_no, 2 AS subject_type,
         p.id AS subject_id, p.package_code AS subject_code, p.package_name AS subject_name,
         2 AS price_type, p.price AS price, ROUND(p.price * 0.82, 2) AS cost_amount,
         '长沙市医疗保障局' AS filing_authority, 'CS-YB-2026-1120-01' AS ext_filing_no,
         '2026-11-20' AS filing_date, '医院官网 / 门诊大厅公示栏' AS publish_channel,
         '2026-11-23' AS publish_start, '2026-12-01' AS publish_end,
         3 AS status, DATE_ADD('2026-11-20', INTERVAL 12 MONTH) AS lock_until,
         NULL AS attachment_url, 0 AS del_flag,
         '市场调节价备案（演示数据，sql/523）' AS remark,
         'sql523' AS create_by, NOW() AS create_time, 'sql523' AS update_by, NOW() AS update_time,
         0 AS create_by_id, 0 AS update_by_id
  FROM `sys_checkup_package` p
  WHERE p.del_flag = 0 AND p.package_code = 'PK001'
  UNION ALL
  SELECT 89000000000000702, 'BF20261208002', 2,
         p.id, p.package_code, p.package_name,
         2, p.price, ROUND(p.price * 0.82, 2),
         '长沙市医疗保障局', 'CS-YB-2026-1208-02',
         '2026-12-08', '医院官网 / 门诊大厅公示栏',
         '2026-12-10', '2026-12-22',
         2, DATE_ADD('2026-12-08', INTERVAL 12 MONTH),
         NULL, 0, '市场调节价备案（演示数据，sql/523）',
         'sql523', NOW(), 'sql523', NOW(), 0, 0
  FROM `sys_checkup_package` p
  WHERE p.del_flag = 0 AND p.package_code = 'PK002'
) t
WHERE NOT EXISTS (SELECT 1 FROM `biz_price_filing` f WHERE f.filing_no = t.filing_no);

-- ---------------------------------------------------------------------
-- §10 回查
-- ---------------------------------------------------------------------
SELECT item_code, item_name, price, price_type, base_price, float_low_rate, float_high_rate
FROM `sys_treatment_item` WHERE item_code LIKE 'OP_L%' AND del_flag = 0 ORDER BY item_code;

SELECT apply_no, item_name, base_price, current_price, apply_price, float_rate, status, approve_by
FROM `biz_price_float_apply` WHERE del_flag = 0 ORDER BY apply_no;

SELECT filing_no, subject_name, price, filing_authority, status, publish_start, publish_end, lock_until
FROM `biz_price_filing` WHERE del_flag = 0 ORDER BY filing_no;

SELECT COUNT(*) AS dict_rows FROM `sys_dict_data`
WHERE dict_type IN ('his_price_type', 'his_price_float_status', 'his_price_filing_status',
                    'his_price_filing_subject') AND del_flag = 0;

SELECT id, menu_name, permission FROM `sys_menu` WHERE permission = 'finance:price:approve';

-- ---------------------------------------------------------------------
-- §11 执行后清权限缓存（否则新权限点不生效）：
--   redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del
-- ---------------------------------------------------------------------