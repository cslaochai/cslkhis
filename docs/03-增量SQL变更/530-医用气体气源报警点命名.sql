-- 530-医用气体气源报警点命名.sql
--
-- 背景：GB 50751-2012 §7.1.2 / §7.1.3 把「气源报警」与「区域报警」列为两类：气源报警器对每一个气源设备
-- （液氧储罐、汇流排、空压机、真空泵）至少一路故障/压力显示，装在 24h 有人值班处；区域报警器装在护士站，
-- 监测该病区二级减压箱出口压力。原 520 建点把气源站点也写成「XX区域报警」，与区域报警混淆。
--
-- 变更：4 个 area_type=12 点位的 device_name 改为「XX气源报警」。device_no 不变（GAS-SRC-*），
-- 台账其余列不动；前端 pointLevelText 对 area_type=12 一律显示「气源报警」。
-- 幂等：按 device_no 定位并带 del_flag=0，重复执行无副作用。
-- 回滚：UPDATE biz_iot_device SET device_name=CONCAT(SUBSTRING_INDEX(device_name,'气源报警',1),'区域报警')
--       WHERE device_no IN ('GAS-SRC-LOX','GAS-SRC-MAN','GAS-SRC-AIR','GAS-SRC-VAC');

UPDATE biz_iot_device SET device_name = '液氧站气源报警'     WHERE device_no = 'GAS-SRC-LOX' AND del_flag = 0;
UPDATE biz_iot_device SET device_name = '汇流排气源报警'     WHERE device_no = 'GAS-SRC-MAN' AND del_flag = 0;
UPDATE biz_iot_device SET device_name = '空压机房气源报警'   WHERE device_no = 'GAS-SRC-AIR' AND del_flag = 0;
UPDATE biz_iot_device SET device_name = '真空泵房气源报警'   WHERE device_no = 'GAS-SRC-VAC' AND del_flag = 0;
