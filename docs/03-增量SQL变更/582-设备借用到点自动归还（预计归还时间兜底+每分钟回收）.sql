-- 582 共享设备借用到点自动归还（存量预计归还时间兜底）
--
-- 背景：申请单的 expect_return_time 是「临床答应把泵还回来的时点」，早期前台与仿真造数都没有填，
--       库里一批「使用中」单的到期时间直接是 NULL —— 泵一挂就是永久：共享池可借数被占死、
--       患者出院后设备绑定也清不掉，超期未还的单只能等人工发现。
--
-- 代码侧（本文件之外）：
--   1) IotDeviceRentalServiceImpl#create 未填预计归还时间时，按「当前时间 + 12 小时」兜底落库；
--   2) DeviceRentalAutoReturnTrigger 每分钟扫「使用中 + 已到点（含已超期，含 expect 为空按发放时间+12小时判）」，
--      走人工同一条路径归还 → 验收 → 解绑，设备回共享池。
--
-- 本文件只做存量数据对齐：给历史使用中单补上到期时间，之后由定时任务自然回收。

UPDATE biz_device_rental_order
   SET expect_return_time = DATE_ADD(issue_time, INTERVAL 12 HOUR)
 WHERE del_flag = 0
   AND status = 3
   AND expect_return_time IS NULL
   AND issue_time IS NOT NULL;

-- 回查：应只剩「发放时间也没有」的异常单（正常为 0）
SELECT COUNT(*) AS still_null_due_time
  FROM biz_device_rental_order
 WHERE del_flag = 0
   AND status = 3
   AND expect_return_time IS NULL;
