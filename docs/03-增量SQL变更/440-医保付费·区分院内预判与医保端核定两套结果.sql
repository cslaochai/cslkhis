-- =====================================================================
-- 440 医保付费：区分「院内预判」与「医保端核定」两套结果
--
-- 背景：4101 结算清单上传给医保经办机构后，钱是医保端按分组结果算的；
--       院内那套 DRG 模拟只是预判。两者必须并存才能比对（入组一致率 / 金额偏差），
--       只留一套的话，「本院算出来多少、医保认多少」永远说不清。
--
-- 变更：biz_medpay_settle 增加 source 列，唯一键带上 source，
--       使同一张结算账单 × 同一分组版本可以同时存在
--       1-院内预判 与 2-医保端核定 两行。
-- =====================================================================

ALTER TABLE biz_medpay_settle
    ADD COLUMN source TINYINT NOT NULL DEFAULT 1 COMMENT '数据来源（1-院内预判 2-医保端核定）' AFTER version;

-- 唯一键重建：原 uk 不含 source，医保端核定行会撞「院内预判」那行
ALTER TABLE biz_medpay_settle DROP INDEX uk_medpay_settle;
ALTER TABLE biz_medpay_settle
    ADD UNIQUE KEY uk_medpay_settle (settle_bill_id, pay_mode, version, source, del_flag);

-- 回查
-- SELECT source, COUNT(*) FROM biz_medpay_settle WHERE del_flag=0 GROUP BY source;

-- 回滚（如需）
-- ALTER TABLE biz_medpay_settle DROP INDEX uk_medpay_settle;
-- ALTER TABLE biz_medpay_settle ADD UNIQUE KEY uk_medpay_settle (settle_bill_id, pay_mode, version, del_flag);
-- ALTER TABLE biz_medpay_settle DROP COLUMN source;