-- biz_drg_scheme  铺底数据：2 行（按主键序 自 dev 库 2026-12-04 导出）
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
START TRANSACTION;
INSERT INTO `biz_drg_scheme` (`id`, `version`, `scheme_code`, `scheme_name`, `standard_no`, `publish_date`, `effective_date`, `source_file`, `rule_source`, `verified`, `expected_mdc`, `expected_adrg`, `expected_drg`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
VALUES
(20000001, 'chs-drg-2.0', 'CHS-DRG-2.0', '国家版 CHS-DRG 2.0 分组方案（院内推导规则）', NULL, NULL, NULL, '国家医保局 CHS-DRG 2.0 分组方案（PDF，无机读规则列）；码集合来自郴州基线库', 'INFERRED', 0, 26, 409, 634, 1, 'admin', '2026-01-01 00:00:00', '超级管理员', '2026-11-02 18:26:24', 0, 'MDC 规则为院内按官方分组器口径推导；缺 OP_SB1/OP_TB1/OP_WJ1/OP_XJ1/OP_YC1/OP_ZZ1 六集合，健康检查会报出；复核前不得用于正式结算', 1, 1),
(30000001, '3.0', 'CHS-DRG-3.0', '国家医保局按病组（DRG）付费 3.0 版分组方案', NULL, '2026-09-09', NULL, '国家医保局《按病组（DRG）付费3.0版分组方案配置信息》六表 xlsx（MDC/ADRG/DRG/集合/CC/排除）', 'OFFICIAL', 1, 26, 492, 825, 1, 'admin', '2026-01-01 00:00:00', '超级管理员', '2026-11-02 18:26:24', 0, '官方机读规则全量接入；QY/00 伪行保留原编码并标 row_kind；权重与支付标准由统筹区另行下发', 1, 1);
COMMIT;
