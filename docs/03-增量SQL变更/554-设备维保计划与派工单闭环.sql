-- =====================================================================
-- 554 设备维保闭环：年度维保计划 + 派工单 + 保修到期日 + 菜单权限
-- 背景：原来只有「周期提醒 + 事后登记一条记录」，设备科没有计划、没有派工、
--       没有验收，逾期挂账也没有整改单。本次补齐设备科 PM 的前后两端：
--       年度计划（谁来、几月做、预算多少）→ 派工单（派给谁）→ 完工登记（生成维保记录）
-- 幂等：建表 IF NOT EXISTS、加列先查 information_schema、菜单三重 NOT EXISTS
-- 回滚：见文件末尾
-- =====================================================================

-- 1. 保修到期日（分不清在保/脱保，费用口径和派工对象就无从判断）
SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_equipment' AND COLUMN_NAME = 'warranty_end');
SET @sql := IF(@col = 0,
  'ALTER TABLE `sys_equipment` ADD COLUMN `warranty_end` date COMMENT ''保修到期日'' AFTER `last_maintain_date`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2. 维保计划
CREATE TABLE IF NOT EXISTS `biz_equipment_maintain_plan` (
  `id` bigint NOT NULL COMMENT '维保计划ID',
  `plan_year` smallint NOT NULL COMMENT '计划年度',
  `plan_month` tinyint NOT NULL COMMENT '计划月份（1-12）',
  `equipment_id` bigint NOT NULL DEFAULT '0' COMMENT '设备ID',
  `equipment_code` varchar(32) COMMENT '设备编码（快照）',
  `equipment_name` varchar(200) COMMENT '设备名称（快照）',
  `dept_id` bigint COMMENT '使用科室ID（快照）',
  `dept_name` varchar(100) COMMENT '使用科室名称（快照）',
  `maintain_type` tinyint NOT NULL DEFAULT '1' COMMENT '计划类型（1-保养 2-维修 3-巡检）',
  `cycle_days` int NOT NULL DEFAULT '180' COMMENT '本次计划周期（天）',
  `plan_date` date NOT NULL COMMENT '计划执行日期',
  `responsible` tinyint NOT NULL DEFAULT '1' COMMENT '责任方（1-原厂保修 2-第三方维保 3-自修）',
  `budget` decimal(12,2) COMMENT '预算费用（元）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '计划状态（1-待执行 2-已派工 3-已完成 4-已取消）',
  `order_id` bigint COMMENT '最新派工单ID',
  `remark` varchar(255) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pm_plan` (`equipment_id`,`plan_year`,`plan_month`,`maintain_type`,`del_flag`),
  KEY `idx_pm_plan_date` (`plan_date`),
  KEY `idx_pm_plan_status` (`status`,`plan_year`,`plan_month`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备维保计划';

-- 3. 派工单
CREATE TABLE IF NOT EXISTS `biz_equipment_maintain_order` (
  `id` bigint NOT NULL COMMENT '派工单ID',
  `order_no` varchar(32) NOT NULL COMMENT '工单号',
  `plan_id` bigint COMMENT '维保计划ID',
  `equipment_id` bigint NOT NULL DEFAULT '0' COMMENT '设备ID',
  `equipment_code` varchar(32) COMMENT '设备编码（快照）',
  `equipment_name` varchar(200) COMMENT '设备名称（快照）',
  `dept_id` bigint COMMENT '使用科室ID（快照）',
  `dept_name` varchar(100) COMMENT '使用科室名称（快照）',
  `maintain_type` tinyint NOT NULL DEFAULT '1' COMMENT '维保类型（1-保养 2-维修 3-巡检）',
  `responsible` tinyint NOT NULL DEFAULT '1' COMMENT '责任方（1-原厂保修 2-第三方维保 3-设备科自修）',
  `assigner_name` varchar(50) COMMENT '派单人',
  `handler_name` varchar(50) COMMENT '执行人',
  `plan_date` date NOT NULL COMMENT '计划日期',
  `finish_date` date COMMENT '完工日期',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '工单状态（1-待派工 2-已派工 3-已完成 4-已作废）',
  `maintain_id` bigint COMMENT '完工生成的维保记录ID',
  `cost` decimal(12,2) COMMENT '实际费用（元）',
  `maintain_result` tinyint COMMENT '维保结果（0-异常 1-正常）',
  `overdue_days` int NOT NULL DEFAULT '0' COMMENT '建单时已逾期天数',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pm_order_no` (`order_no`),
  KEY `idx_pm_order_plan` (`plan_id`),
  KEY `idx_pm_order_status` (`status`,`plan_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备维保派工单';

-- 4. 菜单：设备管理（902）下加「维保计划」页 + 4 个按钮码
INSERT INTO `sys_menu` (`id`,`menu_name`,`parent_id`,`menu_key`,`path`,`component`,`permission`,`menu_type`,`sort_order`,`status`,`icon`,`is_frame`,`is_cache`,`is_visible`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000000001,'维保计划',902,'equipment-maintain-plan','/equipment-maintain-plan','equipment/MaintainPlanView','asset:equipment:plan:list',2,3,1,'Calendar',0,0,1,
       'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 5540000000000000001
                   OR `menu_key` = 'equipment-maintain-plan'
                   OR `permission` = 'asset:equipment:plan:list');

INSERT INTO `sys_menu` (`id`,`menu_name`,`parent_id`,`menu_key`,`path`,`component`,`permission`,`menu_type`,`sort_order`,`status`,`is_frame`,`is_cache`,`is_visible`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000000101,'维保计划-生成',5540000000000000001,'equipment-maintain-plan-generate',NULL,NULL,'asset:equipment:plan:generate',3,1,1,0,0,1,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 5540000000000000101 OR `permission` = 'asset:equipment:plan:generate');

INSERT INTO `sys_menu` (`id`,`menu_name`,`parent_id`,`menu_key`,`path`,`component`,`permission`,`menu_type`,`sort_order`,`status`,`is_frame`,`is_cache`,`is_visible`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000000102,'维保计划-派工',5540000000000000001,'equipment-maintain-plan-assign',NULL,NULL,'asset:equipment:order:assign',3,2,1,0,0,1,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 5540000000000000102 OR `permission` = 'asset:equipment:order:assign');

INSERT INTO `sys_menu` (`id`,`menu_name`,`parent_id`,`menu_key`,`path`,`component`,`permission`,`menu_type`,`sort_order`,`status`,`is_frame`,`is_cache`,`is_visible`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000000103,'维保计划-完工',5540000000000000001,'equipment-maintain-plan-finish',NULL,NULL,'asset:equipment:order:finish',3,3,1,0,0,1,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 5540000000000000103 OR `permission` = 'asset:equipment:order:finish');

INSERT INTO `sys_menu` (`id`,`menu_name`,`parent_id`,`menu_key`,`path`,`component`,`permission`,`menu_type`,`sort_order`,`status`,`is_frame`,`is_cache`,`is_visible`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000000104,'维保计划-作废',5540000000000000001,'equipment-maintain-plan-void',NULL,NULL,'asset:equipment:order:void',3,4,1,0,0,1,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 5540000000000000104 OR `permission` = 'asset:equipment:order:void');

-- 5. 授权：系统管理员（role 1）与设备与供应室管理员（role 39）
INSERT INTO `sys_role_menu` (`id`,`role_id`,`menu_id`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000001001,1,5540000000000000001,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 1 AND `menu_id` = 5540000000000000001);
INSERT INTO `sys_role_menu` (`id`,`role_id`,`menu_id`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000001002,39,5540000000000000001,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 39 AND `menu_id` = 5540000000000000001);

INSERT INTO `sys_role_menu` (`id`,`role_id`,`menu_id`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000001011,1,5540000000000000101,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 1 AND `menu_id` = 5540000000000000101);
INSERT INTO `sys_role_menu` (`id`,`role_id`,`menu_id`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000001012,1,5540000000000000102,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 1 AND `menu_id` = 5540000000000000102);
INSERT INTO `sys_role_menu` (`id`,`role_id`,`menu_id`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000001013,1,5540000000000000103,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 1 AND `menu_id` = 5540000000000000103);
INSERT INTO `sys_role_menu` (`id`,`role_id`,`menu_id`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000001014,1,5540000000000000104,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 1 AND `menu_id` = 5540000000000000104);

INSERT INTO `sys_role_menu` (`id`,`role_id`,`menu_id`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000001021,39,5540000000000000101,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 39 AND `menu_id` = 5540000000000000101);
INSERT INTO `sys_role_menu` (`id`,`role_id`,`menu_id`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000001022,39,5540000000000000102,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 39 AND `menu_id` = 5540000000000000102);
INSERT INTO `sys_role_menu` (`id`,`role_id`,`menu_id`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000001023,39,5540000000000000103,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 39 AND `menu_id` = 5540000000000000103);
INSERT INTO `sys_role_menu` (`id`,`role_id`,`menu_id`,`create_by`,`create_time`,`update_by`,`update_time`)
SELECT 5540000000000001024,39,5540000000000000104,'system',NOW(),'system',NOW()
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 39 AND `menu_id` = 5540000000000000104);

-- 回滚（先删授权再删菜单，最后删表/列）
-- DELETE FROM sys_role_menu WHERE id BETWEEN 5540000000000001001 AND 5540000000000001024;
-- DELETE FROM sys_menu WHERE id IN (5540000000000000001,5540000000000000101,5540000000000000102,5540000000000000103,5540000000000000104);
-- DROP TABLE IF EXISTS biz_equipment_maintain_order;
-- DROP TABLE IF EXISTS biz_equipment_maintain_plan;
-- ALTER TABLE sys_equipment DROP COLUMN warranty_end;
