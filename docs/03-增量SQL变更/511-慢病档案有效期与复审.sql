-- 511-慢病档案有效期与复审
-- 背景：慢病档案此前认定一次终身有效，长处方资格永不过期，与《长期处方管理规范（试行）》
--      「定期评估、定期复审」的要求不符，也让「认定后没人管」成为常态。
-- 口径：
--   1. 新认定档案 valid_from = 认定日、valid_to = 认定日 + 12 个月；
--   2. 过期（valid_to < 今天）即失去长处方资格（服务端 activeList 过滤），复审续期后恢复；
--   3. 存量已认定档案按 confirm_time 回填一年期，让「到期该复审」从第一天就是真实状态。

ALTER TABLE `biz_chronic_record`
  ADD COLUMN `valid_from` date DEFAULT NULL COMMENT '有效期起始日（认定日）' AFTER `confirm_time`,
  ADD COLUMN `valid_to` date DEFAULT NULL COMMENT '有效期截止日（到期未复审即失去长处方资格）' AFTER `valid_from`,
  ADD COLUMN `review_count` int NOT NULL DEFAULT '0' COMMENT '累计复审次数' AFTER `valid_to`,
  ADD COLUMN `last_review_time` datetime DEFAULT NULL COMMENT '最近一次复审时间' AFTER `review_count`;

UPDATE `biz_chronic_record`
SET `valid_from` = DATE(`confirm_time`),
    `valid_to`   = DATE_ADD(DATE(`confirm_time`), INTERVAL 1 YEAR)
WHERE `confirm_status` = 1
  AND `valid_from` IS NULL;
