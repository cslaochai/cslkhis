-- 565-删除资金账户与院内余额脉络.sql
-- 本院不设预交金、无院内余额充值入口，患者院内余额账户这一整套脉络（资金账户/余额支付/余额退回）整体删除。
-- 涉及 L3 历史流水按用户明确要求物理清理。

-- 1) 支付流水：清理院内余额（pay_method=5）/余额退回（refund_method=3）流水
DELETE FROM biz_payment_txn WHERE pay_method = 5 OR refund_method = 3;

-- 2) 受影响账单账实对齐：paid_amount 按剩余成功流水净额重算，状态随实收重判
UPDATE biz_settlement_bill b
JOIN (
  SELECT bill_id, SUM(amount) AS net
  FROM biz_payment_txn
  WHERE del_flag = 0 AND txn_status = 1 AND bill_id IS NOT NULL
  GROUP BY bill_id
) x ON x.bill_id = b.id
SET b.paid_amount = GREATEST(x.net, 0),
    b.bill_status = CASE
      WHEN b.bill_status IN (4, 5) THEN b.bill_status
      WHEN x.net >= b.payable_amount THEN 3
      WHEN x.net > 0 THEN 2
      ELSE 6 END
WHERE b.del_flag = 0
  AND b.bill_status IN (1, 2, 3, 6)
  AND b.paid_amount <> GREATEST(x.net, 0);

UPDATE biz_settlement_bill b
SET b.paid_amount = 0,
    b.bill_status = CASE WHEN b.bill_status IN (4, 5) THEN b.bill_status ELSE 6 END
WHERE b.del_flag = 0
  AND b.bill_status IN (1, 2, 3, 6)
  AND b.paid_amount <> 0
  AND NOT EXISTS (SELECT 1 FROM biz_payment_txn t
                  WHERE t.bill_id = b.id AND t.del_flag = 0 AND t.txn_status = 1);

-- 3) 删除资金账户表
DROP TABLE IF EXISTS biz_fund_account_txn;
DROP TABLE IF EXISTS biz_fund_account;

-- 4) 菜单与权限
DELETE FROM sys_role_menu WHERE menu_id IN (2367, 2368);
DELETE FROM sys_menu WHERE id IN (2367, 2368);

-- 5) 字典
DELETE FROM sys_dict_data WHERE dict_type IN ('his_account_owner_type', 'his_account_txn_type');
DELETE FROM sys_dict_type WHERE dict_type IN ('his_account_owner_type', 'his_account_txn_type');
DELETE FROM sys_dict_data WHERE dict_type = 'his_pay_method' AND dict_value = '5';
DELETE FROM sys_dict_data WHERE dict_type = 'his_refund_method' AND dict_value = '3';

-- 6) 患者余额与班结/日结余额列
ALTER TABLE biz_patient DROP COLUMN balance;
ALTER TABLE biz_cashier_settlement DROP COLUMN balance_amount;
ALTER TABLE biz_day_settlement DROP COLUMN balance_amount;

-- 7) AI 问数元数据
DELETE FROM sys_ai_qa_column
WHERE table_name IN ('biz_fund_account', 'biz_fund_account_txn')
   OR (table_name = 'biz_patient' AND column_name = 'balance')
   OR (table_name IN ('biz_cashier_settlement', 'biz_day_settlement') AND column_name = 'balance_amount');
DELETE FROM sys_ai_qa_schema WHERE table_name IN ('biz_fund_account', 'biz_fund_account_txn');
DELETE FROM sys_ai_qa_relation
WHERE source_table IN ('biz_fund_account', 'biz_fund_account_txn')
   OR target_table IN ('biz_fund_account', 'biz_fund_account_txn');