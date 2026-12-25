-- =====================================================================
-- 664 下线手术进度仿真节拍
-- ---------------------------------------------------------------------
-- HIS 不按计划时间自动伪造开台、收台；手术状态只能由护士站真实业务动作推进。
-- 应用代码已删除 OperationProgressAdvanceTrigger / advanceByPlan，本脚本清理开关。
-- =====================================================================

DELETE FROM `sys_config`
 WHERE `config_key` = 'operation.simulation.autoProgress';

COMMIT;

-- 回查：期望 0 行
-- SELECT COUNT(*) FROM sys_config WHERE config_key = 'operation.simulation.autoProgress';
