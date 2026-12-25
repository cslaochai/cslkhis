-- =====================================================================
-- 632-急诊类僵尸待办收口（按急诊单当前状态重放一次闭环）
-- ---------------------------------------------------------------------
-- 背景：closeEmergencyTodos 只在「接诊/留观/转住院/离院」这几个流转点被调用，
--   是 581 之后才补上的。581 之前流转的单据没打这个补丁，收件箱里留下大批
--   「请立即接诊 / 请复评 / 分诊升级」的待办，患者早已离院（biz_emergency.emergency_status=5）。
--   实测 2026-12-25：emg-wait 552 条、emg-reeval 7 条、emg-reeval-up 32 条、emg-obs 1 条
--   全部指向已终态（离院/死亡）的急诊单，属于假待办。
--
-- 口径（与 com.his.outpatient.service.impl.EmergencyServiceImpl#closeEmergencyTodos 一致）：
--   emg-wait / emg-reeval-up ：患者已被接诊(2/3) → 已处理(1)；已终态(4/5/6) → 已关闭(2)
--   emg-reeval               ：患者已离开候诊(>=2) → 已关闭(2)
--   emg-obs                  ：患者已不在留观(<>3)  → 已关闭(2)
--   急诊单查不到（孤儿消息）  ：已关闭(2)
--
-- 幂等：各批都带 handle_status=0 条件，重复执行影响 0 行。
-- 回滚：UPDATE sys_message m JOIN sys_message_emg_stale_bak_20261225 b
--          ON b.message_id = m.message_id
--        SET m.handle_status = b.handle_status, m.read_status = b.read_status;
-- =====================================================================

-- 快照（保留原 handle_status / read_status，便于回滚与留档）
-- 用 DROP + CREATE 而不是 IF NOT EXISTS：本文件在 dev 首跑时曾建成缺 read_status 的旧结构，
-- 留着 IF NOT EXISTS 会让后续机器静默沿用旧表、快照 INSERT 直接报列不存在。
DROP TABLE IF EXISTS sys_message_emg_stale_bak_20261225;
CREATE TABLE sys_message_emg_stale_bak_20261225 (
    message_id    BIGINT      NOT NULL PRIMARY KEY COMMENT '消息ID',
    biz_type      VARCHAR(64) NOT NULL COMMENT '业务类型',
    biz_id        BIGINT      NULL COMMENT '业务主键（急诊记录ID）',
    receiver_name VARCHAR(64) NULL COMMENT '收件人',
    handle_status INT         NULL COMMENT '收口前处理状态',
    read_status   INT         NULL COMMENT '收口前阅读状态',
    emg_status    INT         NULL COMMENT '急诊单当时状态',
    bak_time      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '快照时间'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '急诊类僵尸待办收口快照（632）';

INSERT IGNORE INTO sys_message_emg_stale_bak_20261225
    (message_id, biz_type, biz_id, receiver_name, handle_status, read_status, emg_status)
SELECT m.message_id, m.biz_type, m.biz_id, m.receiver_name, m.handle_status, m.read_status, e.emergency_status
FROM sys_message m
         LEFT JOIN biz_emergency e ON e.id = m.biz_id
WHERE m.handle_status = 0
  AND m.biz_type IN ('emg-wait', 'emg-reeval', 'emg-reeval-up', 'emg-obs');

-- 第一批：急诊单已终态（转住院/离院/死亡）→ 全部关闭
UPDATE sys_message m
    JOIN biz_emergency e ON e.id = m.biz_id
SET m.handle_status = 2
WHERE m.handle_status = 0
  AND m.biz_type IN ('emg-wait', 'emg-reeval', 'emg-reeval-up', 'emg-obs')
  AND e.emergency_status >= 4;

-- 第二批：患者已在诊治中/留观 —— 候诊催办与升级通知失效；复评催办同理（已不归分诊台）
UPDATE sys_message m
    JOIN biz_emergency e ON e.id = m.biz_id
SET m.handle_status = CASE WHEN m.biz_type = 'emg-reeval' THEN 2 ELSE 1 END
WHERE m.handle_status = 0
  AND m.biz_type IN ('emg-wait', 'emg-reeval', 'emg-reeval-up')
  AND e.emergency_status IN (2, 3);

-- 第三批：留观提醒只对「还在留观」有效
UPDATE sys_message m
    JOIN biz_emergency e ON e.id = m.biz_id
SET m.handle_status = 2
WHERE m.handle_status = 0
  AND m.biz_type = 'emg-obs'
  AND e.emergency_status <> 3;

-- 第四批：孤儿消息（急诊单已物理不存在）不能挂在那里
UPDATE sys_message m
    LEFT JOIN biz_emergency e ON e.id = m.biz_id
SET m.handle_status = 2
WHERE m.handle_status = 0
  AND m.biz_type IN ('emg-wait', 'emg-reeval', 'emg-reeval-up', 'emg-obs')
  AND e.id IS NULL;
