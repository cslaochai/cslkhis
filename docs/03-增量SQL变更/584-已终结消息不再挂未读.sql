-- ============================================================
-- 584 已终结消息不再挂「未读」
--
-- 现象：周海永「全部消息」502 条、铃铛未读 691，其中大量是已经办完的事——
--       急诊分诊升级提醒状态「已关闭」、阅读状态还「未读」，一条条压在收件箱顶部。
--
-- 成因：closeTodoByBiz 只改 handle_status（0 待处理 → 1 已处理 / 2 已关闭），
--       不碰 read_status；业务闭环了，未读角标却永远清不掉。
--       代码侧已补：closeTodoByBiz 收口时同时置已读。
--       本脚本收口存量：handle_status 已是终态、却仍标未读的消息。
--
-- 不动：待处理(PENDING)的消息、通知型且确未被处理的消息——那些才是真要看的新提醒。
-- ============================================================

UPDATE `sys_message`
SET `read_status` = 1,
    `read_time`   = NOW()
WHERE `handle_status` IN (1, 2)
  AND `read_status` = 0;

-- 回查：期望 0
-- select count(*) from sys_message where handle_status in (1,2) and read_status = 0;
