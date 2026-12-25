-- 661-医保对账差异台账（差异落库 · 逐笔处理 · 独立菜单入口）
-- 背景（2026-12-24）：
--   报盘日对账此前是一次性计算：/charge/settlement/reconcile 每次现场勾对本地账单与医保侧流水，
--   差异只回给前端弹框，不落库。统一待办里那条 ins-reconcile 提醒一办结、浏览器一关，
--   当期的差异明细就再也找不回来（除非有人记得账期再点一次对账）。这不符合对账留存要求：
--   差异是底账，待办只是提醒；账期差异必须有独立台账可查、可导出、可逐笔留痕。
-- 本单落三件事：
--   a) 新表 biz_insurance_reconcile_diff：对账差异逐笔落库，唯一键（账期 + 结算单号 + 差异类型）幂等；
--      重跑对账只刷新金额与说明，不覆盖已人工处理的结论（handle_status 已不是 0 的行原样保留）。
--   b) 差异处理状态：0-待处理 1-已补传 2-已冲正 3-无需处理 4-已消除。
--      4-已消除 由系统自动置：下一轮对账该笔差异不再复现即视为补平，不再占人工。
--   c) 新菜单「医保对账差异台账」/insurance/reconcile-diffs，perm finance:insuranceReconcile:list，
--      处理按钮 perm finance:insuranceReconcile:edit，授 role 16 医保结算员。

-- ---------- a) 差异台账表 ----------
CREATE TABLE IF NOT EXISTS `biz_insurance_reconcile_diff`
(
    `id`            bigint       NOT NULL COMMENT '主键ID',
    `bill_date`     date         NOT NULL COMMENT '账期日（本地结算账单日）',
    `settle_no`     varchar(64)  NOT NULL DEFAULT '' COMMENT '本地结算账单号（勾对键；医保侧多出时为医保侧单号）',
    `trade_no`      varchar(64)           DEFAULT NULL COMMENT '医保交易号（医保侧无此笔时为空）',
    `diff_type`     tinyint      NOT NULL COMMENT '差异类型（1-本地有医保侧无 2-金额不符 3-医保侧多出 4-总账与明细不符）',
    `diff_desc`     varchar(500) NOT NULL DEFAULT '' COMMENT '差异说明',
    `local_amount`  decimal(12, 2)        DEFAULT NULL COMMENT '本地金额',
    `remote_amount` decimal(12, 2)        DEFAULT NULL COMMENT '医保侧金额（医保侧无此笔时为空）',
    `handle_status` tinyint      NOT NULL DEFAULT '0' COMMENT '处理状态（0-待处理 1-已补传 2-已冲正 3-无需处理 4-已消除）',
    `handle_remark` varchar(500)          DEFAULT NULL COMMENT '处理说明',
    `handle_by`     varchar(64)           DEFAULT NULL COMMENT '处理人姓名',
    `handle_by_id`  bigint                DEFAULT NULL COMMENT '处理人ID',
    `handle_time`   datetime              DEFAULT NULL COMMENT '处理时间',
    `batch_no`      varchar(32)  NOT NULL DEFAULT '' COMMENT '最后一次写入的对账批次号（yyyyMMddHHmmss）',
    `remark`        varchar(500)          DEFAULT NULL COMMENT '备注',
    `create_by`     varchar(64)  NOT NULL DEFAULT '' COMMENT '创建人',
    `create_time`   datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_by`     varchar(64)  NOT NULL DEFAULT '' COMMENT '更新人',
    `update_time`   datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `del_flag`      tinyint      NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
    `create_by_id`  bigint       NOT NULL DEFAULT '0' COMMENT '创建人ID',
    `update_by_id`  bigint       NOT NULL DEFAULT '0' COMMENT '更新人ID',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_date_settle_type` (`bill_date`, `settle_no`, `diff_type`, `del_flag`),
    KEY `idx_date_status` (`bill_date`, `handle_status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='医保对账差异台账（账期差异逐笔留存）';

-- ---------- c) 菜单 + 处理按钮码 ----------
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by,
                      update_time, del_flag, remark, create_by_id, update_by_id)
VALUES (9210000000000079100, '医保对账差异台账', 4106, 2, 2, '/insurance/reconcile-diffs',
        'insurance/InsuranceReconcileDiffView', 'finance.insuranceReconcile', 'Tickets', 'finance:insuranceReconcile:list',
        0, 1, 1, 1, 1, 'sql661', now(), 'sql661', now(), 0, '账期对账差异逐笔台账（处理方式留痕）', 1, 1)
ON DUPLICATE KEY UPDATE menu_name   = VALUES(menu_name),
                        parent_id   = VALUES(parent_id),
                        sort_order  = VALUES(sort_order),
                        menu_type   = VALUES(menu_type),
                        path        = VALUES(path),
                        component   = VALUES(component),
                        menu_key    = VALUES(menu_key),
                        permission  = VALUES(permission),
                        is_visible  = VALUES(is_visible),
                        status      = VALUES(status),
                        del_flag    = 0,
                        remark      = VALUES(remark),
                        update_by   = 'sql661',
                        update_time = now();

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by,
                      update_time, del_flag, remark, create_by_id, update_by_id)
VALUES (9210000000000079101, '对账差异-处理', 9210000000000079100, 1, 3, NULL, NULL,
        'finance.insuranceReconcile:handle', NULL, 'finance:insuranceReconcile:edit', 0, 1, 1, 0, 1,
        'sql661', now(), 'sql661', now(), 0, NULL, 1, 1)
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name),
                        parent_id = VALUES(parent_id),
                        permission = VALUES(permission),
                        is_visible = VALUES(is_visible),
                        status    = VALUES(status),
                        del_flag  = 0,
                        update_by = 'sql661',
                        update_time = now();

-- 授 role 16 医保结算员（与 finance:insurance:edit 同一归口）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id,
                           update_by_id)
VALUES (9210000000000079111, 16, 9210000000000079100, 'sql661', now(), 'sql661', now(), 1, 1),
       (9210000000000079112, 16, 9210000000000079101, 'sql661', now(), 'sql661', now(), 1, 1)
ON DUPLICATE KEY UPDATE update_by = 'sql661', update_time = now();
