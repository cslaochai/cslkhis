-- biz_price_filing  铺底数据：3 行（2026-12-21 自 dev 库按主键序导出；DDL 新增表，随 616 号增量建表）
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
START TRANSACTION;
INSERT INTO `biz_price_filing` (`id`, `filing_no`, `subject_type`, `subject_id`, `subject_code`, `subject_name`, `price_type`, `price`, `cost_amount`, `filing_authority`, `ext_filing_no`, `filing_date`, `publish_channel`, `publish_start`, `publish_end`, `status`, `lock_until`, `review_status`, `review_submit_time`, `review_by_id`, `review_by`, `review_time`, `review_opinion`, `attachment_url`, `expire_time`, `del_flag`, `remark`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
VALUES
(89000000000000701, 'BF20261120001', 2, 2350000000000000501, 'PK001', '健康体检基础套餐（男）', 2, 371.00, 304.22, '长沙市医疗保障局', 'CS-YB-2026-1120-01', '2026-11-20', '医院官网 / 门诊大厅公示栏', '2026-11-23', '2026-12-01', 3, '2027-11-20', 1, NULL, NULL, NULL, NULL, '历史备案（复核关加于本次升级前）', NULL, NULL, 0, '市场调节价备案（演示数据，sql/523）', 'sql523', '2026-12-15 21:20:33', 'sql523', '2026-12-15 21:20:33', 0, 0),
(89000000000000702, 'BF20261208002', 2, 2350000000000000502, 'PK002', '健康体检基础套餐（女）', 2, 521.00, 427.22, '长沙市医疗保障局', 'CS-YB-2026-1208-02', '2026-12-08', '医院官网 / 门诊大厅公示栏', '2026-12-10', '2026-12-22', 2, '2027-12-08', 1, NULL, NULL, NULL, NULL, '历史备案（复核关加于本次升级前）', NULL, NULL, 0, '市场调节价备案（演示数据，sql/523）', 'sql523', '2026-12-15 21:20:33', 'sql523', '2026-12-15 21:20:33', 0, 0),
(2132832300650471426, 'BF202612150002', 2, 2350000000000000503, 'PK003', '入职体检套餐', 2, 263.00, 215.66, '长沙市医疗保障局', 'CS-YB-2026-1215-03', '2026-12-15', '医院官网 / 门诊大厅公示栏', '2026-12-16', '2026-12-30', 2, '2027-12-15', 1, NULL, NULL, NULL, NULL, '历史备案（复核关加于本次升级前）', NULL, NULL, 0, NULL, '吕志康', '2026-12-15 21:37:01', '吕志康', '2026-12-15 21:37:01', 897001435, 897001435);
COMMIT;
