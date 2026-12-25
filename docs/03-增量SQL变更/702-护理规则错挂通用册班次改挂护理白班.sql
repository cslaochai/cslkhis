-- 702 护理岗规则错挂通用册 106 窗口白班，改挂护理册 011 护理白班
--
-- 起因：106「窗口白班」use_scope=4（全院通用册）、apply_staff_type=null、schedule_type=3，
--       面向行政/窗口/医技非门诊非病区岗。护理岗( staff_type=2 )的周矩阵只返回 use_scope=2
--       护理册班次，planner 在护理册里排不到 106；而缺口核对按 106 班次查在岗，必然恒为 0，
--       表现为体检科、高压氧科护理天天缺员（在编 2 人 / 1 人，人数并不缺）。
-- 处置：仅改挂护理岗两条错挂行到 011「护理白班 08:00-16:00」（use_scope=2、apply=2），
--       纳入护理册可排；min_staff 与人员规模不变，不补人、不增床位/病区。
-- 不动：st1 医生 / st3 医技挂 106 属通用册合法；st6 体检中心前台(10053)挂 106 合法，保留。
-- 涉及：896750000000000142 体检科 st2；896750000000000160 高压氧科 st2。

SET NAMES utf8mb4;

-- 体检科 19580072 护理：106 窗口白班 → 011 护理白班
UPDATE `biz_staff_plan_rule`
SET `shift_id` = '890000000000000011',
    `update_by` = 'sql702', `update_time` = NOW(), `update_by_id` = 1,
    `remark` = '护理岗归护理册，改挂护理白班；原错挂通用册106 2026-12-25'
WHERE `id` = '896750000000000142'
  AND `staff_type` = 2
  AND `shift_id` = '896730000000000106'
  AND `del_flag` = 0;

-- 高压氧科 19580112 护理：106 窗口白班 → 011 护理白班
UPDATE `biz_staff_plan_rule`
SET `shift_id` = '890000000000000011',
    `update_by` = 'sql702', `update_time` = NOW(), `update_by_id` = 1,
    `remark` = '护理岗归护理册，改挂护理白班；原错挂通用册106 2026-12-25'
WHERE `id` = '896750000000000160'
  AND `staff_type` = 2
  AND `shift_id` = '896730000000000106'
  AND `del_flag` = 0;
