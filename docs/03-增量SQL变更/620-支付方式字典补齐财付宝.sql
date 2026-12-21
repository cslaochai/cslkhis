-- 620-支付方式字典补齐「财付宝」（与 PaymentMethodEnum 码值对齐）
--
-- 背景：PaymentMethodEnum 里 8=财付宝（自有扫码收单渠道），biz_payment_txn 已有 2056 笔
-- 落在这个码值上，但 his_pay_method 字典只到 7=转账。结果是所有按字典翻译收款方式的页面
-- （发票票面、支付流水、日结）把 8 显示成「未知(8)」或空白。
-- 字典权威在 Java 枚举，这里只是把枚举已有的码值补进字典，不改任何码值含义。

INSERT INTO sys_dict_data
  (id, dict_type, dict_label, dict_value, dict_sort, dict_class, list_class, is_default, status,
   create_by, create_time, update_by, update_time, del_flag, remark, dict_source, create_by_id, update_by_id)
SELECT 891000000000009208, 'his_pay_method', '财付宝', '8', 8, NULL, NULL, 0, 1,
       'sql620', NOW(), 'sql620', NOW(), 0, '自有扫码收单渠道（PaymentMethodEnum.CHAIPAY）', 1, 0, 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'his_pay_method' AND dict_value = '8' AND del_flag = 0);
