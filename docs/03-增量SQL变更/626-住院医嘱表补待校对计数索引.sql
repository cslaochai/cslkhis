-- ============================================================
-- 626 住院医嘱表补「待校对计数」索引
-- ------------------------------------------------------------
-- 背景：护士站首页卡片「待校对医嘱」原按 LEFT JOIN 入院表做 count，实测 400~750ms；
--       去掉与业务无关的 JOIN 后改走 (del_flag, order_status) 覆盖索引，实测 13~30ms。
-- 对应代码：his-ms-inpatient BizInpatientOrderMapper#countPendingVerify
-- 同一口径的造数/铺底：docs/01-初始化DDL/09-住院与医嘱（入出转·会诊·床位调度）.sql 已补该 KEY。
-- 幂等：重复执行不会报错（索引已存在则跳过）。
-- ============================================================

SET @idx_exists := (
  SELECT COUNT(*)
    FROM information_schema.STATISTICS
   WHERE TABLE_SCHEMA = DATABASE()
     AND TABLE_NAME = 'biz_inpatient_order'
     AND INDEX_NAME = 'idx_io_delflag_status'
);

SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `biz_inpatient_order` ADD INDEX `idx_io_delflag_status` (`del_flag`,`order_status`)',
  'SELECT ''idx_io_delflag_status 已存在，跳过'' AS msg');

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

ANALYZE TABLE `biz_inpatient_order`;
