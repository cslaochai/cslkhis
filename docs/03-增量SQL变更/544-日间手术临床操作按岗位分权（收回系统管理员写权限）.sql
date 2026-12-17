-- 544 日间手术临床操作按岗位分权（收回系统管理员写权限）
--
-- 背景：日间手术此前只有两个粗粒度按钮码 ipd:daySurgery:add（目录维护+预约登记+编辑+删除）、
--       ipd:daySurgery:edit（评估/安排/完成/离院/转住院/随访/取消），且同时授给系统管理员(10012)。
--       管理员点整套临床闭环不合规，仿真造数也因此全挂 admin 名下（医生/护士看不到入口）。
-- 本脚本：
--   1. 按岗位拆细按钮码（一个动作一枚码，前后端同步收口）：
--      evaluate(医生/科主任/麻醉医师)、arrange(医生/科主任/麻醉医师/手术室护士)、
--      finish(医生/科主任/手术室护士)、discharge(医生/护士/护士长/科主任)、
--      transfer/cancel(医生/科主任)、follow(护士/护士长/科主任)、
--      itemEdit(仅医务科管理员维护准入目录)。
--   2. 收回系统管理员(10012) 的 2175/2176 写权限，仅保留 316/2928 只读；
--      收回医务科管理员(10036) 的预约登记与临床操作写权限（只留目录维护 itemEdit）。
--   3. 医生(10013)/护士(10014)/护士长(10021)/麻醉医师(10041)/手术室护士(10042) 开放日间手术页面（只读进入），
--      医生/护士长/科主任补预约登记(add)。
--   4. 停用旧粗码 2176(ipd:daySurgery:edit)；2175 更名「日间手术-预约登记/修改/删除」。
--
-- 幂等：role_menu 先删后插（sys_role_menu 无 del_flag，物理删）；菜单行 INSERT IGNORE + UPDATE。
-- 跑完回查并清权限缓存（his:perm:role:*）。
-- ----------------------------
SET NAMES utf8mb4;

START TRANSACTION;

-- ① 菜单：2175 更名，2176 停用，新增 8 枚按钮码
UPDATE `sys_menu`
SET `menu_name` = '日间手术-预约登记/修改/删除', `update_by` = 'sql544', `update_time` = NOW()
WHERE `id` = 2175;

UPDATE `sys_menu`
SET `status` = 0, `remark` = '已按岗位拆分为 evaluate/arrange/finish/discharge/transfer/follow/cancel（sql544），不再授权',
    `update_by` = 'sql544', `update_time` = NOW()
WHERE `id` = 2176;

INSERT IGNORE INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
VALUES
(8930000000000000301, '日间手术-术前评估', 316, 3, 3, NULL, NULL, 'ipd.daySurgery.evaluate', NULL, 'ipd:daySurgery:evaluate', 0, 1, 1, 0, 1, 'admin', NOW(), 'sql544', NOW(), 0, NULL, 1, 1),
(8930000000000000302, '日间手术-安排手术', 316, 4, 3, NULL, NULL, 'ipd.daySurgery.arrange', NULL, 'ipd:daySurgery:arrange', 0, 1, 1, 0, 1, 'admin', NOW(), 'sql544', NOW(), 0, NULL, 1, 1),
(8930000000000000303, '日间手术-完成手术', 316, 5, 3, NULL, NULL, 'ipd.daySurgery.finish', NULL, 'ipd:daySurgery:finish', 0, 1, 1, 0, 1, 'admin', NOW(), 'sql544', NOW(), 0, NULL, 1, 1),
(8930000000000000304, '日间手术-离院登记', 316, 6, 3, NULL, NULL, 'ipd.daySurgery.discharge', NULL, 'ipd:daySurgery:discharge', 0, 1, 1, 0, 1, 'admin', NOW(), 'sql544', NOW(), 0, NULL, 1, 1),
(8930000000000000305, '日间手术-转住院', 316, 7, 3, NULL, NULL, 'ipd.daySurgery.transfer', NULL, 'ipd:daySurgery:transfer', 0, 1, 1, 0, 1, 'admin', NOW(), 'sql544', NOW(), 0, NULL, 1, 1),
(8930000000000000306, '日间手术-随访登记', 316, 8, 3, NULL, NULL, 'ipd.daySurgery.follow', NULL, 'ipd:daySurgery:follow', 0, 1, 1, 0, 1, 'admin', NOW(), 'sql544', NOW(), 0, NULL, 1, 1),
(8930000000000000307, '日间手术-取消登记', 316, 9, 3, NULL, NULL, 'ipd.daySurgery.cancel', NULL, 'ipd:daySurgery:cancel', 0, 1, 1, 0, 1, 'admin', NOW(), 'sql544', NOW(), 0, NULL, 1, 1),
(8930000000000000308, '日间手术准入目录-维护', 2928, 1, 3, NULL, NULL, 'ipd.daySurgeryItem.edit', NULL, 'ipd:daySurgery:itemEdit', 0, 1, 1, 0, 1, 'admin', NOW(), 'sql544', NOW(), 0, NULL, 1, 1);

-- ② 收回旧授权并按岗位重授
DELETE FROM `sys_role_menu` WHERE `menu_id` IN (2175, 2176);

-- 页面只读入口：日间手术 316（管理员只读；临床岗位按科室数据范围看）
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
VALUES
(9220000000000544001, 2, 316, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544002, 3, 316, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544003, 10, 316, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544004, 31, 316, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544005, 32, 316, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
-- 准入目录 2928：临床岗位只读（写权限归 itemEdit）
(9220000000000544006, 2, 2928, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544007, 3, 2928, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544008, 10, 2928, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544009, 27, 2928, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
-- 2175 预约登记/修改/删除：医生、科主任
(9220000000000544010, 2, 2175, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544011, 27, 2175, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
-- 301 术前评估：医生、科主任、麻醉医师
(9220000000000544012, 2, 8930000000000000301, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544013, 27, 8930000000000000301, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544014, 31, 8930000000000000301, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
-- 302 安排手术：医生、科主任、麻醉医师、手术室护士
(9220000000000544015, 2, 8930000000000000302, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544016, 27, 8930000000000000302, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544017, 31, 8930000000000000302, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544018, 32, 8930000000000000302, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
-- 303 完成手术：医生、科主任、手术室护士
(9220000000000544019, 2, 8930000000000000303, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544020, 27, 8930000000000000303, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544021, 32, 8930000000000000303, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
-- 304 离院登记：医生、护士、护士长、科主任
(9220000000000544022, 2, 8930000000000000304, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544023, 3, 8930000000000000304, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544024, 10, 8930000000000000304, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544025, 27, 8930000000000000304, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
-- 305 转住院：医生、科主任
(9220000000000544026, 2, 8930000000000000305, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544027, 27, 8930000000000000305, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
-- 306 随访登记：护士、护士长、科主任
(9220000000000544028, 3, 8930000000000000306, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544029, 10, 8930000000000000306, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544030, 27, 8930000000000000306, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
-- 307 取消登记：医生、科主任
(9220000000000544031, 2, 8930000000000000307, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
(9220000000000544032, 27, 8930000000000000307, 'sql544', NOW(), 'sql544', NOW(), 0, 0),
-- 308 准入目录维护：仅医务科管理员
(9220000000000544033, 26, 8930000000000000308, 'sql544', NOW(), 'sql544', NOW(), 0, 0);

COMMIT;

-- 回查 1：日间手术域授权矩阵（预期系统管理员只剩 316/2928）
SELECT r.role_code, r.role_name, m.id AS menu_id, m.menu_name, m.permission
FROM sys_role_menu rm
         JOIN sys_role r ON r.id = rm.role_id
         JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id IN (316, 2928, 2175, 2176)
   OR m.permission LIKE 'ipd:daySurgery:%'
ORDER BY r.role_code, m.id;

-- 回查 2：系统管理员在该域的写码（预期空）
SELECT m.id, m.menu_name, m.permission
FROM sys_role_menu rm
         JOIN sys_role r ON r.id = rm.role_id
         JOIN sys_menu m ON m.id = rm.menu_id
WHERE r.role_code = '10012'
  AND m.permission LIKE 'ipd:daySurgery:%'
  AND m.permission <> 'ipd:daySurgery:list'
ORDER BY m.id;