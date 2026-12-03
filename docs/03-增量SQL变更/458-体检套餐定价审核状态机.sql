-- =============================================================================
-- 458 体检套餐定价审核状态机（草稿 → 待审核 → 已生效 / 已驳回）
-- 日期：2026-12-03
-- 背景：410 把套餐建价权给了物价员，但价格、最低折扣率由同一人填完即生效，
--       等于自定价、自划底线、自放行；本文件补价格审批链。
--
-- 状态机（review_status，与启停 status 正交）：
--   0-草稿 ──提交──▶ 1-待审核 ──通过──▶ 2-已生效
--      ▲                │  └──驳回──▶ 3-已驳回 ──修改/提交──▶ 1-待审核
--      └── 撤回（仅提交人）◀┘
--   只有「2-已生效 + 1-启用」的套餐进入体检登记下拉；改价保存即回 0-草稿重新审批。
--
-- 授权：role 40 物价员 → 提交/撤回（checkup:package:submit）
--       role 26 医务科管理员 → 审批通过/驳回（checkup:package:approve）
--       注：审批岗按医院价格管理委员会口径可替换为院领导(18)/经管办，改 D 段角色即可。
-- 幂等：可重复执行；ALTER 动态判重，菜单/授权 INSERT 带三道键 NOT EXISTS 守卫。
-- 回滚见 458-回滚.sql
-- =============================================================================

-- ----------------------------------------------------------------------------
-- A. 审核字段（6 列，逐列动态判重）
-- ----------------------------------------------------------------------------
SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_checkup_package ADD COLUMN `review_status` tinyint NOT NULL DEFAULT 0 COMMENT ''定价审核状态（0-草稿 1-待审核 2-已生效 3-已驳回）'' AFTER `status`',
    'DO 0')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_checkup_package' AND COLUMN_NAME = 'review_status');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_checkup_package ADD COLUMN `submit_by` varchar(64) DEFAULT NULL COMMENT ''提交审核人姓名'' AFTER `review_status`',
    'DO 0')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_checkup_package' AND COLUMN_NAME = 'submit_by');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_checkup_package ADD COLUMN `submit_time` datetime DEFAULT NULL COMMENT ''提交审核时间'' AFTER `submit_by`',
    'DO 0')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_checkup_package' AND COLUMN_NAME = 'submit_time');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_checkup_package ADD COLUMN `approve_by` varchar(64) DEFAULT NULL COMMENT ''审批人姓名'' AFTER `submit_time`',
    'DO 0')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_checkup_package' AND COLUMN_NAME = 'approve_by');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_checkup_package ADD COLUMN `approve_time` datetime DEFAULT NULL COMMENT ''审批时间'' AFTER `approve_by`',
    'DO 0')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_checkup_package' AND COLUMN_NAME = 'approve_time');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_checkup_package ADD COLUMN `approve_opinion` varchar(500) DEFAULT NULL COMMENT ''审批意见（通过/驳回均留痕，驳回必填）'' AFTER `approve_time`',
    'DO 0')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_checkup_package' AND COLUMN_NAME = 'approve_opinion');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ----------------------------------------------------------------------------
-- B. 存量回填：已上线使用的套餐一律视为「已生效」，避免登记下拉瞬间清空
--    新增套餐由业务侧从 0-草稿 起走审批
-- ----------------------------------------------------------------------------
UPDATE sys_checkup_package
SET review_status = 2
WHERE del_flag = 0 AND review_status <> 2;

-- ----------------------------------------------------------------------------
-- C. 菜单按钮节点（id 取本文件专属段 9210000000000012001~002，三道键判重）
--    457 已把体检两页挂到「患者中心(700)」下，按钮 parent 仍是套餐页 2930
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
SELECT 9210000000000012001, '体检套餐-提交审核', 2930, 3, 3, NULL, NULL, 'checkup.package:submit', NULL,
       'checkup:package:submit', 0, 1, 0, 1, 'admin', NOW(), 'admin', NOW(), 0, NULL, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 9210000000000012001
                   OR menu_key = 'checkup.package:submit' OR permission = 'checkup:package:submit');

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
SELECT 9210000000000012002, '体检套餐-定价审批', 2930, 4, 3, NULL, NULL, 'checkup.package:approve', NULL,
       'checkup:package:approve', 0, 1, 0, 1, 'admin', NOW(), 'admin', NOW(), 0, NULL, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 9210000000000012002
                   OR menu_key = 'checkup.package:approve' OR permission = 'checkup:package:approve');

-- ----------------------------------------------------------------------------
-- D. 授权
--    role 40 物价员：提交/撤回；页面与目录已在 457 后持有（700/2930）
--    role 26 医务科管理员：审批通过/驳回；补「患者中心(700) + 体检套餐(2930)」两个页面节点
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT v.id, v.role_id, v.menu_id FROM (
  SELECT 9210000000000012003 AS id, 40 AS role_id, 9210000000000012001 AS menu_id
  UNION ALL SELECT 9210000000000012004, 26, 700
  UNION ALL SELECT 9210000000000012005, 26, 2930
  UNION ALL SELECT 9210000000000012006, 26, 9210000000000012002
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = v.role_id AND x.menu_id = v.menu_id);

-- ----------------------------------------------------------------------------
-- 校验（执行后手工回查）
-- ----------------------------------------------------------------------------
-- 1) 六列存在：SELECT COLUMN_NAME FROM information_schema.COLUMNS
--    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sys_checkup_package'
--    AND COLUMN_NAME IN ('review_status','submit_by','submit_time','approve_by','approve_time','approve_opinion'); -- 6 行
-- 2) 存量全部已生效：SELECT COUNT(*) FROM sys_checkup_package WHERE del_flag=0 AND review_status<>2; -- 0
-- 3) 权限码：SELECT id, menu_name, permission FROM sys_menu
--    WHERE permission IN ('checkup:package:submit','checkup:package:approve'); -- 2 行
-- 4) 授权：SELECT role_id, menu_id FROM sys_role_menu
--    WHERE (role_id=40 AND menu_id=9210000000000012001)
--       OR (role_id=26 AND menu_id IN (700,2930,9210000000000012002)); -- 4 行
-- 5) 清缓存：Redis DEL his:perm:role:*
