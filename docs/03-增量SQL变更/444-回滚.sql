-- ============================================================
-- 444 回滚：删除证书链列
-- 只回滚 DDL。chain_pem 里的链若已存下，回滚即丢失，回滚前先导出：
-- SELECT cert_no, chain_pem FROM sys_sign_cert WHERE chain_pem IS NOT NULL;
-- ============================================================

ALTER TABLE `sys_sign_cert` DROP COLUMN `chain_pem`;
