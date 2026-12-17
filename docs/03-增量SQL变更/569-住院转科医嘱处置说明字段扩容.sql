-- 住院转科：医嘱处置说明列扩容，容纳未停长期医嘱清单（超长由服务端按列宽兜底截断）
ALTER TABLE `biz_inpatient_transfer`
  MODIFY COLUMN `order_remark` varchar(1000) COMMENT '医嘱处置说明';