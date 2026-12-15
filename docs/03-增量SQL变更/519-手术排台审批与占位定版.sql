-- ============================================================================
-- 519-手术排台审批与占位定版（手术管理）
-- 现状问题：排台一个动作同时做了三件事——抢手术间、派麻醉、对外承诺，谁批的没人回答；
--           而真实医院里「排台」与「审核」是上下游两道闸：审批决定能不能做，定版决定做在哪儿。
-- 本次变更：
--   ① biz_operation_apply 增加审批列（approval_*）与排台阶段列（schedule_stage/occupy_* /confirm_*）；
--   ② 新建审批留痕表 biz_operation_approval（一次审批动作一行，驳回也留痕）；
--   ③ 历史单迁移：存量一律「已审 + 已定版」，另挑 6 条待排期单回到待审批做活数据；
--   ④ 两个按钮权限：ipd:surgery:approve（科主任 27 / 医务科 26）、ipd:surgery:confirm（手术室护士 32 / 护士长 10）。
-- 幂等：菜单三道键判重（id / permission / menu_key），授权按 (role_id, menu_id) 判重。
-- 执行后需清缓存：his:perm:role:* 与 his:user:identity:*（TTL 10 分钟）或重新登录。
-- ============================================================================
SET NAMES utf8mb4;

-- ----------------------------
-- 1. 主单增加审批与排台阶段列
-- ----------------------------
ALTER TABLE `biz_operation_apply`
  ADD COLUMN `approval_status` tinyint NOT NULL DEFAULT '0' COMMENT '审批状态（0-待审批 1-科主任已通过 2-医务科已通过 3-已驳回）' AFTER `schedule_remark`,
  ADD COLUMN `approval_level` tinyint COMMENT '审批层级（1-科主任 2-医务科）' AFTER `approval_status`,
  ADD COLUMN `approver_id` bigint COMMENT '最后审批人ID（员工ID）' AFTER `approval_level`,
  ADD COLUMN `approver_name` varchar(64) COMMENT '最后审批人姓名（快照）' AFTER `approver_id`,
  ADD COLUMN `approval_time` datetime COMMENT '最后审批时间' AFTER `approver_name`,
  ADD COLUMN `approval_opinion` varchar(500) COMMENT '审批意见（驳回必填）' AFTER `approval_time`,
  ADD COLUMN `schedule_stage` tinyint NOT NULL DEFAULT '0' COMMENT '排台阶段（0-未排台 1-已占位 2-已定版）' AFTER `approval_opinion`,
  ADD COLUMN `occupy_expire_time` datetime COMMENT '占位过期时间（超时自动释放手术间与时段）' AFTER `schedule_stage`,
  ADD COLUMN `confirm_doctor_id` bigint COMMENT '定版人ID（员工ID）' AFTER `occupy_expire_time`,
  ADD COLUMN `confirm_doctor_name` varchar(64) COMMENT '定版人姓名（快照）' AFTER `confirm_doctor_id`,
  ADD COLUMN `confirm_time` datetime COMMENT '定版时间' AFTER `confirm_doctor_name`,
  ADD KEY `idx_op_schedule_stage` (`schedule_stage`, `occupy_expire_time`),
  ADD KEY `idx_op_approval` (`approval_status`);

-- ----------------------------
-- 2. 审批留痕
-- ----------------------------
CREATE TABLE IF NOT EXISTS `biz_operation_approval` (
  `id` bigint NOT NULL COMMENT '主键ID（雪花）',
  `apply_id` bigint NOT NULL COMMENT '手术申请ID',
  `apply_no` varchar(32) COMMENT '手术申请单号（快照）',
  `approval_level` tinyint NOT NULL COMMENT '审批层级（1-科主任 2-医务科）',
  `approve_result` tinyint NOT NULL COMMENT '审批结果（1-通过 2-驳回）',
  `opinion` varchar(500) COMMENT '审批意见',
  `approver_id` bigint COMMENT '审批人ID（员工ID）',
  `approver_name` varchar(64) COMMENT '审批人姓名（快照）',
  `approve_time` datetime COMMENT '审批时间',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_op_approval_apply` (`apply_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='手术申请审批留痕';

-- ----------------------------
-- 3. 历史数据迁移
-- ----------------------------
UPDATE `biz_operation_apply`
   SET `approval_status` = 2,
       `approval_level` = 2
 WHERE `del_flag` = 0
   AND `approval_status` = 0;

UPDATE `biz_operation_apply`
   SET `schedule_stage` = 2
 WHERE `del_flag` = 0
   AND `operation_status` IN (1, 2, 3)
   AND `schedule_stage` = 0;

-- 待审批样例：挑 6 条「待排期 + 非急诊」的单回到待审批，让审批入口有活数据
UPDATE `biz_operation_apply`
   SET `approval_status` = 0,
       `approval_level` = 1,
       `approver_id` = NULL,
       `approver_name` = NULL,
       `approval_time` = NULL,
       `approval_opinion` = NULL
 WHERE `del_flag` = 0
   AND `operation_status` = 0
   AND `is_emergency` = 0
 ORDER BY `apply_time` DESC
 LIMIT 6;

-- ----------------------------
-- 4. 按钮权限：审批 / 定版
-- ----------------------------
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000101, '手术审批', 306, 1, 3, NULL, NULL, 'ipd.surgery.approve', NULL, 'ipd:surgery:approve', 0, 0, 1, 1, 1, 'sql519', now(), 'sql519', now(), 0, '排台前置审批：科主任审本科一~三级，医务科审四级与例外', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 8930000000000000101)
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'ipd:surgery:approve')
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_key` = 'ipd.surgery.approve');

INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000102, '排台定版', 306, 2, 3, NULL, NULL, 'ipd.surgery.confirm', NULL, 'ipd:surgery:confirm', 0, 0, 1, 1, 1, 'sql519', now(), 'sql519', now(), 0, '手术室护士长/调度定版对外承诺', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 8930000000000000102)
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'ipd:surgery:confirm')
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_key` = 'ipd.surgery.confirm');

-- 授权：审批给科主任(27)/医务科(26)；定版给手术室护士(32)/护士长(10)
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000301, 27, 8930000000000000101, 'sql519', now(), 'sql519', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 27 AND `menu_id` = 8930000000000000101);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000302, 26, 8930000000000000101, 'sql519', now(), 'sql519', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 26 AND `menu_id` = 8930000000000000101);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000303, 32, 8930000000000000102, 'sql519', now(), 'sql519', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 32 AND `menu_id` = 8930000000000000102);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000304, 10, 8930000000000000102, 'sql519', now(), 'sql519', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 10 AND `menu_id` = 8930000000000000102);

-- 先补页面访问：审批人与定版人都必须能打开「手术排期」(306 / ipd:surgery:list) 才谈得上审批，
-- 现状 26/27/10 三个角色都没这张页面（护士长 10 也没有）
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000305, 26, 306, 'sql519', now(), 'sql519', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 26 AND `menu_id` = 306);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000306, 27, 306, 'sql519', now(), 'sql519', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 27 AND `menu_id` = 306);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000307, 10, 306, 'sql519', now(), 'sql519', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 10 AND `menu_id` = 306);

-- 回查：
-- SELECT id, menu_name, permission FROM sys_menu WHERE id IN (8930000000000000101, 8930000000000000102);
-- SELECT role_id, menu_id FROM sys_role_menu WHERE menu_id IN (8930000000000000101, 8930000000000000102);
