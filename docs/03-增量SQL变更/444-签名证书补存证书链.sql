-- ============================================================
-- 444 签名证书补存证书链
--
-- 背景：CA（csssl）在推送与回填报文里返回 chainPem（签发者 SubCA 证书），
--       此前 bindCertificate 只落了叶子证书 cert_pem，链被丢弃。
--       补一列把链存下来：数据先留住，链校验能力另行接入。
--
-- 历史证书 chain_pem 为空 = 未存链，不视为错误，验签主流程不受影响。
-- ============================================================

ALTER TABLE `sys_sign_cert`
  ADD COLUMN `chain_pem` text NULL COMMENT 'CA 证书链 PEM（签发者证书，不含叶子）' AFTER `cert_pem`;

-- 顺手把 cert_pem 的注释改准：它存的是叶子证书，不是链（原注释「证书链PEM」与实际内容不符）
ALTER TABLE `sys_sign_cert`
  MODIFY COLUMN `cert_pem` text NULL COMMENT 'CA 签发的叶子证书 PEM（外部 CA 模式；序列号与有效期以它为准）';

-- ---------- 收尾核对 ----------
-- 列是否加上：
-- SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_sign_cert' AND COLUMN_NAME = 'chain_pem';
-- 已有证书里存了链的张数（历史证书应为 0）：
-- SELECT COUNT(*) AS total, SUM(chain_pem IS NOT NULL) AS with_chain FROM sys_sign_cert;
