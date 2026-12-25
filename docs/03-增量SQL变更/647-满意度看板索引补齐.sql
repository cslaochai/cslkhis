-- 647 满意度看板：按日发放聚合 + 四条统计 SQL 的索引补齐
-- 背景：看板一次渲染打 5 条聚合（发放侧 1、答卷侧 1、维度 1、科室短板 1、按日 1），
--       全部落在 biz_survey_dispatch / biz_survey_answer / biz_survey_answer_item 上，
--       三张表原有索引都不含「区间过滤列」，数据量一涨就是全表扫 + 临时表。
-- 口径：索引列顺序按「等值列在前、范围列在后」，与 SQL 的 WHERE 形状逐字对齐。
-- 幂等：先查 information_schema.STATISTICS，已存在则跳过。

-- ① 发放表：看板区间、按日发放聚合、发放分页的区段过滤都吃这一条
SET @ddl = (SELECT IF(
    (SELECT COUNT(*) FROM information_schema.STATISTICS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_survey_dispatch'
        AND INDEX_NAME = 'idx_survey_disp_del_create') = 0,
    'ALTER TABLE biz_survey_dispatch ADD INDEX idx_survey_disp_del_create (del_flag, create_time)',
    'DO 0'));
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

-- ② 答卷表：看板总览 / 按日 / 维度 / 科室短板四处都是
--    WHERE del_flag = 0 AND answer_status = 1 AND fill_time BETWEEN ...
--    原 idx_survey_answer_time 只有 fill_time，两列等值前缀不在其中，优化器宁可不选它
SET @ddl = (SELECT IF(
    (SELECT COUNT(*) FROM information_schema.STATISTICS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_survey_answer'
        AND INDEX_NAME = 'idx_survey_answer_valid_time') = 0,
    'ALTER TABLE biz_survey_answer ADD INDEX idx_survey_answer_valid_time (del_flag, answer_status, fill_time)',
    'DO 0'));
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

-- ③ 答卷明细：低分卷子查询
--    SELECT DISTINCT answer_id FROM biz_survey_answer_item WHERE del_flag = 0 AND question_type = 1 AND score <= 2
--    score <= 2 是范围条件放首列，全表里命中很少；尾列带 answer_id 形成覆盖索引，不回表
SET @ddl = (SELECT IF(
    (SELECT COUNT(*) FROM information_schema.STATISTICS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_survey_answer_item'
        AND INDEX_NAME = 'idx_survey_ai_lowscore') = 0,
    'ALTER TABLE biz_survey_answer_item ADD INDEX idx_survey_ai_lowscore (score, question_type, del_flag, answer_id)',
    'DO 0'));
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;

-- ④ 答卷明细：维度均分
--    WHERE del_flag = 0 AND question_type = 1 AND score IS NOT NULL GROUP BY dimension
--    两个等值列在前、分组列居中、AVG(score) 与 join 用的 answer_id 兜尾，整条走覆盖索引，
--    不再「全表扫 3882 行 + 回表 join 答卷 + 临时表分组」（实测 326ms → 个位数）。
SET @ddl = (SELECT IF(
    (SELECT COUNT(*) FROM information_schema.STATISTICS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_survey_answer_item'
        AND INDEX_NAME = 'idx_survey_ai_dim_snap') = 0,
    'ALTER TABLE biz_survey_answer_item ADD INDEX idx_survey_ai_dim_snap (del_flag, question_type, dimension, score, answer_id)',
    'DO 0'));
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;
