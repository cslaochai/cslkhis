-- 694 统一待办收口：结果通知型摘出待办池 + 同一业务对象的重复催办合并
-- 背景：盘点 sys_message 时按 IFNULL(handle_status,0)=0 统计出 29,780 条「未办结」，
--   拆开看只有 1,984 条是 handle_status=0 的真待办，其余 27,799 条本来就是 NULL（通知型，从未进待办池）。
--   真待办里又分两类不该占待办池的：
--   1) 结果通知被当成待办发（处方审核意见、检查/检验报告、会诊已接诊/已完成、医嘱已提醒、
--      预约成功/改约、支付成功、患者已收治入院）——它们只需「已读」，不该占待办池；
--   2) 同一 (biz_type, biz_id) 周期催办时每天新发一条，从不清旧条（op-count 12 台手术发出 693 条，
--      emr-correction 1 份病历发出 61 条），待办列表被同一条事刷屏。
-- 口径：通知型置 handle_status=NULL（前端 UnifiedTodoView 对 NULL 显示「—」，只按 read_status 计未读）；
--       重复催办保留同一对象最新一条，其余置 handle_status=2（已关闭），不回写业务表。
-- 回滚：快照表 sys_message_todo_bak_20261225 保存本次涉及的全部行（message_id + 原 handle_status）。
-- 幂等：A 段只匹配 handle_status=0 且标题为结果告知的消息，重跑 0 行；B 段重跑时已无重复，0 行。
-- ⚠ 执行记录（2026-12-25）：首次执行时 B 段用的是 IFNULL(handle_status,0)=0，把 12,877 条通知型
--   NULL 也当成重复待办置成了 2。已按快照全量回滚 handle_status，再用下面「只认 handle_status=0」
--   的版本重跑（实际合并 1,618 条），复核后待办 = 499。本文件正文已是修正版，可直接重放。

DROP TABLE IF EXISTS sys_message_todo_bak_20261225;
CREATE TABLE sys_message_todo_bak_20261225 AS
SELECT * FROM sys_message WHERE IFNULL(handle_status, 0) = 0;

-- A 段：结果通知型 → NULL（通知型口径）
UPDATE sys_message SET handle_status = NULL
 WHERE handle_status = 0 AND biz_type = 'drugaudit' AND title LIKE '处方审核结果%';

UPDATE sys_message SET handle_status = NULL
 WHERE handle_status = 0 AND biz_type IN ('report', 'inspection');

UPDATE sys_message SET handle_status = NULL
 WHERE handle_status = 0 AND biz_type = 'consult'
   AND (title LIKE '会诊已接诊%' OR title LIKE '会诊已完成%');

UPDATE sys_message SET handle_status = NULL
 WHERE handle_status = 0 AND biz_type = 'inpat-order' AND title LIKE '住院医嘱提醒%';

UPDATE sys_message SET handle_status = NULL
 WHERE handle_status = 0 AND biz_type = 'appointment'
   AND (title LIKE '检查预约成功%' OR title LIKE '检查改约%');

UPDATE sys_message SET handle_status = NULL
 WHERE handle_status = 0 AND biz_type = 'pay' AND title LIKE '支付成功%';

UPDATE sys_message SET handle_status = NULL
 WHERE handle_status = 0 AND biz_type = 'admit' AND title LIKE '患者已收治入院%';

-- B 段：同一业务对象的重复催办，只保留最新一条（务必只认 handle_status = 0，
--       通知型 NULL 不是待办，不能被这一步合并掉）
DROP TABLE IF EXISTS tmp_todo_keep_20261225;
CREATE TABLE tmp_todo_keep_20261225 AS
SELECT message_id FROM (
  SELECT message_id, ROW_NUMBER() OVER (PARTITION BY biz_type, biz_id ORDER BY message_id DESC) rn
    FROM sys_message WHERE handle_status = 0
) x WHERE x.rn > 1;

UPDATE sys_message m JOIN tmp_todo_keep_20261225 k ON k.message_id = m.message_id
   SET m.handle_status = 2
 WHERE m.handle_status = 0;

DROP TABLE tmp_todo_keep_20261225;
