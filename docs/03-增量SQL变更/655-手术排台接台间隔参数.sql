-- =====================================================================
-- 655 手术排台接台间隔进「参数设置」（sys_config: operation.*）
-- ---------------------------------------------------------------------
-- 背景：手术排台原来只校验「时间不重叠」，端点相接（上一台 11:00–11:25、下一台 11:25–11:50）
--       直接放行，排出来的台次没有清场、没有术者下台更衣洗手的时间，现场根本接不上。
-- 改法：排台 schedule() 增加两层间隔校验（代码侧 com.his.operation.service.impl.OperationApplyServiceImpl）：
--       ① 同一个人（主刀 / 助手 / 麻醉 / 巡回 / 洗手）相邻两台之间留「接台间隔」；
--       ② 同一手术间相邻两台之间留「清场周转」。
--       重叠仍直接拒；仅间隔不足也拒，并提示差几分钟。急诊台（is_emergency=1）只拦重叠、不套间隔。
-- 缺省值按三级医院实际口径定：
--       人员 45 分钟——上一台关腹缝皮、清点、拔管送恢复室，下台更衣、跨楼转运、重新外科洗手消毒上台；
--       手术间 60 分钟——撤台、终末清洁消毒、层流自净（GB 50333 对Ⅰ级洁净手术室自净 ≥15 分钟）、
--       器械敷料更换、麻醉机与监护复位、下一台患者入室麻醉诱导。
-- 0 是合法值（等于关掉该维度间隔）；负数或非数字回落代码兜底值并打 WARN 日志。
-- 幂等：按 config_key 判存在再插，重复执行不撞 uk_config_key。
-- =====================================================================

-- 1) 同一人相邻两台手术的最小接台间隔（分钟）
INSERT INTO `sys_config` (`config_id`, `config_name`, `config_key`, `config_value`, `config_type`, `is_system`, `remark`,
                          `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000655001, '手术接台间隔·同一人（分钟）', 'operation.person.handover.minutes', '45', 1, 1,
       '同一主刀/助手/麻醉/巡回/洗手相邻两台之间至少要留的分钟数；0-不校验。跨楼转运需更久时可调大',
       'sql655', '2026-12-24 11:00:00', 'sql655', '2026-12-24 11:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_config` WHERE `config_key` = 'operation.person.handover.minutes');

-- 2) 同一手术间相邻两台的最小清场周转（分钟）
INSERT INTO `sys_config` (`config_id`, `config_name`, `config_key`, `config_value`, `config_type`, `is_system`, `remark`,
                          `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000655002, '手术接台间隔·同一手术间（分钟）', 'operation.room.turnover.minutes', '60', 1, 1,
       '同一手术间相邻两台之间至少要留的分钟数（撤台+清洁消毒+层流自净+器械更换）；0-不校验。急诊台不套此间隔',
       'sql655', '2026-12-24 11:00:00', 'sql655', '2026-12-24 11:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_config` WHERE `config_key` = 'operation.room.turnover.minutes');

COMMIT;

-- =====================================================================
-- 回查（期望 2 行：person 45 / room 60）
-- =====================================================================
-- SELECT config_key, config_name, config_value, is_system FROM sys_config
--  WHERE config_key LIKE 'operation.%' ORDER BY config_key;
--
-- 存量已排台次（如 2026-12-24 严吉邦 11:00/11:25/11:50 三台 0 间隔）不会被本参数自动修正，
-- 需要排台人按新规则重排：
-- SELECT o.apply_no, o.surgeon_id, o.operation_room, o.planned_start_time, o.planned_end_time, o.operation_status
--   FROM biz_operation_apply o
--  WHERE o.surgeon_id = 897001113 AND o.planned_start_time >= '2026-12-24 00:00:00'
--  ORDER BY o.planned_start_time;
