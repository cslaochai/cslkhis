-- 691 质控候选分页联合索引（biz_quality_control）
--
-- 背景（2026-12-25 实测，hn_biz_his 12206 行）：
--   待质控工作台的候选分页（QualityControlServiceImpl#listCandidatePage）每条分行两件事：
--     ① 列表：LEFT JOIN biz_quality_control ON q.id = (SELECT ... ORDER BY qc_time DESC, id DESC LIMIT 1)
--        取「该病历最近一次质控」。有 LIMIT 10 提前停，实测 29~58ms，不是瓶颈。
--     ② 总数：MyBatis-Plus 自动 count 会把这个连接一起数，等于对每行病历各跑一次相关子查询：
--        住院 4407 行 2354ms、门诊 8249 行 6228ms。这是日志里 selectInpatientCandidatePage_mpCount
--        1695ms 的来源。
--   count 改成「只数主表 + 只在勾选『只看未质控』时反连接」后：
--        住院 2354ms → 21ms、门诊 6228ms → 45ms（无过滤）。
--
-- 本索引服务「只看未质控」分支（q.id IS NULL / NOT EXISTS 判定）：
--   原表只有单列 idx_record_id，逐行探测要回表判 del_flag 与 record_source，
--   住院 1326ms、门诊 4738ms。加本索引后查询可全程 Using index（覆盖 record_source/record_id/del_flag/qc_time 四列），
--   逐行探测降到 733/910ms；再配反连接写法进一步到 207/289ms。
--   前缀 (record_source, record_id, del_flag, qc_time) 同时让「取最近一次质控」那条子查询
--   在索引内即可有序取首行，省一次排序。
--
-- 与 idx_record_source(record_source, qc_time) 不重复：那条是「按来源+时间范围」扫，
-- 本索引是「按来源+病历定位」，保留旧的。
--
-- 三写法结果逐字一致（现 LEFT JOIN / NOT EXISTS / 反连接：门诊 12、住院 1372），已实测。
-- 执行记录：本机 hn_biz_his 已在线建好（ALGORITHM=INPLACE, LOCK=NONE，耗时 505ms）。
-- 索引名在存量库若已存在会报 Duplicate key name，重复执行前先查 information_schema.STATISTICS。

SET NAMES utf8mb4;

ALTER TABLE biz_quality_control
    ADD INDEX idx_qc_src_record (record_source, record_id, del_flag, qc_time),
    ALGORITHM = INPLACE, LOCK = NONE;
