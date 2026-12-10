-- ----------------------------
-- 物联网事件：存量「提示级流水」归位为已处理
-- 背景：level=1（开门/回床/换瓶/任务完成）历史上按 handled_flag=0 落库，从没人点过「处理」，
--       在 dev 库积了 4.6 万条，占未处理总量的 86%，把事件中心的待办列表和活跃告警聚合一起拖垮。
-- 配套：代码侧 IotEventServiceImpl.saveDeviceEvent 已改为 level>=2 才落 PENDING，本脚本只清存量。
-- 执行：分批跑，每次 5000 行，重复执行直到 affected rows = 0（一次性 UPDATE 4.6 万行会长时间持锁）。
-- 口径与人工处理一致：handle_by 写 system:infoFlow，回查时能和「护士确认」「系统自动消警」区分开。
-- ----------------------------
UPDATE `biz_iot_event`
SET `handled_flag` = 1,
    `handle_by`    = 'system:infoFlow',
    `handle_time`  = `ts`,
    `handle_remark` = '提示级流水，无需人工处理'
WHERE `level` = 1
  AND `handled_flag` = 0
LIMIT 5000;