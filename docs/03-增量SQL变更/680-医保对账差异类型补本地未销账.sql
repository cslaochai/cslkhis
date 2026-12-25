-- 680-医保对账差异类型补「本地未销账」
--
-- 背景：门诊挂号走医保结算时，医保侧已回盘成功，但本地账单状态没推进（bill_status 停在 1 待支付）。
-- 旧口径把这类当成「医保侧多出」，口径是错的：本地单在，只是没销账。
-- 679 分类别之后，12-23 那批 618 笔 9 元诊查费差异全部属于这一类（不是缺单，是漏回写）。
--
-- 本文件只改列注释，不动数据；码值 5 由 InsuranceReconcileDiffTypeEnum.LOCAL_UNSETTLED 承载。
-- 已有差异行（diff_type=3 且本地单是待支付）在下次重跑对账时按新口径自动改写，无需手工刷。

ALTER TABLE `biz_insurance_reconcile_diff`
    MODIFY COLUMN `diff_type` tinyint NOT NULL
        COMMENT '差异类型（1-本地有医保侧无 2-金额不符 3-医保侧多出 4-总账与明细不符 5-本地未销账）';
