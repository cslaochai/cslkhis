-- 475-删除住院预交金脉络.sql
-- 本院不设住院预交金：住院期间不预存，出院结算出账单后在收费台或床旁结算直接缴费。
-- 一次性清理历史预交金流水/账户/抵扣、账单收款重算、菜单与字典铺底、旧表列与文案。
-- 涉及 L3 历史流水按用户明确要求物理清理（不再保留预交金流水）。

-- 1) 支付流水：删除住院预交金充值/退款/出院退差/余额抵扣（source_type 3/7/8）
DELETE FROM biz_payment_txn WHERE source_type IN (3, 7, 8);

-- 2) 资金账户：删除住院就诊次账户及其流水；清理仅由退差入账产生的门诊余额空账户
DELETE FROM biz_fund_account_txn WHERE owner_type = 2 OR txn_type IN (1, 2, 5);
DELETE FROM biz_fund_account WHERE owner_type = 2;
DELETE FROM biz_fund_account a
WHERE a.owner_type = 1
  AND NOT EXISTS (SELECT 1 FROM biz_fund_account_txn t WHERE t.account_id = a.id AND t.del_flag = 0);

-- 3) 账单账实对齐：paid_amount 按剩余成功流水净额重算，状态随实收重判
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
WHERE b.del_flag = 0 AND b.encounter_type = 2
  AND b.bill_status IN (1, 2, 3, 6)
  AND b.paid_amount <> GREATEST(x.net, 0);

UPDATE biz_settlement_bill b
SET b.paid_amount = 0,
    b.bill_status = CASE WHEN b.bill_status IN (4, 5) THEN b.bill_status ELSE 6 END
WHERE b.del_flag = 0 AND b.encounter_type = 2
  AND b.bill_status IN (1, 2, 3, 6)
  AND b.paid_amount <> 0
  AND NOT EXISTS (SELECT 1 FROM biz_payment_txn t
                  WHERE t.bill_id = b.id AND t.del_flag = 0 AND t.txn_status = 1);
-- 4) 患者端统一支付单：删除住院押金单
DELETE FROM biz_pay_order WHERE biz_type = 3;

-- 5) 字典与菜单
DELETE FROM sys_dict_data WHERE dict_type IN ('his_prepay_type', 'his_prepay_pay_method');
DELETE FROM sys_dict_type WHERE dict_type IN ('his_prepay_type', 'his_prepay_pay_method');
DELETE FROM sys_dict_data WHERE dict_type = 'his_account_owner_type' AND dict_value = '2';
DELETE FROM sys_dict_data WHERE dict_type = 'his_account_txn_type' AND dict_value IN ('1', '2', '5');
DELETE FROM sys_dict_data WHERE dict_type = 'his_txn_source' AND dict_value IN ('3', '7', '8');
UPDATE sys_dict_data SET dict_label = '患者（门诊余额）'
WHERE dict_type = 'his_account_owner_type' AND dict_value = '1';
DELETE FROM sys_role_menu WHERE menu_id = 3051;
DELETE FROM sys_menu WHERE id = 3051;

-- 6) 角色、FAQ、知识库、告警规则文案
UPDATE sys_role SET remark = REPLACE(remark, '住院预交与结算', '住院结算') WHERE remark LIKE '%住院预交%';
DELETE FROM sys_faq WHERE id IN (21690206, 21690402, 2360000000000008002);
UPDATE sys_faq SET answer = REPLACE(answer, '及预交押金', '') WHERE id = 21690401;
UPDATE sys_faq SET answer = '每日费用明细请到护士站或自助机打印日清单。' WHERE id = 21690403;
UPDATE sys_knowledge_doc SET content = REPLACE(content, '缴纳预交金，', '') WHERE content LIKE '%缴纳预交金%';
UPDATE sys_alert_rule SET rule_condition = 'daily_cost - paid_amount > ?' WHERE rule_condition LIKE '%prepay_balance%';

-- 7) 表结构与注释
ALTER TABLE biz_inpatient_settlement DROP COLUMN prepay_balance;
ALTER TABLE biz_fund_account MODIFY COLUMN owner_type tinyint NOT NULL COMMENT '账户主体（1-患者）';
ALTER TABLE biz_pay_order
  MODIFY COLUMN biz_type tinyint NOT NULL DEFAULT '0' COMMENT '业务类型（1-门诊缴费 2-挂号费）',
  MODIFY COLUMN biz_id bigint NOT NULL DEFAULT '0' COMMENT '业务单ID（收费单ID/挂号单ID）';