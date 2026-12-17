-- ============================================================
-- 531 医保目录对照补院内编码索引（结算报关反查用）
-- 说明：医保明细上传（门诊 2204 / 住院 2301 / 预结算 2206·2207）报文的 med_list_codg
--       必须填国家医保编码。账单行 biz_settlement_bill_item 只留院内编码快照、没有院内项目主键，
--       所以报关时按 item_code 批量反查 biz_yb_mapping。
--       原表只有 uk_item(item_type,item_id) 与 idx_yb_code，item_code 无索引 ——
--       一次账单几十行 IN 查询会扫全表，目录对照铺满几万行后每次结算都白扫。
-- 幂等：MySQL 8 的 ADD INDEX 不支持 IF NOT EXISTS，按 information_schema 判断后动态执行，
--       重复跑不报 Duplicate key name。
-- 影响面：只加普通索引，不动列、不动数据；uk_item 仍是一对一约束的唯一来源。
-- ============================================================

SET @idx_exists := (
  SELECT COUNT(*)
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'biz_yb_mapping'
    AND INDEX_NAME = 'idx_yb_mapping_item_code'
);

SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `biz_yb_mapping` ADD INDEX `idx_yb_mapping_item_code` (`item_code`)',
  'DO 0');

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
