-- 467 导诊服务台：建表 + 菜单 + role7 授权（2026-12-03）
-- 依据《110-前台导诊真实职责与系统功能清单》P6-1/2/3/4 合并落地：
--   便民物品借还（轮椅/平车/拐杖/雨伞/充电宝/寄存）+ 综合服务登记（失物/证明盖章/报告补打邮寄/陪诊）。
-- 口径：导诊台只做咨询指引、便民服务、诉求收集；不挂号、不收费、不办医保与检查预约。
-- id 段：菜单 29656~29659、29661~29662（29660 已被「上报科室代码对照-保存」占用）。

SET NAMES utf8mb4;

-- ---------------------------------------------------------------
-- 1) 便民物品借还
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_frontdesk_loan (
  id                BIGINT       NOT NULL COMMENT '主键',
  item_type         TINYINT      NOT NULL COMMENT '物品类别（1-轮椅 2-平车 3-拐杖 4-雨伞 5-充电宝 6-小件寄存 9-其他）',
  item_name         VARCHAR(100) DEFAULT NULL COMMENT '物品名称/编号',
  borrower_name     VARCHAR(50)  NOT NULL COMMENT '借用人姓名',
  borrower_phone    VARCHAR(20)  DEFAULT NULL COMMENT '借用人手机号',
  borrower_cert_no  VARCHAR(40)  DEFAULT NULL COMMENT '借用人证件号',
  deposit_amount    DECIMAL(10,2) DEFAULT 0.00 COMMENT '押金金额（元）',
  borrow_time       DATETIME     NOT NULL COMMENT '借出时间',
  due_time          DATETIME     DEFAULT NULL COMMENT '应归还时间',
  return_time       DATETIME     DEFAULT NULL COMMENT '实际归还时间',
  disinfect_by      VARCHAR(50)  DEFAULT NULL COMMENT '消毒人',
  disinfect_time    DATETIME     DEFAULT NULL COMMENT '消毒时间',
  status            TINYINT      NOT NULL DEFAULT 1 COMMENT '状态（1-借出中 2-已归还）',
  operator_name     VARCHAR(50)  DEFAULT NULL COMMENT '经办人',
  remark            VARCHAR(500) DEFAULT NULL COMMENT '备注',
  del_flag          TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除（0-未删除 1-已删除）',
  create_by         VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
  create_time       DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by         VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  update_time       DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  create_by_id      BIGINT       DEFAULT 0 COMMENT '创建人ID',
  update_by_id      BIGINT       DEFAULT 0 COMMENT '更新人ID',
  PRIMARY KEY (id),
  KEY idx_loan_status (status, due_time),
  KEY idx_loan_borrower (borrower_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='导诊台便民物品借还记录';

-- ---------------------------------------------------------------
-- 2) 综合服务登记（失物/盖章/报告/陪诊）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_frontdesk_service_record (
  id                BIGINT       NOT NULL COMMENT '主键',
  service_type      TINYINT      NOT NULL COMMENT '服务类型（1-失物招领 2-证明盖章 3-报告补打/邮寄 4-陪诊/志愿者）',
  item_desc         VARCHAR(500) NOT NULL COMMENT '事项内容',
  contact_name      VARCHAR(50)  DEFAULT NULL COMMENT '联系人姓名',
  contact_phone     VARCHAR(20)  DEFAULT NULL COMMENT '联系人手机号',
  cert_type         VARCHAR(50)  DEFAULT NULL COMMENT '证明类型',
  copies            INT          DEFAULT NULL COMMENT '份数',
  report_no         VARCHAR(64)  DEFAULT NULL COMMENT '报告号/检查号',
  express_company   VARCHAR(50)  DEFAULT NULL COMMENT '快递公司',
  express_no        VARCHAR(64)  DEFAULT NULL COMMENT '快递单号',
  occur_time        DATETIME     DEFAULT NULL COMMENT '发生时间',
  receiver_name     VARCHAR(50)  DEFAULT NULL COMMENT '领用人/认领人',
  close_time        DATETIME     DEFAULT NULL COMMENT '办结时间',
  close_by          VARCHAR(50)  DEFAULT NULL COMMENT '办结人',
  close_remark      VARCHAR(500) DEFAULT NULL COMMENT '办结说明',
  status            TINYINT      NOT NULL DEFAULT 1 COMMENT '状态（1-待办 2-已办结 3-已作废）',
  remark            VARCHAR(500) DEFAULT NULL COMMENT '备注',
  del_flag          TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除（0-未删除 1-已删除）',
  create_by         VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
  create_time       DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by         VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  update_time       DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  create_by_id      BIGINT       DEFAULT 0 COMMENT '创建人ID',
  update_by_id      BIGINT       DEFAULT 0 COMMENT '更新人ID',
  PRIMARY KEY (id),
  KEY idx_service_status (status, service_type),
  KEY idx_service_report (report_no),
  KEY idx_service_express (express_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='导诊台综合服务登记';

-- ---------------------------------------------------------------
-- 3) 菜单：门诊服务台目录 + 导诊服务台页面 + 4 个按钮
-- ---------------------------------------------------------------
INSERT INTO sys_menu (id, menu_name, parent_id, path, component, permission, menu_type, icon, sort_order, del_flag, create_by, create_time)
SELECT 29656, '门诊服务台', 0, '/frontdesk-center', NULL, NULL, 1, 'Service', 8, 0, 'sql467', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 29656 OR menu_name = '门诊服务台');

INSERT INTO sys_menu (id, menu_name, parent_id, path, component, permission, menu_type, icon, sort_order, del_flag, create_by, create_time)
SELECT 29657, '导诊服务台', 29656, '/frontdesk', 'frontdesk/FrontDeskView', 'frontdesk:desk:view', 2, 'Service', 1, 0, 'sql467', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 29657 OR menu_name = '导诊服务台');

INSERT INTO sys_menu (id, menu_name, parent_id, path, component, permission, menu_type, icon, sort_order, del_flag, create_by, create_time)
SELECT 29658, '便民借还-借出登记', 29657, NULL, NULL, 'frontdesk:loan:add', 3, NULL, 1, 0, 'sql467', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 29658 OR permission = 'frontdesk:loan:add');

INSERT INTO sys_menu (id, menu_name, parent_id, path, component, permission, menu_type, icon, sort_order, del_flag, create_by, create_time)
SELECT 29659, '便民借还-归还登记', 29657, NULL, NULL, 'frontdesk:loan:edit', 3, NULL, 2, 0, 'sql467', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 29659 OR permission = 'frontdesk:loan:edit');

INSERT INTO sys_menu (id, menu_name, parent_id, path, component, permission, menu_type, icon, sort_order, del_flag, create_by, create_time)
SELECT 29661, '服务登记-新增', 29657, NULL, NULL, 'frontdesk:service:add', 3, NULL, 3, 0, 'sql467', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 29661 OR permission = 'frontdesk:service:add');

INSERT INTO sys_menu (id, menu_name, parent_id, path, component, permission, menu_type, icon, sort_order, del_flag, create_by, create_time)
SELECT 29662, '服务登记-办结', 29657, NULL, NULL, 'frontdesk:service:edit', 3, NULL, 4, 0, 'sql467', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 29662 OR permission = 'frontdesk:service:edit');

-- ---------------------------------------------------------------
-- 4) role7 授权（目录 + 页面 + 4 个按钮）
-- ---------------------------------------------------------------
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046701, 7, 29656, 'sql467', 'sql467' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 7 AND x.menu_id = 29656);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046702, 7, 29657, 'sql467', 'sql467' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 7 AND x.menu_id = 29657);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046703, 7, 29658, 'sql467', 'sql467' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 7 AND x.menu_id = 29658);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046704, 7, 29659, 'sql467', 'sql467' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 7 AND x.menu_id = 29659);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046705, 7, 29661, 'sql467', 'sql467' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 7 AND x.menu_id = 29661);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046706, 7, 29662, 'sql467', 'sql467' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 7 AND x.menu_id = 29662);

-- 清缓存：his:perm:role:10018（role7 前台导诊）


-- 菜单默认值补齐（sys_menu.status/is_visible 为 NULL 时侧边栏不渲染）
UPDATE sys_menu SET status = 1, is_visible = 1, is_frame = 0, is_cache = 0
WHERE id IN (29656, 29657, 29658, 29659, 29661, 29662);
