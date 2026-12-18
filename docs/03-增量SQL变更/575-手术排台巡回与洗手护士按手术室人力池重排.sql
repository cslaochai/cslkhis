-- 573-手术排台巡回与洗手护士按手术室人力池重排.sql
-- 背景：572 把手术室护士从 8 人补到 60 人（20 间 × 巡回 1 + 洗手 1 在台/班），但历史排台仍集中在 8 名巡回、2 名洗手护士身上，
--       548 台已排台手术的护理人力数据依旧自相矛盾。本脚本按「手术间 × 自然日」把连台重新分派给 60 人池。
-- 规则：同一手术间同一自然日的连台由同一组（巡回 + 洗手）承接（符合连台实际：一台接一台不换人），
--       组间按 (手术间序号 + 日期序号) 轮转，巡回 ≠ 洗手。只改巡回/洗手四列，不动排台时段、手术间与状态。
-- 覆盖：129 个「手术间 × 日」分组，545 台手术。
-- 幂等：按 (手术间 + 自然日) 定位后覆盖赋值，重复执行结果一致。

SET NAMES utf8mb4;

-- 3号手术间｜2026-09-23｜7 台｜巡回 高淑敏 / 洗手 王晨
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000093007, circulating_nurse_name = '高淑敏',
       scrub_nurse_id = 8999000000000095116, scrub_nurse_name = '王晨'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '3号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-09-23'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-09-25｜4 台｜巡回 邓雪梅 / 洗手 王媛
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000093008, circulating_nurse_name = '邓雪梅',
       scrub_nurse_id = 8999000000000095129, scrub_nurse_name = '王媛'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-09-25'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-09-26｜1 台｜巡回 徐嘉豪 / 洗手 王云
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095008, circulating_nurse_name = '徐嘉豪',
       scrub_nurse_id = 8999000000000095142, scrub_nurse_name = '王云'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-09-26'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-09-26｜2 台｜巡回 孙立群 / 洗手 李亮
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095009, circulating_nurse_name = '孙立群',
       scrub_nurse_id = 8999000000000095155, scrub_nurse_name = '李亮'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-09-26'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-10-08｜1 台｜巡回 王强 / 洗手 王峰
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095101, circulating_nurse_name = '王强',
       scrub_nurse_id = 8999000000000095108, scrub_nurse_name = '王峰'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-08'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-10-08｜1 台｜巡回 王军 / 洗手 王悦
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095102, circulating_nurse_name = '王军',
       scrub_nurse_id = 8999000000000095121, scrub_nurse_name = '王悦'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-08'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-10-11｜1 台｜巡回 王丽 / 洗手 王璇
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095103, circulating_nurse_name = '王丽',
       scrub_nurse_id = 8999000000000095134, scrub_nurse_name = '王璇'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-11'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-10-11｜1 台｜巡回 王燕 / 洗手 李鹏
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095104, circulating_nurse_name = '王燕',
       scrub_nurse_id = 8999000000000095147, scrub_nurse_name = '李鹏'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-11'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 3号手术间｜2026-10-11｜1 台｜巡回 王芳 / 洗手 孙立群
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095105, circulating_nurse_name = '王芳',
       scrub_nurse_id = 8999000000000095009, scrub_nurse_name = '孙立群'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '3号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-11'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-10-12｜1 台｜巡回 王玲 / 洗手 王雪
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095106, circulating_nurse_name = '王玲',
       scrub_nurse_id = 8999000000000095113, scrub_nurse_name = '王雪'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 3号手术间｜2026-10-12｜1 台｜巡回 王琴 / 洗手 王楠
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095107, circulating_nurse_name = '王琴',
       scrub_nurse_id = 8999000000000095126, scrub_nurse_name = '王楠'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '3号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 4号手术间｜2026-10-12｜1 台｜巡回 王峰 / 洗手 王睿涛
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095108, circulating_nurse_name = '王峰',
       scrub_nurse_id = 8999000000000095139, scrub_nurse_name = '王睿涛'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '4号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 5号手术间｜2026-10-12｜1 台｜巡回 王刚 / 洗手 李英琳
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095109, circulating_nurse_name = '王刚',
       scrub_nurse_id = 8999000000000095152, scrub_nurse_name = '李英琳'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '5号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-10-14｜1 台｜巡回 王超 / 洗手 王芳
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095110, circulating_nurse_name = '王超',
       scrub_nurse_id = 8999000000000095105, scrub_nurse_name = '王芳'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-10-15｜1 台｜巡回 王洁 / 洗手 王博
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095111, circulating_nurse_name = '王洁',
       scrub_nurse_id = 8999000000000095118, scrub_nurse_name = '王博'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-10-15｜1 台｜巡回 王婷 / 洗手 王勇晨
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095112, circulating_nurse_name = '王婷',
       scrub_nurse_id = 8999000000000095131, scrub_nurse_name = '王勇晨'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 3号手术间｜2026-10-15｜1 台｜巡回 王雪 / 洗手 李敏秀
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095113, circulating_nurse_name = '王雪',
       scrub_nurse_id = 8999000000000095144, scrub_nurse_name = '李敏秀'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '3号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-10-28｜1 台｜巡回 王梅 / 洗手 高淑敏
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095114, circulating_nurse_name = '王梅',
       scrub_nurse_id = 8999000000000093007, scrub_nurse_name = '高淑敏'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-10-28'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-11-25｜4 台｜巡回 王琳 / 洗手 王超
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095115, circulating_nurse_name = '王琳',
       scrub_nurse_id = 8999000000000095110, scrub_nurse_name = '王超'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-11-25'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-12-05｜3 台｜巡回 王晨 / 洗手 王蕾
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095116, circulating_nurse_name = '王晨',
       scrub_nurse_id = 8999000000000095123, scrub_nurse_name = '王蕾'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-05'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-12-05｜1 台｜巡回 王昊 / 洗手 王菁
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095117, circulating_nurse_name = '王昊',
       scrub_nurse_id = 8999000000000095136, scrub_nurse_name = '王菁'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-05'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-12-10｜4 台｜巡回 王博 / 洗手 李玲婷
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095118, circulating_nurse_name = '王博',
       scrub_nurse_id = 8999000000000095149, scrub_nurse_name = '李玲婷'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-10'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-12-10｜4 台｜巡回 王娜 / 洗手 王军
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095119, circulating_nurse_name = '王娜',
       scrub_nurse_id = 8999000000000095102, scrub_nurse_name = '王军'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-10'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-12-11｜8 台｜巡回 王欣 / 洗手 王琳
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095120, circulating_nurse_name = '王欣',
       scrub_nurse_id = 8999000000000095115, scrub_nurse_name = '王琳'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-11'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-12-11｜4 台｜巡回 王悦 / 洗手 王茹
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095121, circulating_nurse_name = '王悦',
       scrub_nurse_id = 8999000000000095128, scrub_nurse_name = '王茹'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-11'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 3号手术间｜2026-12-11｜12 台｜巡回 王雅 / 洗手 王轩斌
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095122, circulating_nurse_name = '王雅',
       scrub_nurse_id = 8999000000000095141, scrub_nurse_name = '王轩斌'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '3号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-11'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 4号手术间｜2026-12-11｜1 台｜巡回 王蕾 / 洗手 李超
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095123, circulating_nurse_name = '王蕾',
       scrub_nurse_id = 8999000000000095154, scrub_nurse_name = '李超'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '4号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-11'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 10号手术间｜2026-12-12｜5 台｜巡回 王军峰 / 洗手 王琴
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095124, circulating_nurse_name = '王军峰',
       scrub_nurse_id = 8999000000000095107, scrub_nurse_name = '王琴'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '10号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 11号手术间｜2026-12-12｜3 台｜巡回 王磊刚 / 洗手 王欣
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095125, circulating_nurse_name = '王磊刚',
       scrub_nurse_id = 8999000000000095120, scrub_nurse_name = '王欣'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '11号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 12号手术间｜2026-12-12｜3 台｜巡回 王楠 / 洗手 王明博
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095126, circulating_nurse_name = '王楠',
       scrub_nurse_id = 8999000000000095133, scrub_nurse_name = '王明博'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '12号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 13号手术间｜2026-12-12｜3 台｜巡回 王露 / 洗手 李燕慧
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095127, circulating_nurse_name = '王露',
       scrub_nurse_id = 8999000000000095146, scrub_nurse_name = '李燕慧'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '13号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 14号手术间｜2026-12-12｜4 台｜巡回 王茹 / 洗手 徐嘉豪
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095128, circulating_nurse_name = '王茹',
       scrub_nurse_id = 8999000000000095008, scrub_nurse_name = '徐嘉豪'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '14号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 15号手术间｜2026-12-12｜4 台｜巡回 王媛 / 洗手 王婷
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095129, circulating_nurse_name = '王媛',
       scrub_nurse_id = 8999000000000095112, scrub_nurse_name = '王婷'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '15号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 16号手术间｜2026-12-12｜4 台｜巡回 王丹 / 洗手 王磊刚
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095130, circulating_nurse_name = '王丹',
       scrub_nurse_id = 8999000000000095125, scrub_nurse_name = '王磊刚'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '16号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 17号手术间｜2026-12-12｜3 台｜巡回 王勇晨 / 洗手 王巧
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095131, circulating_nurse_name = '王勇晨',
       scrub_nurse_id = 8999000000000095138, scrub_nurse_name = '王巧'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '17号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 18号手术间｜2026-12-12｜3 台｜巡回 王超昊 / 洗手 李秀梅
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095132, circulating_nurse_name = '王超昊',
       scrub_nurse_id = 8999000000000095151, scrub_nurse_name = '李秀梅'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '18号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 19号手术间｜2026-12-12｜3 台｜巡回 王明博 / 洗手 王燕
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095133, circulating_nurse_name = '王明博',
       scrub_nurse_id = 8999000000000095104, scrub_nurse_name = '王燕'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '19号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-12-12｜9 台｜巡回 王璇 / 洗手 王昊
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095134, circulating_nurse_name = '王璇',
       scrub_nurse_id = 8999000000000095117, scrub_nurse_name = '王昊'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-12-12｜8 台｜巡回 王岚 / 洗手 王丹
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095135, circulating_nurse_name = '王岚',
       scrub_nurse_id = 8999000000000095130, scrub_nurse_name = '王丹'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 3号手术间｜2026-12-12｜10 台｜巡回 王菁 / 洗手 李静琴
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095136, circulating_nurse_name = '王菁',
       scrub_nurse_id = 8999000000000095143, scrub_nurse_name = '李静琴'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '3号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 4号手术间｜2026-12-12｜8 台｜巡回 王曼 / 洗手 温晟岩
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095137, circulating_nurse_name = '王曼',
       scrub_nurse_id = 897001351, scrub_nurse_name = '温晟岩'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '4号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 5号手术间｜2026-12-12｜8 台｜巡回 王巧 / 洗手 王刚
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095138, circulating_nurse_name = '王巧',
       scrub_nurse_id = 8999000000000095109, scrub_nurse_name = '王刚'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '5号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 6号手术间｜2026-12-12｜7 台｜巡回 王睿涛 / 洗手 王雅
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095139, circulating_nurse_name = '王睿涛',
       scrub_nurse_id = 8999000000000095122, scrub_nurse_name = '王雅'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '6号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 7号手术间｜2026-12-12｜5 台｜巡回 王泽鹏 / 洗手 王岚
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095140, circulating_nurse_name = '王泽鹏',
       scrub_nurse_id = 8999000000000095135, scrub_nurse_name = '王岚'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '7号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 8号手术间｜2026-12-12｜6 台｜巡回 王轩斌 / 洗手 李斌
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095141, circulating_nurse_name = '王轩斌',
       scrub_nurse_id = 8999000000000095148, scrub_nurse_name = '李斌'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '8号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 9号手术间｜2026-12-12｜7 台｜巡回 王云 / 洗手 王强
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095142, circulating_nurse_name = '王云',
       scrub_nurse_id = 8999000000000095101, scrub_nurse_name = '王强'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '9号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-12'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 10号手术间｜2026-12-13｜2 台｜巡回 李静琴 / 洗手 王梅
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095143, circulating_nurse_name = '李静琴',
       scrub_nurse_id = 8999000000000095114, scrub_nurse_name = '王梅'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '10号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 11号手术间｜2026-12-13｜3 台｜巡回 李敏秀 / 洗手 王露
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095144, circulating_nurse_name = '李敏秀',
       scrub_nurse_id = 8999000000000095127, scrub_nurse_name = '王露'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '11号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 12号手术间｜2026-12-13｜3 台｜巡回 李丽英 / 洗手 王泽鹏
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095145, circulating_nurse_name = '李丽英',
       scrub_nurse_id = 8999000000000095140, scrub_nurse_name = '王泽鹏'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '12号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 13号手术间｜2026-12-13｜2 台｜巡回 李燕慧 / 洗手 李慧霞
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095146, circulating_nurse_name = '李燕慧',
       scrub_nurse_id = 8999000000000095153, scrub_nurse_name = '李慧霞'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '13号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 14号手术间｜2026-12-13｜2 台｜巡回 李鹏 / 洗手 王玲
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095147, circulating_nurse_name = '李鹏',
       scrub_nurse_id = 8999000000000095106, scrub_nurse_name = '王玲'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '14号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 15号手术间｜2026-12-13｜3 台｜巡回 李斌 / 洗手 王娜
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095148, circulating_nurse_name = '李斌',
       scrub_nurse_id = 8999000000000095119, scrub_nurse_name = '王娜'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '15号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 16号手术间｜2026-12-13｜3 台｜巡回 李玲婷 / 洗手 王超昊
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095149, circulating_nurse_name = '李玲婷',
       scrub_nurse_id = 8999000000000095132, scrub_nurse_name = '王超昊'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '16号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 17号手术间｜2026-12-13｜3 台｜巡回 李琴雪 / 洗手 李丽英
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095150, circulating_nurse_name = '李琴雪',
       scrub_nurse_id = 8999000000000095145, scrub_nurse_name = '李丽英'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '17号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 18号手术间｜2026-12-13｜3 台｜巡回 李秀梅 / 洗手 邓雪梅
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095151, circulating_nurse_name = '李秀梅',
       scrub_nurse_id = 8999000000000093008, scrub_nurse_name = '邓雪梅'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '18号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 19号手术间｜2026-12-13｜2 台｜巡回 李英琳 / 洗手 王洁
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095152, circulating_nurse_name = '李英琳',
       scrub_nurse_id = 8999000000000095111, scrub_nurse_name = '王洁'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '19号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-12-13｜3 台｜巡回 李慧霞 / 洗手 王军峰
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095153, circulating_nurse_name = '李慧霞',
       scrub_nurse_id = 8999000000000095124, scrub_nurse_name = '王军峰'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 20号手术间｜2026-12-13｜1 台｜巡回 李超 / 洗手 王曼
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095154, circulating_nurse_name = '李超',
       scrub_nurse_id = 8999000000000095137, scrub_nurse_name = '王曼'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '20号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-12-13｜3 台｜巡回 李亮 / 洗手 李琴雪
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095155, circulating_nurse_name = '李亮',
       scrub_nurse_id = 8999000000000095150, scrub_nurse_name = '李琴雪'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 3号手术间｜2026-12-13｜4 台｜巡回 温晟岩 / 洗手 王丽
UPDATE biz_operation_apply
   SET circulating_nurse_id = 897001351, circulating_nurse_name = '温晟岩',
       scrub_nurse_id = 8999000000000095103, scrub_nurse_name = '王丽'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '3号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 4号手术间｜2026-12-13｜4 台｜巡回 高淑敏 / 洗手 王晨
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000093007, circulating_nurse_name = '高淑敏',
       scrub_nurse_id = 8999000000000095116, scrub_nurse_name = '王晨'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '4号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 5号手术间｜2026-12-13｜3 台｜巡回 邓雪梅 / 洗手 王媛
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000093008, circulating_nurse_name = '邓雪梅',
       scrub_nurse_id = 8999000000000095129, scrub_nurse_name = '王媛'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '5号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 6号手术间｜2026-12-13｜3 台｜巡回 徐嘉豪 / 洗手 王云
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095008, circulating_nurse_name = '徐嘉豪',
       scrub_nurse_id = 8999000000000095142, scrub_nurse_name = '王云'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '6号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 7号手术间｜2026-12-13｜3 台｜巡回 孙立群 / 洗手 李亮
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095009, circulating_nurse_name = '孙立群',
       scrub_nurse_id = 8999000000000095155, scrub_nurse_name = '李亮'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '7号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 8号手术间｜2026-12-13｜2 台｜巡回 王强 / 洗手 王峰
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095101, circulating_nurse_name = '王强',
       scrub_nurse_id = 8999000000000095108, scrub_nurse_name = '王峰'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '8号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 9号手术间｜2026-12-13｜3 台｜巡回 王军 / 洗手 王悦
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095102, circulating_nurse_name = '王军',
       scrub_nurse_id = 8999000000000095121, scrub_nurse_name = '王悦'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '9号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-13'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 10号手术间｜2026-12-14｜6 台｜巡回 王丽 / 洗手 王璇
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095103, circulating_nurse_name = '王丽',
       scrub_nurse_id = 8999000000000095134, scrub_nurse_name = '王璇'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '10号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 11号手术间｜2026-12-14｜7 台｜巡回 王燕 / 洗手 李鹏
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095104, circulating_nurse_name = '王燕',
       scrub_nurse_id = 8999000000000095147, scrub_nurse_name = '李鹏'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '11号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 12号手术间｜2026-12-14｜7 台｜巡回 王芳 / 洗手 孙立群
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095105, circulating_nurse_name = '王芳',
       scrub_nurse_id = 8999000000000095009, scrub_nurse_name = '孙立群'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '12号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 13号手术间｜2026-12-14｜5 台｜巡回 王玲 / 洗手 王雪
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095106, circulating_nurse_name = '王玲',
       scrub_nurse_id = 8999000000000095113, scrub_nurse_name = '王雪'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '13号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 14号手术间｜2026-12-14｜6 台｜巡回 王琴 / 洗手 王楠
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095107, circulating_nurse_name = '王琴',
       scrub_nurse_id = 8999000000000095126, scrub_nurse_name = '王楠'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '14号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 15号手术间｜2026-12-14｜6 台｜巡回 王峰 / 洗手 王睿涛
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095108, circulating_nurse_name = '王峰',
       scrub_nurse_id = 8999000000000095139, scrub_nurse_name = '王睿涛'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '15号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 16号手术间｜2026-12-14｜5 台｜巡回 王刚 / 洗手 李英琳
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095109, circulating_nurse_name = '王刚',
       scrub_nurse_id = 8999000000000095152, scrub_nurse_name = '李英琳'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '16号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 17号手术间｜2026-12-14｜5 台｜巡回 王超 / 洗手 王芳
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095110, circulating_nurse_name = '王超',
       scrub_nurse_id = 8999000000000095105, scrub_nurse_name = '王芳'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '17号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 18号手术间｜2026-12-14｜5 台｜巡回 王洁 / 洗手 王博
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095111, circulating_nurse_name = '王洁',
       scrub_nurse_id = 8999000000000095118, scrub_nurse_name = '王博'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '18号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 19号手术间｜2026-12-14｜6 台｜巡回 王婷 / 洗手 王勇晨
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095112, circulating_nurse_name = '王婷',
       scrub_nurse_id = 8999000000000095131, scrub_nurse_name = '王勇晨'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '19号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-12-14｜7 台｜巡回 王雪 / 洗手 李敏秀
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095113, circulating_nurse_name = '王雪',
       scrub_nurse_id = 8999000000000095144, scrub_nurse_name = '李敏秀'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-12-14｜7 台｜巡回 王梅 / 洗手 高淑敏
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095114, circulating_nurse_name = '王梅',
       scrub_nurse_id = 8999000000000093007, scrub_nurse_name = '高淑敏'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 3号手术间｜2026-12-14｜7 台｜巡回 王琳 / 洗手 王超
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095115, circulating_nurse_name = '王琳',
       scrub_nurse_id = 8999000000000095110, scrub_nurse_name = '王超'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '3号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 4号手术间｜2026-12-14｜6 台｜巡回 王晨 / 洗手 王蕾
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095116, circulating_nurse_name = '王晨',
       scrub_nurse_id = 8999000000000095123, scrub_nurse_name = '王蕾'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '4号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 5号手术间｜2026-12-14｜6 台｜巡回 王昊 / 洗手 王菁
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095117, circulating_nurse_name = '王昊',
       scrub_nurse_id = 8999000000000095136, scrub_nurse_name = '王菁'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '5号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 6号手术间｜2026-12-14｜6 台｜巡回 王博 / 洗手 李玲婷
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095118, circulating_nurse_name = '王博',
       scrub_nurse_id = 8999000000000095149, scrub_nurse_name = '李玲婷'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '6号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 7号手术间｜2026-12-14｜8 台｜巡回 王娜 / 洗手 王军
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095119, circulating_nurse_name = '王娜',
       scrub_nurse_id = 8999000000000095102, scrub_nurse_name = '王军'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '7号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 8号手术间｜2026-12-14｜6 台｜巡回 王欣 / 洗手 王琳
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095120, circulating_nurse_name = '王欣',
       scrub_nurse_id = 8999000000000095115, scrub_nurse_name = '王琳'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '8号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 9号手术间｜2026-12-14｜5 台｜巡回 王悦 / 洗手 王茹
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095121, circulating_nurse_name = '王悦',
       scrub_nurse_id = 8999000000000095128, scrub_nurse_name = '王茹'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '9号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-14'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 10号手术间｜2026-12-15｜8 台｜巡回 王雅 / 洗手 王轩斌
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095122, circulating_nurse_name = '王雅',
       scrub_nurse_id = 8999000000000095141, scrub_nurse_name = '王轩斌'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '10号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 11号手术间｜2026-12-15｜7 台｜巡回 王蕾 / 洗手 李超
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095123, circulating_nurse_name = '王蕾',
       scrub_nurse_id = 8999000000000095154, scrub_nurse_name = '李超'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '11号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 12号手术间｜2026-12-15｜7 台｜巡回 王军峰 / 洗手 王琴
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095124, circulating_nurse_name = '王军峰',
       scrub_nurse_id = 8999000000000095107, scrub_nurse_name = '王琴'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '12号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 13号手术间｜2026-12-15｜5 台｜巡回 王磊刚 / 洗手 王欣
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095125, circulating_nurse_name = '王磊刚',
       scrub_nurse_id = 8999000000000095120, scrub_nurse_name = '王欣'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '13号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 14号手术间｜2026-12-15｜6 台｜巡回 王楠 / 洗手 王明博
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095126, circulating_nurse_name = '王楠',
       scrub_nurse_id = 8999000000000095133, scrub_nurse_name = '王明博'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '14号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 15号手术间｜2026-12-15｜4 台｜巡回 王露 / 洗手 李燕慧
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095127, circulating_nurse_name = '王露',
       scrub_nurse_id = 8999000000000095146, scrub_nurse_name = '李燕慧'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '15号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 16号手术间｜2026-12-15｜5 台｜巡回 王茹 / 洗手 徐嘉豪
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095128, circulating_nurse_name = '王茹',
       scrub_nurse_id = 8999000000000095008, scrub_nurse_name = '徐嘉豪'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '16号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 17号手术间｜2026-12-15｜3 台｜巡回 王媛 / 洗手 王婷
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095129, circulating_nurse_name = '王媛',
       scrub_nurse_id = 8999000000000095112, scrub_nurse_name = '王婷'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '17号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 18号手术间｜2026-12-15｜3 台｜巡回 王丹 / 洗手 王磊刚
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095130, circulating_nurse_name = '王丹',
       scrub_nurse_id = 8999000000000095125, scrub_nurse_name = '王磊刚'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '18号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 19号手术间｜2026-12-15｜4 台｜巡回 王勇晨 / 洗手 王巧
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095131, circulating_nurse_name = '王勇晨',
       scrub_nurse_id = 8999000000000095138, scrub_nurse_name = '王巧'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '19号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-12-15｜6 台｜巡回 王超昊 / 洗手 李秀梅
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095132, circulating_nurse_name = '王超昊',
       scrub_nurse_id = 8999000000000095151, scrub_nurse_name = '李秀梅'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-12-15｜6 台｜巡回 王明博 / 洗手 王燕
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095133, circulating_nurse_name = '王明博',
       scrub_nurse_id = 8999000000000095104, scrub_nurse_name = '王燕'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 3号手术间｜2026-12-15｜5 台｜巡回 王璇 / 洗手 王昊
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095134, circulating_nurse_name = '王璇',
       scrub_nurse_id = 8999000000000095117, scrub_nurse_name = '王昊'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '3号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 4号手术间｜2026-12-15｜6 台｜巡回 王岚 / 洗手 王丹
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095135, circulating_nurse_name = '王岚',
       scrub_nurse_id = 8999000000000095130, scrub_nurse_name = '王丹'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '4号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 5号手术间｜2026-12-15｜7 台｜巡回 王菁 / 洗手 李静琴
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095136, circulating_nurse_name = '王菁',
       scrub_nurse_id = 8999000000000095143, scrub_nurse_name = '李静琴'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '5号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 6号手术间｜2026-12-15｜7 台｜巡回 王曼 / 洗手 温晟岩
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095137, circulating_nurse_name = '王曼',
       scrub_nurse_id = 897001351, scrub_nurse_name = '温晟岩'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '6号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 7号手术间｜2026-12-15｜6 台｜巡回 王巧 / 洗手 王刚
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095138, circulating_nurse_name = '王巧',
       scrub_nurse_id = 8999000000000095109, scrub_nurse_name = '王刚'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '7号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 8号手术间｜2026-12-15｜7 台｜巡回 王睿涛 / 洗手 王雅
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095139, circulating_nurse_name = '王睿涛',
       scrub_nurse_id = 8999000000000095122, scrub_nurse_name = '王雅'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '8号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 9号手术间｜2026-12-15｜5 台｜巡回 王泽鹏 / 洗手 王岚
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095140, circulating_nurse_name = '王泽鹏',
       scrub_nurse_id = 8999000000000095135, scrub_nurse_name = '王岚'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '9号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-15'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 10号手术间｜2026-12-16｜1 台｜巡回 王轩斌 / 洗手 李斌
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095141, circulating_nurse_name = '王轩斌',
       scrub_nurse_id = 8999000000000095148, scrub_nurse_name = '李斌'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '10号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-16'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-12-16｜1 台｜巡回 王云 / 洗手 王强
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095142, circulating_nurse_name = '王云',
       scrub_nurse_id = 8999000000000095101, scrub_nurse_name = '王强'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-16'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-12-16｜1 台｜巡回 李静琴 / 洗手 王梅
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095143, circulating_nurse_name = '李静琴',
       scrub_nurse_id = 8999000000000095114, scrub_nurse_name = '王梅'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-16'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 7号手术间｜2026-12-16｜1 台｜巡回 李敏秀 / 洗手 王露
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095144, circulating_nurse_name = '李敏秀',
       scrub_nurse_id = 8999000000000095127, scrub_nurse_name = '王露'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '7号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-16'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 9号手术间｜2026-12-16｜1 台｜巡回 李丽英 / 洗手 王泽鹏
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095145, circulating_nurse_name = '李丽英',
       scrub_nurse_id = 8999000000000095140, scrub_nurse_name = '王泽鹏'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '9号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-16'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 10号手术间｜2026-12-17｜5 台｜巡回 李燕慧 / 洗手 李慧霞
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095146, circulating_nurse_name = '李燕慧',
       scrub_nurse_id = 8999000000000095153, scrub_nurse_name = '李慧霞'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '10号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 11号手术间｜2026-12-17｜5 台｜巡回 李鹏 / 洗手 王玲
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095147, circulating_nurse_name = '李鹏',
       scrub_nurse_id = 8999000000000095106, scrub_nurse_name = '王玲'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '11号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 12号手术间｜2026-12-17｜3 台｜巡回 李斌 / 洗手 王娜
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095148, circulating_nurse_name = '李斌',
       scrub_nurse_id = 8999000000000095119, scrub_nurse_name = '王娜'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '12号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 13号手术间｜2026-12-17｜7 台｜巡回 李玲婷 / 洗手 王超昊
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095149, circulating_nurse_name = '李玲婷',
       scrub_nurse_id = 8999000000000095132, scrub_nurse_name = '王超昊'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '13号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 14号手术间｜2026-12-17｜4 台｜巡回 李琴雪 / 洗手 李丽英
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095150, circulating_nurse_name = '李琴雪',
       scrub_nurse_id = 8999000000000095145, scrub_nurse_name = '李丽英'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '14号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 15号手术间｜2026-12-17｜4 台｜巡回 李秀梅 / 洗手 邓雪梅
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095151, circulating_nurse_name = '李秀梅',
       scrub_nurse_id = 8999000000000093008, scrub_nurse_name = '邓雪梅'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '15号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 16号手术间｜2026-12-17｜2 台｜巡回 李英琳 / 洗手 王洁
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095152, circulating_nurse_name = '李英琳',
       scrub_nurse_id = 8999000000000095111, scrub_nurse_name = '王洁'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '16号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 17号手术间｜2026-12-17｜3 台｜巡回 李慧霞 / 洗手 王军峰
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095153, circulating_nurse_name = '李慧霞',
       scrub_nurse_id = 8999000000000095124, scrub_nurse_name = '王军峰'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '17号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 18号手术间｜2026-12-17｜2 台｜巡回 李超 / 洗手 王曼
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095154, circulating_nurse_name = '李超',
       scrub_nurse_id = 8999000000000095137, scrub_nurse_name = '王曼'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '18号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 19号手术间｜2026-12-17｜6 台｜巡回 李亮 / 洗手 李琴雪
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095155, circulating_nurse_name = '李亮',
       scrub_nurse_id = 8999000000000095150, scrub_nurse_name = '李琴雪'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '19号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-12-17｜5 台｜巡回 温晟岩 / 洗手 王丽
UPDATE biz_operation_apply
   SET circulating_nurse_id = 897001351, circulating_nurse_name = '温晟岩',
       scrub_nurse_id = 8999000000000095103, scrub_nurse_name = '王丽'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 2号手术间｜2026-12-17｜7 台｜巡回 高淑敏 / 洗手 王晨
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000093007, circulating_nurse_name = '高淑敏',
       scrub_nurse_id = 8999000000000095116, scrub_nurse_name = '王晨'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '2号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 3号手术间｜2026-12-17｜5 台｜巡回 邓雪梅 / 洗手 王媛
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000093008, circulating_nurse_name = '邓雪梅',
       scrub_nurse_id = 8999000000000095129, scrub_nurse_name = '王媛'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '3号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 4号手术间｜2026-12-17｜7 台｜巡回 徐嘉豪 / 洗手 王云
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095008, circulating_nurse_name = '徐嘉豪',
       scrub_nurse_id = 8999000000000095142, scrub_nurse_name = '王云'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '4号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 5号手术间｜2026-12-17｜5 台｜巡回 孙立群 / 洗手 李亮
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095009, circulating_nurse_name = '孙立群',
       scrub_nurse_id = 8999000000000095155, scrub_nurse_name = '李亮'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '5号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 6号手术间｜2026-12-17｜5 台｜巡回 王强 / 洗手 王峰
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095101, circulating_nurse_name = '王强',
       scrub_nurse_id = 8999000000000095108, scrub_nurse_name = '王峰'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '6号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 7号手术间｜2026-12-17｜3 台｜巡回 王军 / 洗手 王悦
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095102, circulating_nurse_name = '王军',
       scrub_nurse_id = 8999000000000095121, scrub_nurse_name = '王悦'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '7号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 8号手术间｜2026-12-17｜5 台｜巡回 王丽 / 洗手 王璇
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095103, circulating_nurse_name = '王丽',
       scrub_nurse_id = 8999000000000095134, scrub_nurse_name = '王璇'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '8号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 9号手术间｜2026-12-17｜6 台｜巡回 王燕 / 洗手 李鹏
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095104, circulating_nurse_name = '王燕',
       scrub_nurse_id = 8999000000000095147, scrub_nurse_name = '李鹏'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '9号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-17'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');

-- 1号手术间｜2026-12-20｜1 台｜巡回 王芳 / 洗手 孙立群
UPDATE biz_operation_apply
   SET circulating_nurse_id = 8999000000000095105, circulating_nurse_name = '王芳',
       scrub_nurse_id = 8999000000000095009, scrub_nurse_name = '孙立群'
 WHERE del_flag = 0 AND schedule_stage > 0 AND operation_room = '1号手术间'
   AND DATE_FORMAT(planned_start_time, '%Y-%m-%d') = '2026-12-20'
   AND (circulating_nurse_name IS NULL OR circulating_nurse_name NOT LIKE '%夹具%');
