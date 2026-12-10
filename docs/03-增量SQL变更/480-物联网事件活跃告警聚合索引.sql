-- ----------------------------
-- 物联网事件：活跃告警聚合改走 level 前导覆盖索引
-- 背景：IotEventMapper.selectActiveAlarmLevels 被台账总览的每次遥测查询调用，
--       SQL = SELECT device_no, MAX(level) FROM biz_iot_event
--             WHERE handled_flag = 0 AND level >= 2 GROUP BY device_no
-- 现象：dev 库 78k 行（未处理 54k，其中 level=1 提示流水 46k）实测 872ms，命中 SlowSql 阈值
-- 原因：level >= 2 选择性约 10%，handled_flag = 0 占 69%；旧索引 idx_iot_event_handle_ts
--       以 handled_flag 打头，只能扫 5.4 万条未处理记录再建临时表分组，且要回表取 device_no/level
-- 方案：把范围条件 level 放索引最左，handled_flag/device_no 依次跟上，三者全在索引内 → 覆盖索引
-- 效果：EXPLAIN 由 ref(idx_iot_event_handle_ts, rows=36154, Using temporary)
--       变为 range(idx_iot_level, Covering index range scan) → 9~20ms，SQL 文本无需改动
-- ----------------------------
ALTER TABLE `biz_iot_event`
    ADD INDEX `idx_iot_level` (`level`, `handled_flag`, `device_no`);