-- 19-收费四层（记账·结算·支付·票据） 铺底导入（依赖顺序见文件名，同域内互不依赖）

SET NAMES utf8mb4;

SOURCE ./biz_arrears_policy.sql;
SOURCE ./biz_price_filing.sql;
SOURCE ./sys_charge_policy.sql;
SOURCE ./sys_charge_policy_price.sql;
SOURCE ./sys_price_approval_rule.sql;
