-- 623-dev 库 InnoDB 参数调优（仿真压测场景，非生产口径）.sql
-- 现象（2026-12-21 实测）：3.3GB 的库、单表几十万行，查一次 COUNT(*) 要 0.5–5s，
--   按数据文件统计的随机读延迟 30–100ms/次（正常 NVMe 0.1–0.3ms），说明读请求在 IO 队列里排队。
-- 量化根因：仿真进程每秒约 42 次 INSERT + 107 次 UPDATE + 18 次 COMMIT，
--   而 innodb_flush_log_at_trx_commit=1 + sync_binlog=1（binlog 已开）意味着每次提交 2 次 fsync，
--   实测 Innodb_data_fsyncs = 337 次/秒、Innodb_data_writes = 692 次/秒，磁盘被 fsync 占满，查询的读只能排队。
-- 结论：慢的不是行数，是「每秒 300+ 次落盘 + 缓冲池只剩 1GB 装 3.3GB 库」。
--
-- 以下三条只适合 dev/仿真库：崩溃最多丢 1 秒内已提交事务（仿真数据无所谓），生产库禁止照抄。
-- MySQL 8 在线 SET PERSIST，不重启、写入 mysqld-auto.cnf，重启后仍生效。
-- 还原：SET PERSIST innodb_flush_log_at_trx_commit = 1;  SET PERSIST sync_binlog = 1;  SET PERSIST innodb_io_capacity = 200;

SET PERSIST innodb_flush_log_at_trx_commit = 2;   -- 提交只写 redo 到 OS 缓存，每秒 fsync 一次（原：每次提交 fsync）
SET PERSIST sync_binlog = 0;                      -- binlog 交给 OS 刷盘（原：每次提交 fsync，配合上一项等于每提交 2 次 fsync）
SET PERSIST innodb_io_capacity = 2000;            -- 底层是 NVMe，脏页刷写能力按 2000 IOPS 给（原 200 = 机械盘默认值）
