-- 630-系统管理员历史业务待办收口.sql
-- 背景：628/629 已把「业务待办兜底 / 圈人」里的系统管理员摘掉，新产生的待办不再发给 admin。
--       但历史上误派到 admin 名下的行还挂着「未办结」，站内信角标照旧计数，
--       点「处理」又因 admin 只持 portal:messages:view（无 portal:messages:edit）返回 403。
-- 处置：admin（sys_user.emp_id=1；sys_message.receiver_id 存的是员工ID）名下未办结的历史业务消息
--       统一置为 2-已关闭 + 已读；保留原始行不做物理删除（审计留档）。
-- 口径：未办结 = handle_status IS NULL 或 = 0（早期行没写值，近期行显式写 0，两种都要收）。
-- 幂等：可重复执行，只影响仍是「未办结」的行。
-- 回滚：见 sys_message_admin_bak_20261225 快照表（message_id + 原 handle_status/read_status/read_time）。

CREATE TABLE IF NOT EXISTS sys_message_admin_bak_20261225 (
    message_id    BIGINT      NOT NULL,
    handle_status TINYINT     NULL,
    read_status   TINYINT     NULL,
    read_time     DATETIME    NULL,
    PRIMARY KEY (message_id)
);

INSERT IGNORE INTO sys_message_admin_bak_20261225 (message_id, handle_status, read_status, read_time)
SELECT m.message_id, m.handle_status, m.read_status, m.read_time
  FROM sys_message m
 WHERE m.receiver_id = 1
   AND (COALESCE(m.handle_status, 0) = 0 OR m.read_status = 0);

UPDATE sys_message
   SET handle_status = 2,
       read_status   = 1,
       read_time     = NOW(),
       update_time   = NOW(),
       update_by     = '历史误派收口'
 WHERE receiver_id = 1
   AND COALESCE(handle_status, 0) = 0;

-- 已办结但仍未读的历史行（角标只为未读计数）：一并置读，行本身不动
UPDATE sys_message
   SET read_status = 1,
       read_time   = NOW(),
       update_time = NOW(),
       update_by   = '历史误派收口'
 WHERE receiver_id = 1
   AND read_status = 0;
