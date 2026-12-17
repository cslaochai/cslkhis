-- ============================================================
-- 492 病区医护包床配置（医疗组 / 责任护士）
-- 说明：管床医师与责任护士的事实仍在 biz_attending_relation / biz_charge_nurse_relation
--       （admission 级、带时效）。本文件补「配置层」——哪几张床默认归哪个医疗组、
--       归哪个责任护士，用于入院分床/换床时自动带出，之后再按患者手工改写。
--
-- 医疗组复用既有 sys_med_group（医疗组/主诊组，主诊医师列 leader_id），不另建同义表；
-- 只补本模块需要的名称快照、病区归属与删除标志。
-- 删除口径：三张表唯一键都不含 del_flag，删除一律物理删，不做软删（软删行会继续占键位）。
-- ============================================================

-- ----------------------------
-- sys_med_group 补列（幂等：列已存在则跳过）
-- ----------------------------
SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_med_group' AND COLUMN_NAME = 'dept_name') = 0,
  'ALTER TABLE `sys_med_group` ADD COLUMN `dept_name` varchar(100) NOT NULL DEFAULT '''' COMMENT ''科室名称（快照）'' AFTER `dept_id`',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_med_group' AND COLUMN_NAME = 'ward_id') = 0,
  'ALTER TABLE `sys_med_group` ADD COLUMN `ward_id` bigint NOT NULL DEFAULT 0 COMMENT ''病区ID（0=跨病区收治）'' AFTER `dept_name`',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_med_group' AND COLUMN_NAME = 'ward_name') = 0,
  'ALTER TABLE `sys_med_group` ADD COLUMN `ward_name` varchar(64) NOT NULL DEFAULT '''' COMMENT ''病区名称（快照）'' AFTER `ward_id`',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_med_group' AND COLUMN_NAME = 'leader_name') = 0,
  'ALTER TABLE `sys_med_group` ADD COLUMN `leader_name` varchar(50) NOT NULL DEFAULT '''' COMMENT ''主诊医师姓名（快照）'' AFTER `leader_id`',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_med_group' AND COLUMN_NAME = 'del_flag') = 0,
  'ALTER TABLE `sys_med_group` ADD COLUMN `del_flag` tinyint NOT NULL DEFAULT 0 COMMENT ''删除标志（0-正常 1-删除）'' AFTER `update_by_id`',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

-- ----------------------------
-- sys_med_group_bed  医疗组包干床位
-- ----------------------------
CREATE TABLE IF NOT EXISTS `sys_med_group_bed` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `group_id` bigint NOT NULL COMMENT '医疗组ID（sys_med_group.id）',
  `ward_id` bigint NOT NULL COMMENT '病区ID',
  `bed_id` bigint NOT NULL COMMENT '床位ID',
  `bed_no` varchar(16) NOT NULL COMMENT '床位号（快照）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-生效 0-停用）',
  `effective_time` datetime COMMENT '生效时间',
  `expire_time` datetime COMMENT '失效时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_med_group_bed` (`ward_id`,`bed_id`),
  KEY `idx_mgb_group` (`group_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='医疗组包干床位（一张床同一时刻只归一个医疗组）';

-- ----------------------------
-- sys_ward_nurse_bed  责任护士包干床位
-- ----------------------------
CREATE TABLE IF NOT EXISTS `sys_ward_nurse_bed` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `ward_id` bigint NOT NULL COMMENT '病区ID',
  `bed_id` bigint NOT NULL COMMENT '床位ID',
  `bed_no` varchar(16) NOT NULL COMMENT '床位号（快照）',
  `nurse_id` bigint NOT NULL COMMENT '责任护士ID（员工ID）',
  `nurse_name` varchar(50) NOT NULL COMMENT '责任护士姓名（快照）',
  `shift` tinyint NOT NULL DEFAULT '0' COMMENT '班次（0-不限 1-白班 2-夜班）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-生效 0-停用）',
  `effective_time` datetime COMMENT '生效时间',
  `expire_time` datetime COMMENT '失效时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `remark` varchar(500) COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_nurse_bed_shift` (`ward_id`,`bed_id`,`shift`),
  KEY `idx_wnb_nurse` (`nurse_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='责任护士包干床位（按床位分片到人，可按班次分套）';

-- ----------------------------
-- 菜单：床位管理(317)下新增「医护包床」
-- id 取本文件专属段 49200000000000001xx，与同期文件错开；三道键判重（id / menu_key / permission）
-- ----------------------------
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 4920000000000000101, '医护包床', 317, 6, 2, '/bed-center-team', 'bedcenter/BedTeamConfigView', 'ipd.bedTeam', 'UserFilled', 'ipd:bedTeam:list', 0, 1, 1, 1, 1, 'sql492', NOW(), 'sql492', NOW(), 0, '病区维护床位→医疗组/责任护士的包干规则，分床与换床据此自动带出管床医师与责任护士', 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 4920000000000000101 OR `menu_key` = 'ipd.bedTeam' OR `permission` = 'ipd:bedTeam:list');

INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 4920000000000000102, '医护包床-维护', 4920000000000000101, 1, 3, '', '', 'ipd.bedTeam:edit', '', 'ipd:bedTeam:edit', 0, 1, 1, 1, 1, 'sql492', NOW(), 'sql492', NOW(), 0, '医疗组与包床规则的增删改（护士长/科主任维护）', 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 4920000000000000102 OR `menu_key` = 'ipd.bedTeam:edit' OR `permission` = 'ipd:bedTeam:edit');

-- 已授「床位管理」的角色自动获本页全部按钮码（接线当下行为中性，开关仍在角色管理→菜单权限）
SET @rm_base := (SELECT IFNULL(MAX(id), 0) FROM `sys_role_menu`);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT @rm_base + ROW_NUMBER() OVER (ORDER BY rm.role_id, m.id), rm.role_id, m.id, 'sql492', NOW(), 'sql492', NOW(), 0, 0
FROM `sys_role_menu` rm
JOIN `sys_menu` m ON m.id IN (4920000000000000101, 4920000000000000102)
WHERE rm.menu_id = 317
  AND NOT EXISTS (
    SELECT 1 FROM `sys_role_menu` x WHERE x.role_id = rm.role_id AND x.menu_id = m.id
  );

-- 补授系统管理员（role_id=1）：该角色 317 授权早于本文件执行，上面的自动授权没覆盖到
SET @rm_base := (SELECT IFNULL(MAX(id), 0) FROM `sys_role_menu`);
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT @rm_base + ROW_NUMBER() OVER (ORDER BY m.id), 1, m.id, 'sql492fix', NOW(), 'sql492fix', NOW(), 0, 0
FROM `sys_menu` m
WHERE m.id IN (4920000000000000101, 4920000000000000102)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` x WHERE x.role_id = 1 AND x.menu_id = m.id);

-- 回查（人工执行后核对两行是否落库、绑了几个角色）
-- SELECT id, menu_name, parent_id, menu_type, permission, is_visible FROM sys_menu WHERE id IN (4920000000000000101, 4920000000000000102);
-- SELECT role_id, menu_id FROM sys_role_menu WHERE menu_id IN (4920000000000000101, 4920000000000000102);
-- 清权限缓存（TTL 10 分钟）：redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del