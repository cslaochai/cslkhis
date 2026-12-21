-- 627-电子签名表补看板分组聚合覆盖索引.sql
-- 背景：/emr/signature/summary 原来打 4 条统计 SQL，其中 `SELECT DISTINCT biz_type` 没有
--       (del_flag, biz_type) 前导索引，走全表 + filesort（实测 611ms）；合并为一条分组聚合后
--       仍需覆盖索引才能把「读 28 万行回表」压掉。
-- 对应代码：BizEmrSignatureMapper#selectSummaryByBizType（一次分组出总数/有效/作废/待验签/验签失败/当日新增/最后签名时间）。
-- 幂等：索引已存在则跳过。

SET @exist_idx := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_emr_signature' AND INDEX_NAME = 'idx_sig_sum'
);
SET @ddl := IF(@exist_idx = 0,
  'ALTER TABLE biz_emr_signature ADD INDEX idx_sig_sum (del_flag, biz_type, sign_status, verify_status, signed_time)',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

ANALYZE TABLE biz_emr_signature;
