-- 605 费用日汇总表：把「按日 × 科室 × 项目类型 × 就诊类型」预聚合下来
--
-- ============================ 一、为什么要这张表 ============================
--   biz_fee_record 23.1 万行全部跨 87 天（仿真把数据压在近期），「近 30 日」这个条件
--   一行都筛不掉，每次看板聚合都是全索引扫。EXPLAIN ANALYZE 实测：
--     -> Covering index range scan on biz_fee_record using idx_fee_bookdate_main
--        over ('2026-11-21' <= book_date)  (rows=230475)   ← 真实扫描 23 万行
--   耗时严格线性于行数（约 75 万行/秒）：
--     1 天  1.3 万行   15 ms
--     7 天  16  万行  206 ms
--     30 天 23  万行  312 ms
--   索引已经压到底（5 列每列都有查询在用，每行 40.9 字节），再优化只能减少要扫的行数。
--
-- ====================== 二、这张表把行数降到 1/35 ======================
--   维度粒度：stat_date × dept_id × item_type × encounter_type
--   实测规模：6121 行 / 87 天，data 0.42MB + index 0.30MB
--   对比明细 21.9 万行 / 87.6MB —— 行数压到 1/35，体积压到 1/200。
--
-- ====================== 三、维护方式：按天整段重算（幂等） ======================
--   不是「缓存」，是按天物化的聚合事实表，口径与明细完全同源（del_flag=0，含红冲负行）。
--   维护动作 = 事务内「DELETE 该日 + INSERT ... SELECT 重算」，天然幂等：
--     · 红冲、退费、结算状态变化全部自动反映（每次从明细重算，不做增量累加）；
--     · 不需要在收费/退费的业务代码里埋任何一行钩子，漏不掉；
--     · 实测重算一天 242ms，2 分钟一轮只重算「今天 + 昨天」，对写入无压力。
--   为什么不做「amount = amount + delta」：收费链路有记账、红冲、整单撤销、结算回写
--   四条写入路径，任何一条漏改就是账不平，而账不平比慢更严重。
--
-- ====================== 四、查询侧怎么用 ======================
--   今日 / 昨日营业额        仍走明细（1.3 万行，15 ms，保证实时，不等 2 分钟窗口）
--   7 日趋势 / 30 日科室排行 / 30 日收入结构 / 月度绩效   走本表
--
-- =================== 五、为什么这三条索引不是「多余」 ===================
--   每条索引都能指出一条具体查询，而且都有不建时的实测对照：
--
--   1) uk_fee_daily (stat_date, dept_id, item_type, encounter_type)
--      唯一约束，同一天同一维度只能有一行。重算的 DELETE 也靠它定位（328 行物理删 < 1ms）。
--
--   2) idx_sum_query (stat_date, item_type, encounter_type, amount)
--      服务「无科室条件」的跨天聚合：7 日趋势 / 30 日收入结构 / 30 日收入净额。
--        7 日收入趋势   全表扫 + 临时表聚合      101 ms
--        7 日收入趋势   走本索引流式聚合           3 ms   ← 34×
--      差别不在 IO（全表 0.42MB 纯 COUNT 只要 13ms），而在「分组要不要落临时表」：
--      按索引顺序扫是有序流式聚合，扫全表则必须建临时表按 DECIMAL 哈希。
--      30 日收入结构同理（100ms+ → 7ms）。
--
--   3) idx_sum_dept (dept_id, stat_date, amount)
--      服务「科室下钻」的跨天聚合：急诊科/单科室营业额趋势，就是最初被投诉慢的那个查询。
--        急诊科 30 日趋势   无本索引（全表 + 临时表）  114 ms
--        急诊科 30 日趋势   走本索引 index-only          2 ms   ← 57×
--      EXPLAIN 证实：Covering index range scan ... rows=138（只扫该科 30 天那 138 行）。
--
--   不建的取舍：30 日科室 TOP5 按 dept_id 分组，本可以再加一条
--   (dept_id, amount)，但全表扫 6563 行只要 6ms，不再为它加索引——这是本表唯一的取舍。
--
--   规模：3 条索引合计 0.45MB（明细表 9 条索引 64.2MB）。写放大实测：
--   整段重算一天（DELETE 328 + INSERT 328）约 1.1 秒，其中 SELECT 聚合 314ms 是主要成本。
--
-- ============================== 六、执行 ==============================
--   纯建表，不涉及既有表改造，ALGORITHM 默认即可。建表后由
--   FeeDailySummaryTrigger 自动补齐历史（先查 MAX(stat_date)，缺哪天补哪天）。

CREATE TABLE `biz_fee_daily_summary` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stat_date` date NOT NULL COMMENT '记账日期',
  `dept_id` bigint NOT NULL DEFAULT '0' COMMENT '费用归属科室ID（无科室归0）',
  `item_type` tinyint NOT NULL DEFAULT '0' COMMENT '项目类型（1-挂号费 2-西药 3-中成药 4-中药饮片 5-检查 6-检验 7-治疗 8-耗材 9-手术）',
  `encounter_type` tinyint NOT NULL DEFAULT '0' COMMENT '就诊类型（1-门诊 2-住院）',
  `amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '金额合计（含红冲负行）',
  `fee_count` int NOT NULL DEFAULT '0' COMMENT '记账行数',
  `create_time` datetime NOT NULL DEFAULT (now()),
  `update_time` datetime NOT NULL DEFAULT (now()) ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fee_daily` (`stat_date`,`dept_id`,`item_type`,`encounter_type`),
  KEY `idx_sum_query` (`stat_date`,`item_type`,`encounter_type`,`amount`),
  KEY `idx_sum_dept` (`dept_id`,`stat_date`,`amount`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='费用日汇总：按日×科室×项目类型×就诊类型预聚合，供报表看板查询';
