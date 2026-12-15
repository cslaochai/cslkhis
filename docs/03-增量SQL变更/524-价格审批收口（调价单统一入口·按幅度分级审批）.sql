-- =====================================================================
-- 524-价格审批收口：所有调价走调价单 + 按幅度分级审批
-- 日期：2026-12-15
-- 前置：523-价格治理 已执行（biz_price_float_apply 已在库）
--
-- 为什么要做：
--   523 之后仍有两条路径能改价：浮动定价（要审批）和价格页行内「调价」（直接 UPDATE 生效）。
--   同一个人可以先绕开审批在行内改价，审计时调价历史里只有一条记录、没有任何审批单据与之对应，
--   这就是医保飞检最常挑的「无审批调价」。本次把两条路径收成一条：
--
--   ① 行内「调价」不再直接改价，改为发起一张「直接调价单」（change_type=0），
--      必须填政策依据（集采批次 / 挂网价文件 / 医保目录文号），审批通过才回写价表；
--   ② 浮动定价仍是 change_type=1，只是审批人不再写死，改由 sys_price_approval_rule 按幅度命中；
--   ③ 价表只由「审批通过」这一个事务方法写入，PriceService.changePrice 已删除。
--
-- 分级依据（真实医院三分法：执行类 / 授权类 / 决策类）：
--   幅度 ≤5%   → 1 物价科负责人复核
--   幅度 ≤15%  → 2 分管副院长审批
--   其余       → 3 价格管理委员会（超区间、新增项目、大幅调整）
--   金额口径需年用量数据，本系统暂无可靠用量基线，故只用幅度；正式上线应补「年影响金额」条件。
--
-- 本次改动：
--   §1 biz_price_float_apply 增加 change_type / approval_level 两列
--   §2 新表 sys_price_approval_rule（幅度 → 审批层级）
--   §3 规则铺底（三档）
--   §4 历史单据回填（change_type=1，approval_level 按幅度算）
--   §5 回查
--
-- 幂等：加列走 information_schema 判断；建表 IF NOT EXISTS；规则带 NOT EXISTS。
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- §1 biz_price_float_apply 增加单据类型与审批层级
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS tmp_add_float_col;
DELIMITER $$
CREATE PROCEDURE tmp_add_float_col(IN p_col VARCHAR(64), IN p_ddl TEXT)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_price_float_apply'
                     AND COLUMN_NAME = p_col) THEN
        SET @ddl = CONCAT('ALTER TABLE biz_price_float_apply ADD COLUMN ', p_ddl);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL tmp_add_float_col('change_type',
    "change_type TINYINT NOT NULL DEFAULT 1 COMMENT '单据类型：0-直接调价 1-区间浮动' AFTER apply_no");
CALL tmp_add_float_col('approval_level',
    "approval_level TINYINT NOT NULL DEFAULT 1 COMMENT '审批层级：1-物价科负责人 2-分管副院长 3-价格管理委员会' AFTER status");

DROP PROCEDURE IF EXISTS tmp_add_float_col;

-- ---------------------------------------------------------------------
-- §2 价格审批规则表
--   命中方式：取该价格属性下（含 price_type 为 NULL 的通配档）能覆盖当前幅度的一档，
--   一档都不命中 → 按最高层级 3 走（缺配置时宁可升级审批，也不能放大额调价过去）。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_price_approval_rule` (
  `id`                 BIGINT       NOT NULL COMMENT '主键（雪花/固定种子）',
  `rule_name`          VARCHAR(64)  NOT NULL COMMENT '规则名称',
  `price_type`         TINYINT      NULL COMMENT '价格属性：1-政府指导价 2-市场调节价 3-试行价；NULL=不限',
  `max_abs_rate`       DECIMAL(6,4) NOT NULL COMMENT '幅度上限（0.0500=5%以内）',
  `approval_level`     TINYINT      NOT NULL COMMENT '审批层级：1-物价科负责人 2-分管副院长 3-价格管理委员会',
  `approve_permission` VARCHAR(64)  NOT NULL DEFAULT 'finance:price:approve' COMMENT '该层级所需审批权限码',
  `sort_order`         INT          NOT NULL DEFAULT 0 COMMENT '排序',
  `status`             TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：0-停用 1-启用',
  `del_flag`           TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-正常 1-删除',
  `remark`             VARCHAR(255) NULL COMMENT '备注',
  `create_by`          VARCHAR(64)  NULL COMMENT '创建人',
  `create_time`        DATETIME     NULL COMMENT '创建时间',
  `update_by`          VARCHAR(64)  NULL COMMENT '更新人',
  `update_time`        DATETIME     NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_status_rate` (`status`, `max_abs_rate`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '价格审批规则（调整幅度→审批层级）';

-- ---------------------------------------------------------------------
-- §3 规则铺底：三档
-- ---------------------------------------------------------------------
INSERT INTO `sys_price_approval_rule`
(`id`, `rule_name`, `price_type`, `max_abs_rate`, `approval_level`, `approve_permission`, `sort_order`, `status`, `del_flag`, `remark`, `create_by`, `create_time`)
SELECT 9210000000000003101, '小幅调价：物价科负责人复核', NULL, 0.0500, 1, 'finance:price:approve', 1, 1, 0,
       '幅度≤5%，例：挂网价联动、集采中选价替换；由物价科负责人核对依据后放行',
       'system', NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_price_approval_rule` WHERE `id` = 9210000000000003101);

INSERT INTO `sys_price_approval_rule`
(`id`, `rule_name`, `price_type`, `max_abs_rate`, `approval_level`, `approve_permission`, `sort_order`, `status`, `del_flag`, `remark`, `create_by`, `create_time`)
SELECT 9210000000000003102, '中等调价：分管副院长审批', NULL, 0.1500, 2, 'finance:price:approve', 2, 1, 0,
       '5%＜幅度≤15%，含政府指导价区间内的上限浮动；需分管副院长签批',
       'system', NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_price_approval_rule` WHERE `id` = 9210000000000003102);

INSERT INTO `sys_price_approval_rule`
(`id`, `rule_name`, `price_type`, `max_abs_rate`, `approval_level`, `approve_permission`, `sort_order`, `status`, `del_flag`, `remark`, `create_by`, `create_time`)
SELECT 9210000000000003103, '大幅/超区间调价：价格管理委员会', NULL, 9.9999, 3, 'finance:price:approve', 3, 1, 0,
       '幅度＞15%、超省定浮动区间、新增项目定价，须上价格管理委员会（院长办公会）',
       'system', NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_price_approval_rule` WHERE `id` = 9210000000000003103);

-- ---------------------------------------------------------------------
-- §4 历史单据回填
--   523 阶段的单据全部是区间浮动；层级按 |浮动率-1| 反算，与 §3 的档位一致。
--   注意：加列时带 DEFAULT 1，老数据的 approval_level 已经被填成 1，所以这里必须全表重算，
--   不能只补 NULL —— 否则 660/600=+10% 这种单子会被错记成「物价科负责人复核」。
-- ---------------------------------------------------------------------
UPDATE `biz_price_float_apply`
SET `change_type` = 1
WHERE `change_type` IS NULL OR `change_type` NOT IN (0, 1);

UPDATE `biz_price_float_apply`
SET `approval_level` = CASE
    WHEN ABS(`float_rate` - 1) <= 0.0500 THEN 1
    WHEN ABS(`float_rate` - 1) <= 0.1500 THEN 2
    ELSE 3
END
WHERE `del_flag` = 0;

-- ---------------------------------------------------------------------
-- §5 回查
-- ---------------------------------------------------------------------
SELECT '价表审批规则' AS `检查项`, COUNT(*) AS `条数`, GROUP_CONCAT(CONCAT(`approval_level`, ':', `max_abs_rate`) ORDER BY `max_abs_rate`) AS `明细`
FROM `sys_price_approval_rule` WHERE `del_flag` = 0;

SELECT '调价单类型分布' AS `检查项`, `change_type`, `approval_level`, COUNT(*) AS `单数`
FROM `biz_price_float_apply` WHERE `del_flag` = 0
GROUP BY `change_type`, `approval_level` ORDER BY `change_type`, `approval_level`;