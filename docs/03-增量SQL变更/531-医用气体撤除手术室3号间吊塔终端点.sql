-- 531-医用气体撤除手术室3号间吊塔终端点.sql
-- 背景：手术部已由 5 条二级减压箱支路（OR01-OR04 / OR05-OR10 / OR11-OR16 / OR17-OR19 / OR20）覆盖全部 20 间，
--       3 号间吊塔终端是终端抽样点，与支路点位重复表达同一路压力，大屏上单列一块反而让"手术部到底几个点"更难读。
--       设备档案保留历史不物理删，走软删；名下未闭环告警一并归档（与 521 同口径）。
-- 影响：biz_iot_device 有效点位 106 → 105（区域报警 103 + 终端监测 2）。
-- 回滚：UPDATE biz_iot_device SET del_flag=0 WHERE device_no='GAS-01';

UPDATE biz_iot_device
   SET del_flag = 1, update_time = NOW()
 WHERE device_no = 'GAS-01' AND del_flag = 0;

UPDATE biz_iot_event
   SET handled_flag = 2, handle_by = 'system:pointRetired', handle_time = NOW(),
       handle_remark = '点位撤除归档（531）'
 WHERE device_no = 'GAS-01' AND handled_flag = 0;
