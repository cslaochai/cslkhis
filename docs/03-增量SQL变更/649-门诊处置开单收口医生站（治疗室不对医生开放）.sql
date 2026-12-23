-- =============================================================
-- 649 门诊处置开单收口到医生站：治疗室页面不再对医生开放
--
-- 背景：医生用「门诊治疗室」页面（菜单 206）能看到「今日治疗执行与计费」「登记处置单」，
--       这是治疗室护士的工作台。医生只需要在门诊医生站开处置（开单即生成待缴费账单），
--       并回看自己开的处置做到第几次。执行、打卡、改期、计费核销归门诊治疗室护士。
--
-- 改动：
--   1) 新增隐藏按钮码 opd:treatmentApply:add（挂医生工作站 203 下），作为医生站
--      「开处置」与「我开的处置」的入口码，授 1 系统管理员 / 2 医生 / 27 科主任。
--   2) 撤 2 医生、27 科主任的菜单 206（门诊治疗室），医生不再进治疗室页面。
--      治疗室保留：1 系统管理员 / 47 门诊治疗室护士。
--   3) 撤 2 医生、8 急诊医生、27 科主任的按钮码 2012（opd:treatmentStation:add，治疗室代录），
--      医生改持新码；急诊医生无治疗室页面（206 从未授），该授权本是无效挂账。
--      治疗室代录保留：1 系统管理员 / 47 门诊治疗室护士。
--
-- 不变：治疗室页面 206 的名单/详情/打卡/改期/补记账按钮（2013/2014 及 exec* 系列）不动；
--       后端 /emr/treatment/applyUpsert 同时接受新旧两码，治疗室代录不受影响。
-- =============================================================
SET NAMES utf8mb4;
START TRANSACTION;

-- 1) 新隐藏按钮码：医生站开处置
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`,
                        `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`,
                        `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
                        `create_by_id`, `update_by_id`)
VALUES (9210000000000076003, '医生工作站-开处置', 203, 4, 3, NULL, NULL,
        'opd.treatmentApply:add', NULL, 'opd:treatmentApply:add', 0, 1, 1, 0,
        1, 'sql649', NOW(), 'sql649', NOW(), 0, '门诊医生站开处置/我开的处置；不含治疗室执行与计费',
        1, 1)
ON DUPLICATE KEY UPDATE `menu_name` = VALUES(`menu_name`), `permission` = VALUES(`permission`),
                        `is_visible` = 0, `status` = 1, `del_flag` = 0, `update_by` = 'sql649', `update_time` = NOW();

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`,
                             `create_by_id`, `update_by_id`)
VALUES (9210000000000076011, 1, 9210000000000076003, 'sql649', NOW(), 'sql649', NOW(), 1, 1),
       (9210000000000076012, 2, 9210000000000076003, 'sql649', NOW(), 'sql649', NOW(), 1, 1),
       (9210000000000076013, 27, 9210000000000076003, 'sql649', NOW(), 'sql649', NOW(), 1, 1)
ON DUPLICATE KEY UPDATE `update_by` = 'sql649', `update_time` = NOW();

-- 2) 医生、科主任退出门诊治疗室页面
DELETE FROM `sys_role_menu` WHERE `menu_id` = 206 AND `role_id` IN (2, 27);

-- 3) 撤治疗室代录码（医生改持 opd:treatmentApply:add）
DELETE FROM `sys_role_menu` WHERE `menu_id` = 2012 AND `role_id` IN (2, 8, 27);

COMMIT;
