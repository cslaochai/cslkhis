-- 619-发票收费单号回填（用账单号补齐旧收费单列）
-- 背景：InvoiceServiceImpl.issueByBill 从出票以来从未写 charge_no，
--       实测 dev 库 16,334 张发票里 16,223 张 charge_no 为空（99.3%），
--       发票管理列表的「收费单号」整列空白。
-- 口径：旧「收费单」已被结算账单取代，票面与台账统一用 bill_no；
--       charge_no 作为兼容列一并对齐，避免历史报表/导出拿不到单号。
-- 幂等：条件只命中空值，重复执行 0 行。

UPDATE `biz_invoice`
   SET `charge_no` = `bill_no`
 WHERE (`charge_no` IS NULL OR `charge_no` = '')
   AND `bill_no` IS NOT NULL
   AND `bill_no` <> '';
