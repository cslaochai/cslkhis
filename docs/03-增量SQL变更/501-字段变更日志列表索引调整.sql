-- ----------------------------
-- 501-字段变更日志列表索引调整（日志审计「字段变更」页签查询提速）
-- ----------------------------
-- 现象：日志审计「字段变更」页签打开即慢。实测（235 万行 / 493MB / 单月 183 万行在 p202612）：
--   默认列表 2901ms，近 7 天筛选 3046ms，深翻页（LIMIT 4990,10）494ms 起且随页数线性劣化。
--
-- 根因：列表固定按 (change_time DESC, id DESC) 排序（补 id 是为了同毫秒多行翻页不重不漏），
--       而 idx_fc_time 是 (change_time, biz_type)——第二排序键对不上，
--       优化器只能 Table scan 235 万行 + filesort 全部结果，LIMIT 10 一行也省不掉。
--       EXPLAIN ANALYZE 原文：Sort ... limit input to 10 row(s) per chunk ← Table scan rows=2.35e+6
--
-- 处置：把 idx_fc_time 的第二列从 biz_type 换成 id，排序键与索引键逐列对齐，
--       反序索引扫描取前 10 行即停。
--   实测：默认列表 2901ms → 0.24ms；深翻页 4990,10 → 11ms；近 7 天 → 0.12ms。
--
-- 代价与取舍：
--   1) biz_type 单列筛选从「索引覆盖」变为「(change_time,id) 范围扫描后过滤」，实测 0.05ms，
--      因为 biz_type 只有 7 个取值，过滤 7 行必命中 1 行，可忽略。
--   2) 索引列数不变（仍是 change_time + 一列），审计写入 183 万行/月的写放大不变。
--   3) 不要为了保留 biz_type 而建两条索引：多一条二级索引就多一份写入与 300MB 级空间，
--      而这里省下的只是「过滤 7 行」。
--
-- 适用范围：MySQL 8.0.46 / hn_biz_his。分区表上就地重建（INPLACE，实测 5s，期间可读写）。
-- 幂等：重复执行会因索引已存在报 Duplicate key name，属预期；先 SHOW INDEX 核对再跑。
-- ----------------------------
ALTER TABLE `sys_field_change_log`
    DROP INDEX `idx_fc_time`,
    ADD INDEX `idx_fc_time` (`change_time`, `id`);