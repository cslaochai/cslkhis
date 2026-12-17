-- 566-设备告警中心更名与系统处理人清空
-- 背景：
--   1) 「设备报警中心」统一叫「设备告警中心」（路由标题 + 两条同路由菜单，含大屏目录入口）。
--   2) 设备告警中心的「处理人」必须是真人：告警由 cssimlab 仿真项目的设备科岗位账号（李金信）登录后走
--      /iot/event/handle 接口闭环，处理人由 HIS 按登录人姓名落账。HIS 不再自动归档（alarm-auto-resolve-enabled 默认关），
--      提示级流水落库也不再写处理人。
--   历史行里系统自动闭环写入的 system:* / 「系统自动」/「系统（设备恢复…）」处理人统一清空（handle_by=NULL），
--   关闭原因仍保留在 handle_remark 里可查，不再在「处理人」列冒充一个处理人。
-- 影响：sys_menu 改 2 行；biz_iot_event 清空系统处理人（按 ts 月分区，逐分区更新）。
-- 执行后：sys_menu 名称变更如页面仍显示旧名，清权限缓存 his:perm:role:*（TTL 10 分钟）。

-- 1) 菜单更名（原地改，menu_key/permission/路由不动，避免断引用）
UPDATE sys_menu
SET menu_name = '设备告警中心',
    update_by = 'sql566',
    update_time = NOW()
WHERE id IN (3860000000000000101, 4510000000000000107);

-- 2) 清空系统自动处理人（含历史归档/点位撤除写入的 system:cleanup、system:pointRetired，
--    以及上一版脚本写入的中文「系统自动」）
UPDATE biz_iot_event
SET handle_by = NULL,
    handle_by_id = NULL
WHERE handle_by IN ('system:infoFlow', 'system:autoResolve', 'system:timeoutArchive',
                    'system:cleanup', 'system:pointRetired', '系统自动',
                    '系统（设备恢复）', '系统（设备恢复上报）', '系统（设备回执）');

-- 回查
-- SELECT id, menu_name, path FROM sys_menu WHERE id IN (3860000000000000101, 4510000000000000107);  -- 期望 2 行均为 设备告警中心
-- SELECT handle_by, COUNT(*) FROM biz_iot_event WHERE handle_by LIKE 'system:%' OR handle_by = '系统自动' GROUP BY handle_by;  -- 期望 0 行
