-- 611 质控结论口径与等级对齐（95 分的甲级病历不再标「不通过」）
-- 背景：等级和结论原来各算一套口径。
--       等级：有否决项（严重度 3）→ 丙级，否则按分数线（≥90 甲 / 75~89 乙 / <75 丙）；
--       结论：最高严重度 ≥ 2（有一条「重要缺陷」）就判不通过。
--       两者叠在一起的结果就是列表里出现「95 分 · 甲级 · 不通过」——同一行自相矛盾，
--       而「甲级」的定义本来就不允许出现这种组合。
-- 本次：结论改为由同一把尺子推出来 —— 有否决项 或 分数 < 75 才是不通过（= 丙级 / 不合格）；
--       甲级、乙级都算通过（合格）。重要缺陷（严重度 2）照旧扣分，
--       扣到 90 以下自然掉乙级，扣到 75 以下才不合格。
-- 代码侧同批修：QcRuleEngine#check 的 pass 判定、QcIndicatorMapper 的 passQc/gradeAQc/gradeBQc
--       与概览 grade_c_count 口径全部改为 COALESCE(severity_max,0) < 3 且分数分段。
-- 本语句可重复执行：只更新与新口径不一致的行。
-- 只动带分数的单（score IS NOT NULL）；AI 内涵质控单独出单不带分，其结论由自身判定写入，不在此回填。

UPDATE biz_quality_control
SET qc_result   = CASE WHEN COALESCE(severity_max, 0) >= 3 OR score < 75 THEN 0 ELSE 1 END,
    update_time = NOW(),
    update_by   = 'sql611'
WHERE del_flag = 0
  AND score IS NOT NULL
  AND qc_result <> CASE WHEN COALESCE(severity_max, 0) >= 3 OR score < 75 THEN 0 ELSE 1 END;
