-- ----------------------------
-- 636 急诊交班分双轨：班次交班（制度性，一班一张）与班内过户（事件性，随时可交）
--
-- 起因：台账只有一张表、一列「本班时段」，把「班次交接」和「责任过户」混在一起。
-- 实测 12-21 白班 6 张单跨度 1h51~4h03，没有节拍，读者以为系统按 3 小时交班；
-- 且 17:59 已下班的医生仍能补点交班（班次名留空），无人校验在岗。
-- 拆分后：
--   handover_type=0 班次交班 —— 科室级，一班一张，接班人须为下一班在岗医生；
--                              shift_handover_key 唯一键从库层兜住「一班只能交一次」。
--   handover_type=1 班内过户 —— 个人级，随时可交，接班人须此刻在岗。
--
-- 存量行一律置 1（班内过户）：它们都是随机时刻点出来的，没有一张是班次边界生成的，
-- 按真实语义回填比硬凑成班次交班更诚实；历史跨度不重算。
--
-- 唯一键放在生成列上而不是 (dept_id, shift_id, schedule_date, handover_type)：
-- 同一班次里同一个人的多张过户单是合法事实（董雪洁 12-21 白班交了 3 次），
-- 只有班次交班才该唯一；生成列在过户行取 NULL，NULL 不参与唯一判定。
-- 本表是只增不改的凭证表，不提供删除入口，故唯一键不必带 del_flag。
-- ----------------------------
ALTER TABLE `biz_emergency_handover`
    ADD COLUMN `handover_type` tinyint NOT NULL DEFAULT '1' COMMENT '交班类型（0-班次交班 1-班内过户）' AFTER `shift_name`,
    ADD COLUMN `shift_id` bigint DEFAULT NULL COMMENT '班次ID（按交出人排班取，查不到为空）' AFTER `handover_type`,
    ADD COLUMN `schedule_date` date DEFAULT NULL COMMENT '班次所属排班日期（跨零点班归起班日）' AFTER `shift_id`,
    ADD COLUMN `shift_handover_key` varchar(64) GENERATED ALWAYS AS (
        CASE
            WHEN `handover_type` = 0 AND `shift_id` IS NOT NULL AND `schedule_date` IS NOT NULL
                THEN CONCAT(`dept_id`, '-', `shift_id`, '-', `schedule_date`)
            END) STORED COMMENT '班次交班唯一键（科室-班次-排班日；过户行为 NULL 不参与判重）',
    ADD UNIQUE KEY `uk_shift_handover` (`shift_handover_key`),
    ADD KEY `idx_ho_shift` (`dept_id`, `shift_id`, `schedule_date`);

UPDATE `biz_emergency_handover` SET `handover_type` = 1 WHERE `del_flag` = 0;