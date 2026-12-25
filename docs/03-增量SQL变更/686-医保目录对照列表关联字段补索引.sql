-- ============================================================
-- 686 医保目录对照列表关联字段补索引
-- 现象：药品/诊疗/检验/耗材/检查 5 个对照页签按 biz_yb_mapping.item_id 关联院内字典，
--       原唯一键为 (item_type,item_code)，item_id 不在索引里；每个字典行都要回表过滤
--       同类型全部 mapping，开发库 545 个药品时单条 SQL 约 14s，分页 count 再跑一遍。
-- 账单项目漏检分析按 biz_settlement_bill_item.item_code 聚合，补 (del_flag,item_code)。
-- 幂等：MySQL 8 的 ADD INDEX 不支持 IF NOT EXISTS，按 information_schema 判断。
-- ============================================================

SET @idx_exists := (
  SELECT COUNT(*)
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'biz_yb_mapping'
    AND INDEX_NAME = 'idx_yb_mapping_type_item'
);
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `biz_yb_mapping` ADD INDEX `idx_yb_mapping_type_item` (`item_type`, `item_id`)',
  'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @idx_exists := (
  SELECT COUNT(*)
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'biz_settlement_bill_item'
    AND INDEX_NAME = 'idx_bitem_code'
);
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `biz_settlement_bill_item` ADD INDEX `idx_bitem_code` (`del_flag`, `item_code`)',
  'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
