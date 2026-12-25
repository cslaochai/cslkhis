-- 679 医保对账差异按门诊/住院分类别
-- 背景：3202 明细同时含 2207 门诊结算与 2304 住院结算，本地 biz_settlement_bill 也含门诊挂号/诊间账单。
-- 两类混在同一张表里勾对，门诊未上送的挂号单（9 元诊查费）会整批变成「医保侧多出」，
-- 结算员面对六七百条 9 元差异无法收口。按类别落库后，住院逐笔核、门诊看日结总账。
ALTER TABLE biz_insurance_reconcile_diff
    ADD COLUMN encounter_type TINYINT NULL COMMENT '就诊类型（1-门诊 2-住院）' AFTER trade_no,
    ADD COLUMN med_type VARCHAR(8) NULL COMMENT '医保医疗类别码（med_type，11-普通门诊 14-门诊慢特病 21-普通住院）' AFTER encounter_type;

ALTER TABLE biz_insurance_reconcile_diff
    ADD KEY idx_bill_date_enc (bill_date, encounter_type, handle_status);

-- 存量回填：交易号后缀即国标交易类型（2207 门诊结算 / 2304 住院结算）
UPDATE biz_insurance_reconcile_diff
SET encounter_type = CASE
                         WHEN trade_no LIKE '%-2207' THEN 1
                         WHEN trade_no LIKE '%-2304' THEN 2
                         END
WHERE encounter_type IS NULL
  AND trade_no IS NOT NULL;

-- 本地多出（trade_no 为空）的行按本地账单头回填，账单头才有就诊类型
UPDATE biz_insurance_reconcile_diff d
    JOIN biz_settlement_bill b ON b.bill_no = d.settle_no AND b.del_flag = 0
SET d.encounter_type = b.encounter_type
WHERE d.encounter_type IS NULL
  AND d.trade_no IS NULL;
