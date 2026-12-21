-- 621-sys_message业务索引（关消息按业务键定位）.sql
-- 背景：仿真每秒写入约 2 条站内信，关待办时执行
--   UPDATE sys_message SET handle_status=?, read_status=?, read_time=? WHERE biz_type=? AND biz_id=? AND handle_status=?
--   UPDATE sys_message SET read_status=?, read_time=? WHERE biz_type=? AND biz_id=? AND handle_status IS NULL AND read_status=?
-- 表上只有 PRIMARY/message_no/receiver_id+read_status/send_time 四个索引，上述两句走全表扫描
-- （3.2 万行、池仅 128MB 时单句 1.7–1.9s），且扫描期间逐行加锁，是全局底噪的主要来源。
-- 该索引按「业务类型+业务主键+处理状态」命中，单条业务消息通常 1–3 行，更新退化为毫秒级。
-- 顺带：本文件不含 MySQL 服务端内存参数调整，innodb_buffer_pool_size 的调整见施工记录（SET PERSIST，不落 SQL 文件）。

ALTER TABLE `sys_message`
    ADD INDEX `idx_message_biz` (`biz_type`, `biz_id`, `handle_status`),
    ALGORITHM = INPLACE, LOCK = NONE;

-- 配套的服务端参数（dev 库，2026-12-21 已执行，不重复跑；MySQL 8 在线调整不重启，SET PERSIST 写入 mysqld-auto.cnf，重启后仍生效）：
--   SET PERSIST innodb_buffer_pool_size = 1073741824;   -- 128MB -> 1GB（库内数据 3.3GB，原池只能容 0.8% 页，wait_free 累计 19642 次）
-- 还原：SET PERSIST innodb_buffer_pool_size = 134217728;
-- 若该实例内存 >= 8GB，可再提到 2147483648；注意池大小必须是 innodb_buffer_pool_chunk_size × innodb_buffer_pool_instances 的整数倍（此处 128MB × 1）。
