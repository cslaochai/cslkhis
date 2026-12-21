-- sys_price_approval_rule  铺底数据：3 行（2026-12-21 自 dev 库按主键序导出；DDL 新增表，随 616 号增量建表）
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
START TRANSACTION;
INSERT INTO `sys_price_approval_rule` (`id`, `rule_name`, `price_type`, `max_abs_rate`, `approval_level`, `approve_permission`, `sort_order`, `status`, `del_flag`, `remark`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES
(9210000000000003101, '小幅调价：物价科负责人复核', NULL, 0.0500, 1, 'finance:price:approve', 1, 1, 0, '幅度≤5%，例：挂网价联动、集采中选价替换；由物价科负责人核对依据后放行', 'system', '2026-12-15 21:55:44', NULL, NULL),
(9210000000000003102, '中等调价：分管副院长审批', NULL, 0.1500, 2, 'finance:price:approve', 2, 1, 0, '5%＜幅度≤15%，含政府指导价区间内的上限浮动；需分管副院长签批', 'system', '2026-12-15 21:55:44', NULL, NULL),
(9210000000000003103, '大幅/超区间调价：价格管理委员会', NULL, 9.9999, 3, 'finance:price:approve', 3, 1, 0, '幅度＞15%、超省定浮动区间、新增项目定价，须上价格管理委员会（院长办公会）', 'system', '2026-12-15 21:55:44', NULL, NULL);
COMMIT;
