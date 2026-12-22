-- 628-临床待办不再兜底给系统管理员（急诊候诊/复评/留观、手术器械清点、器械包回收）
-- 背景（三处叠加，全部落到 admin 收件箱）：
--   ① sys_config 的 emergency.wait_fallback_receiver 铺底值是 admin，急诊三条待办在科室侧
--      解析不到当班人时全落到超管；
--   ② 手术器械清点、CSSD 器械包回收「排台/科室没指定人」时按权限码圈收件人，走的是
--      listEmployeesByPermission，没排除超管角色。超管为应急处置持业务权限码（sql/412），
--      于是被当成手术室护士/供应室岗位一起收信（实测近 30 天 op-count 给 admin 发了 50 条）；
--   ③ 超管只有 portal:messages:view，没有 portal:messages:edit，
--      收到也点不动「办结」（/system/message/closeTodo 直接 403「没有权限访问」）。
-- 代码侧已同步修：
--   EmergencyServiceImpl#escalateReevalOne 补「当日总值班」一级（与候诊/留观同阶梯），
--   EmergencyServiceImpl#fallbackReceiver 解析出的人若挂系统管理员角色（10012）→ 本轮不发并告警；
--   OperationApplyServiceImpl#sendCountTodo、CssdServiceImpl#sendRecycleTodo
--   改用 listEmployeesByPermissionExcludingRole(..., '10012')。
-- 本文件只做两件事：把兜底配置从 admin 清空；把超管名下已经挂着的这批待办按「已关闭」收口。
-- 业务事实仍在急诊/手术/CSSD 各台账里，这里清的是收件箱条目，不动任何业务单据。

-- 一、兜底接收人不再指向超管（只改值仍是 admin 的行，可重复执行）
UPDATE `sys_config`
   SET `config_value` = '',
       `remark`      = '填急诊台负责人登录名；留空则由当日总值班兜底；系统管理员账号会被拒绝',
       `update_time` = NOW()
 WHERE `config_key` = 'emergency.wait_fallback_receiver'
   AND `config_value` = 'admin';

-- 二、超管名下未办结的这批业务待办 → 已关闭（handle_status 0-待处理 1-已处理 2-已关闭）
UPDATE `sys_message` m
  JOIN `sys_user` u ON u.`emp_id` = m.`receiver_id`
   SET m.`handle_status` = 2,
       m.`update_time`   = NOW()
 WHERE m.`handle_status` = 0
   AND u.`user_name` = 'admin'
   AND m.`biz_type` IN ('emg-wait', 'emg-reeval', 'emg-obs', 'op-count', 'cssd-recycle');

-- 核对：admin 名下这批待办应剩 0 条未办结
-- SELECT m.biz_type, COUNT(*) FROM sys_message m JOIN sys_user u ON u.emp_id = m.receiver_id
--  WHERE u.user_name = 'admin' AND m.handle_status = 0
--    AND m.biz_type IN ('emg-wait','emg-reeval','emg-obs','op-count','cssd-recycle')
--  GROUP BY m.biz_type;