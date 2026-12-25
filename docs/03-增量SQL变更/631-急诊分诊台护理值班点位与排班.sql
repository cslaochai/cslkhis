-- =====================================================================
-- 631-急诊分诊台护理值班点位与排班
--
-- 背景
--   急诊科原有 18 个值班点位全是医生（DOC_19580048/19580049/19580051_DAY|NIGHT_L1/L2/L3），
--   没有「分诊台」护理点位；急诊 59 条护理排班全部挂在六个病区单元（biz_schedule.org_type=2），
--   科室单元（org_type=1）只有医生 32 条。
--   而 EmergencyServiceImpl#onDutyStaffSchedules 只认科室单元（org_type=1），
--   于是「当班护理」永远查空 —— 复评/候诊催办只能退「当日总值班」或兜底配置。
--   （该查询口径不要改成「按 dept_id 跨单元捞护理」：那会把 20 多名住院病区护士
--     全部算成当班分诊护理，复评催办当场变群发。缺的是分诊台这条排班单元，不是查询口径。）
--
-- 本批做什么
--   1) biz_shift     新增 2 个护理班次：急诊分诊白班 08:00-18:00、急诊分诊夜班 18:00-08:00
--   2) biz_duty_post 新增 2 个科室级护理点位：NUR_19580048_TRIAGE_DAY / NUR_19580048_TRIAGE_NIGHT
--   3) biz_schedule  给现有 role_code=10054「急诊分诊护士」三人排出 2026-12-24 ~ 12-31 分诊台班
--                    张露(E501001/897001398) 郑倩洁(E500001/897001397) 杨静萍(E505001/897001402)
--                    3 人 2 班轮转，夜班后次日必休
--   4) 这三人同期与分诊班冲突的病区排班置 5-停班：分诊护士专职在分诊台，
--      不能同一人同一天既排病区又排分诊台。原行快照进 biz_schedule_triage_bak_20261225，可回滚。
--      只停「与分诊班同日」的那 10 行，不动其余病区班（她们其余日期的病区排班原样保留）。
--
-- 幂等
--   全部 INSERT IGNORE；停班只作用快照表已登记且仍为 1-上班 的行，重放不会误停新行。
--
-- 回滚
--   UPDATE biz_schedule s JOIN biz_schedule_triage_bak_20261225 b ON b.schedule_id = s.id
--     SET s.duty_status = b.duty_status, s.remark = NULL;
--   DELETE FROM biz_schedule WHERE shift_id IN (890000000000000016, 890000000000000017);
--   DELETE FROM biz_duty_post WHERE post_code IN ('NUR_19580048_TRIAGE_DAY','NUR_19580048_TRIAGE_NIGHT');
--   DELETE FROM biz_shift WHERE id IN (890000000000000016, 890000000000000017);
-- =====================================================================

-- 1. 停班快照表
CREATE TABLE IF NOT EXISTS `biz_schedule_triage_bak_20261225` (
  `schedule_id`     bigint       NOT NULL COMMENT '排班行ID',
  `employee_id`     bigint       NOT NULL COMMENT '员工ID',
  `employee_name`   varchar(50)  NOT NULL DEFAULT '' COMMENT '姓名（快照）',
  `schedule_date`   date         NOT NULL COMMENT '排班日期',
  `org_type`        tinyint      NOT NULL COMMENT '排班单元类型',
  `org_id`          bigint       NOT NULL COMMENT '排班单元ID',
  `org_name`        varchar(128) NOT NULL DEFAULT '' COMMENT '排班单元名称（快照）',
  `shift_id`        bigint       NOT NULL COMMENT '标准班次ID',
  `start_time`      varchar(5)   DEFAULT NULL COMMENT '开始时间',
  `end_time`        varchar(5)   DEFAULT NULL COMMENT '结束时间',
  `duty_status`     tinyint      NOT NULL COMMENT '原出勤状态',
  `publish_status`  tinyint      NOT NULL COMMENT '原发布态',
  `schedule_remark` varchar(500) DEFAULT NULL COMMENT '原备注',
  PRIMARY KEY (`schedule_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='631 停班快照：急诊分诊护士病区排班';

-- 2. 快照与分诊班同日冲突的病区排班行（10 行）
INSERT IGNORE INTO `biz_schedule_triage_bak_20261225`
  (`schedule_id`, `employee_id`, `employee_name`, `schedule_date`, `org_type`, `org_id`,
   `org_name`, `shift_id`, `start_time`, `end_time`, `duty_status`, `publish_status`, `schedule_remark`)
SELECT s.`id`, s.`employee_id`, s.`employee_name`, s.`schedule_date`, s.`org_type`, s.`org_id`,
       s.`org_name`, s.`shift_id`, s.`start_time`, s.`end_time`, s.`duty_status`, s.`publish_status`, s.`remark`
FROM `biz_schedule` s
WHERE s.`duty_status` = 1
  AND (s.`employee_id`, s.`schedule_date`, s.`shift_id`) IN (
        (897001398, '2026-12-24', 890000000000000014),  -- 张露   护理前夜班 16:00-23:00
        (897001402, '2026-12-25', 890000000000000011),  -- 杨静萍 护理白班   08:00-16:00
        (897001402, '2026-12-25', 890000000000000014),  -- 杨静萍 护理前夜班 16:00-23:00
        (897001397, '2026-12-25', 890000000000000012),  -- 郑倩洁 护理主班   08:00-17:30
        (897001398, '2026-12-26', 890000000000000015),  -- 张露   护理后夜班 00:00-08:00（接白班无休息）
        (897001398, '2026-12-27', 890000000000000012),  -- 张露   护理主班   08:00-17:30
        (897001397, '2026-12-28', 890000000000000012),  -- 郑倩洁 护理主班   08:00-17:30
        (897001402, '2026-12-29', 890000000000000014),  -- 杨静萍 护理前夜班 16:00-23:00
        (897001398, '2026-12-30', 890000000000000015),  -- 张露   护理后夜班 00:00-08:00
        (897001402, '2026-12-31', 890000000000000013)   -- 杨静萍 护理帮班   11:00-19:00
      );

-- 3. 冲突行置 5-停班
UPDATE `biz_schedule` s
JOIN `biz_schedule_triage_bak_20261225` b ON b.`schedule_id` = s.`id`
SET s.`duty_status` = 5,
    s.`remark`      = '转急诊分诊台值班（631）',
    s.`update_by`   = 'admin',
    s.`update_by_id`= 1,
    s.`update_time` = now()
WHERE s.`duty_status` = 1;

-- 4. 分诊台护理班次（dept_id=19580048 → 只在急诊科排班下拉里出现）
INSERT IGNORE INTO `biz_shift`
  (`id`, `shift_code`, `shift_name`, `start_time`, `end_time`, `cross_day`, `is_night`,
   `need_rest_hours`, `late_grace_minutes`, `duration_minutes`, `dept_id`, `schedule_type`,
   `use_scope`, `apply_staff_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
   `del_flag`, `remark`, `create_by_id`, `update_by_id`, `short_name`, `color`,
   `count_work_hours`, `count_night_allowance`)
VALUES
  (890000000000000016, 'TD', '急诊分诊白班', '08:00', '18:00', 0, 0, 12.0, 15, 600, 19580048, 3,
   2, 2, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台护理岗白班（08:00-18:00）', 1, 1,
   '分诊白', '#409EFF', 1, 0),
  (890000000000000017, 'TN', '急诊分诊夜班', '18:00', '08:00', 1, 1, 16.0, 15, 840, 19580048, 4,
   2, 2, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台护理岗夜班（18:00-08:00，跨零点）', 1, 1,
   '分诊夜', '#606266', 1, 1);

-- 5. 分诊台护理值班点位（科室级，坐班，应到岗位类别=2-护理）
INSERT IGNORE INTO `biz_duty_post`
  (`id`, `post_code`, `post_name`, `duty_scope`, `org_type`, `org_id`, `role_type`, `duty_level`,
   `attend_mode`, `shift_id`, `required_staff_type`, `phone`, `sort_no`, `status`,
   `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
   `create_by_id`, `update_by_id`, `duty_type_id`)
VALUES
  (89676001958004611, 'NUR_19580048_TRIAGE_DAY', '急诊分诊台-白班', 2, 1, 19580048, 1, 0,
   1, 890000000000000016, 2, NULL, 9, 1, 'admin', now(), 'admin', now(), 0,
   '急诊分诊台护理岗（08:00-18:00）', 1, 1, NULL),
  (89676001958004621, 'NUR_19580048_TRIAGE_NIGHT', '急诊分诊台-夜班', 2, 1, 19580048, 1, 0,
   1, 890000000000000017, 2, NULL, 10, 1, 'admin', now(), 'admin', now(), 0,
   '急诊分诊台护理岗（18:00-08:00）', 1, 1, NULL);

-- 6. 分诊台排班：2026-12-24 ~ 12-31，3 人 2 班轮转（夜班后次日必休）
--    白班 08:00-18:00 / 夜班 18:00-08:00；org_type=1、org_id=19580048 即科室单元，
--    正是 EmergencyServiceImpl#onDutyStaffSchedules(orgType=1) 能查到的那一层。
INSERT IGNORE INTO `biz_schedule`
  (`id`, `schedule_date`, `week_day`, `org_type`, `org_id`, `org_name`, `dept_id`, `dept_name`,
   `employee_id`, `emp_code`, `employee_name`, `employee_post_id`, `staff_type`, `shift_id`,
   `start_time`, `end_time`, `duty_status`, `publish_status`, `attend_mode`, `clinic_flag`,
   `work_minutes`, `schedule_source`, `create_by`, `create_time`, `update_by`, `update_time`,
   `del_flag`, `remark`, `create_by_id`, `update_by_id`)
VALUES
  -- 12-24 周四
  (89677001958004601, '2026-12-24', 4, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001397, 'E500001', '郑倩洁', 897002397, 2, 890000000000000016,
   '08:00', '18:00', 1, 2, 1, 0, 600, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台白班', 1, 1),
  (89677001958004602, '2026-12-24', 4, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001398, 'E501001', '张露', 897002398, 2, 890000000000000017,
   '18:00', '08:00', 1, 2, 1, 0, 840, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台夜班', 1, 1),
  -- 12-25 周五
  (89677001958004603, '2026-12-25', 5, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001402, 'E505001', '杨静萍', 897002402, 2, 890000000000000016,
   '08:00', '18:00', 1, 2, 1, 0, 600, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台白班', 1, 1),
  (89677001958004604, '2026-12-25', 5, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001397, 'E500001', '郑倩洁', 897002397, 2, 890000000000000017,
   '18:00', '08:00', 1, 2, 1, 0, 840, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台夜班', 1, 1),
  -- 12-26 周六
  (89677001958004605, '2026-12-26', 6, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001398, 'E501001', '张露', 897002398, 2, 890000000000000016,
   '08:00', '18:00', 1, 2, 1, 0, 600, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台白班', 1, 1),
  (89677001958004606, '2026-12-26', 6, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001402, 'E505001', '杨静萍', 897002402, 2, 890000000000000017,
   '18:00', '08:00', 1, 2, 1, 0, 840, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台夜班', 1, 1),
  -- 12-27 周日
  (89677001958004607, '2026-12-27', 7, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001397, 'E500001', '郑倩洁', 897002397, 2, 890000000000000016,
   '08:00', '18:00', 1, 2, 1, 0, 600, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台白班', 1, 1),
  (89677001958004608, '2026-12-27', 7, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001398, 'E501001', '张露', 897002398, 2, 890000000000000017,
   '18:00', '08:00', 1, 2, 1, 0, 840, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台夜班', 1, 1),
  -- 12-28 周一
  (89677001958004609, '2026-12-28', 1, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001402, 'E505001', '杨静萍', 897002402, 2, 890000000000000016,
   '08:00', '18:00', 1, 2, 1, 0, 600, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台白班', 1, 1),
  (89677001958004610, '2026-12-28', 1, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001397, 'E500001', '郑倩洁', 897002397, 2, 890000000000000017,
   '18:00', '08:00', 1, 2, 1, 0, 840, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台夜班', 1, 1),
  -- 12-29 周二
  (89677001958004611, '2026-12-29', 2, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001398, 'E501001', '张露', 897002398, 2, 890000000000000016,
   '08:00', '18:00', 1, 2, 1, 0, 600, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台白班', 1, 1),
  (89677001958004612, '2026-12-29', 2, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001402, 'E505001', '杨静萍', 897002402, 2, 890000000000000017,
   '18:00', '08:00', 1, 2, 1, 0, 840, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台夜班', 1, 1),
  -- 12-30 周三
  (89677001958004613, '2026-12-30', 3, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001397, 'E500001', '郑倩洁', 897002397, 2, 890000000000000016,
   '08:00', '18:00', 1, 2, 1, 0, 600, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台白班', 1, 1),
  (89677001958004614, '2026-12-30', 3, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001398, 'E501001', '张露', 897002398, 2, 890000000000000017,
   '18:00', '08:00', 1, 2, 1, 0, 840, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台夜班', 1, 1),
  -- 12-31 周四
  (89677001958004615, '2026-12-31', 4, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001402, 'E505001', '杨静萍', 897002402, 2, 890000000000000016,
   '08:00', '18:00', 1, 2, 1, 0, 600, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台白班', 1, 1),
  (89677001958004616, '2026-12-31', 4, 1, 19580048, '急诊医学科', 19580048, '急诊医学科',
   897001397, 'E500001', '郑倩洁', 897002397, 2, 890000000000000017,
   '18:00', '08:00', 1, 2, 1, 0, 840, 1, 'admin', now(), 'admin', now(), 0, '急诊分诊台夜班', 1, 1);
