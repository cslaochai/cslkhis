-- ============================================================
-- 528 病区房间（病室）与床位挂房间
-- 说明：原空间主数据只有「病区 → 床位」两级，床位号是 01/02 这种纯序号，
--       房间信息在数据里不存在，门牌/床尾卡无法按房间聚合。
--       本文件补第三级：sys_ward_room（病室），sys_bed 加 room_id。
--
-- 编号口径：
--   房间号 = '1' + 两位房间序号（101、102…，1 为占位楼层，实际楼层可在房间维护里改）
--   床位号 = 房间号 + '-' + 床序（101-1、101-2），系统新增床位时按此自动生成
-- 责任人口径：
--   门牌上的「责任医师 / 责任护士」不在房间上存值，由房间内在院患者的患者级管床关系
--   （biz_attending_relation / biz_charge_nurse_relation）汇总展示；
--   患者换床、医护轮转都不动房间，加床也不影响归属。
-- 迁移口径：
--   存量床位按病区内 bed_no 顺序、每 3 张切一间三人间（真实医院病房多为 3 人间）。
--   仅在 sys_ward_room 为空时执行，重复跑不会二次切分。
-- 删除口径：
--   sys_ward_room 唯一键 uk_ward_room_no(ward_id, room_no) 不含 del_flag，
--   sys_bed 唯一键 uk_bed_no(ward_id, bed_no) 同样不含 del_flag —— 两表删除一律物理删，
--   软删的行会继续占着房间号/床号键位。
-- ============================================================

-- ----------------------------
-- sys_ward_room  病室（病房）
-- ----------------------------
CREATE TABLE IF NOT EXISTS `sys_ward_room` (
  `id` bigint NOT NULL COMMENT '病室ID（雪花）',
  `ward_id` bigint NOT NULL COMMENT '病区ID（sys_ward.ward_id）',
  `dept_id` bigint NOT NULL COMMENT '科室ID',
  `room_no` varchar(16) NOT NULL COMMENT '房间号（病区内唯一）',
  `room_name` varchar(64) NOT NULL DEFAULT '' COMMENT '房间名称',
  `room_type` tinyint NOT NULL DEFAULT '3' COMMENT '房间类型（1-单人间 2-双人间 3-三人间 4-四人间及以上 5-隔离间）',
  `sort_no` int NOT NULL DEFAULT '0' COMMENT '排序号（病区内展示顺序）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-停用 1-启用）',
  `remark` varchar(500) COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ward_room_no` (`ward_id`,`room_no`),
  KEY `idx_room_ward_sort` (`ward_id`,`sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='病室（病区下的空间单元）';

-- ----------------------------
-- sys_bed 补列 room_id（幂等：列已存在则跳过）
-- ----------------------------
SET @ddl := IF((SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_bed' AND COLUMN_NAME = 'room_id') = 0,
  'ALTER TABLE `sys_bed` ADD COLUMN `room_id` bigint DEFAULT NULL COMMENT ''病室ID（sys_ward_room.id）'' AFTER `ward_id`',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

SET @ddl := IF((SELECT COUNT(*) FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_bed' AND INDEX_NAME = 'idx_bed_room') = 0,
  'ALTER TABLE `sys_bed` ADD KEY `idx_bed_room` (`room_id`)',
  'DO 0');
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

-- ----------------------------
-- 存量迁移：仅当病室表为空时，按每 3 床一间切分
-- ----------------------------
SET @need_cut := (SELECT IF(COUNT(*) = 0, 1, 0) FROM `sys_ward_room`);

INSERT INTO `sys_ward_room`
    (`id`, `ward_id`, `dept_id`, `room_no`, `room_name`, `room_type`, `sort_no`, `status`, `remark`,
     `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `create_by_id`, `update_by_id`)
SELECT 5281000000000000000 + DENSE_RANK() OVER (ORDER BY g.ward_id, g.room_seq) AS id,
       g.ward_id,
       g.dept_id,
       CONCAT('1', LPAD(g.room_seq, 2, '0')) AS room_no,
       '',
       IF(g.bed_cnt >= 4, 4, g.bed_cnt) AS room_type,
       g.room_seq,
       1,
       '528 迁移按每 3 床一间自动切分',
       'sql528', NOW(), 'sql528', NOW(), 0, 0, 0
FROM (
    SELECT t.ward_id, t.dept_id, t.room_seq, COUNT(1) AS bed_cnt
      FROM (
          SELECT ward_id, dept_id,
                 CEIL(ROW_NUMBER() OVER (PARTITION BY ward_id ORDER BY bed_no) / 3) AS room_seq
            FROM `sys_bed`
           WHERE del_flag = 0
      ) t
     GROUP BY t.ward_id, t.dept_id, t.room_seq
) g
WHERE @need_cut = 1;

-- 床位挂房间 + 床号重编（房间号-床序）
DROP TEMPORARY TABLE IF EXISTS `tmp_bed_room_528`;
CREATE TEMPORARY TABLE `tmp_bed_room_528` (
  `bed_id` bigint NOT NULL,
  `room_id` bigint NOT NULL,
  `new_bed_no` varchar(16) NOT NULL,
  PRIMARY KEY (`bed_id`)
);

INSERT INTO `tmp_bed_room_528` (`bed_id`, `room_id`, `new_bed_no`)
SELECT x.bed_id,
       5281000000000000000 + DENSE_RANK() OVER (ORDER BY x.ward_id, x.room_seq) AS room_id,
       CONCAT('1', LPAD(x.room_seq, 2, '0'), '-', ((x.rn - 1) % 3) + 1) AS new_bed_no
  FROM (
      SELECT bed_id, ward_id,
             ROW_NUMBER() OVER (PARTITION BY ward_id ORDER BY bed_no) AS rn,
             CEIL(ROW_NUMBER() OVER (PARTITION BY ward_id ORDER BY bed_no) / 3) AS room_seq
        FROM `sys_bed`
       WHERE del_flag = 0
  ) x
WHERE @need_cut = 1;

UPDATE `sys_bed` b
  JOIN `tmp_bed_room_528` t ON t.bed_id = b.bed_id
   SET b.room_id = t.room_id,
       b.bed_no = t.new_bed_no;

DROP TEMPORARY TABLE IF EXISTS `tmp_bed_room_528`;

-- ----------------------------
-- 菜单：床位管理(317) 下新增「病区房间」
-- id 取本文件专属段 52800000000000001xx；三道键判重（id / menu_key / permission）
-- ----------------------------
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5280000000000000101, '病区房间', 317, 7, 2, '/bed-rooms', 'bedcenter/WardRoomView', 'ipd.bedRoom', 'OfficeBuilding', 'ipd:bedRoom:list', 0, 1, 1, 1, 1, 'sql528', NOW(), 'sql528', NOW(), 0, '病区房间（病室）与房间内床位的维护，床位挂到房间下', 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 5280000000000000101 OR `menu_key` = 'ipd.bedRoom' OR `permission` = 'ipd:bedRoom:list');

INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5280000000000000102, '病区房间-维护', 5280000000000000101, 1, 3, '', '', 'ipd.bedRoom:edit', '', 'ipd:bedRoom:edit', 0, 1, 1, 1, 1, 'sql528', NOW(), 'sql528', NOW(), 0, '房间与床位的增删改（护士长/床位管理员维护）', 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 5280000000000000102 OR `menu_key` = 'ipd.bedRoom:edit' OR `permission` = 'ipd:bedRoom:edit');

-- 已授「床位管理」的角色自动获本页全部按钮码（接线当下行为中性，开关仍在角色管理→菜单权限）
SET @rm_base := (SELECT IFNULL(MAX(id), 0) FROM `sys_role_menu`);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT @rm_base + ROW_NUMBER() OVER (ORDER BY rm.role_id, m.id), rm.role_id, m.id, 'sql528', NOW(), 'sql528', NOW(), 0, 0
FROM `sys_role_menu` rm
JOIN `sys_menu` m ON m.id IN (5280000000000000101, 5280000000000000102)
WHERE rm.menu_id = 317
  AND NOT EXISTS (
    SELECT 1 FROM `sys_role_menu` x WHERE x.role_id = rm.role_id AND x.menu_id = m.id
  );

-- 回查（人工执行后核对）
-- SELECT COUNT(*) FROM sys_ward_room;                                   -- 期望 85 病区约 660 间
-- SELECT ward_id, COUNT(*) FROM sys_ward_room GROUP BY ward_id LIMIT 5;
-- SELECT room_id, bed_no FROM sys_bed WHERE del_flag = 0 ORDER BY bed_no LIMIT 10;
-- SELECT id, menu_name, permission FROM sys_menu WHERE id IN (5280000000000000101, 5280000000000000102);
-- 清权限缓存（TTL 10 分钟）：redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del
