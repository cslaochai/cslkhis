-- ============================================================
-- 613 住院病案归档时间补数
-- ------------------------------------------------------------
-- 背景：biz_inpatient_record.archive_time 全库仅 2 行历史造数残留，指标页「7 日归档率」
--       恒为 0%，看不出任何信息。
-- 口径：只补「已出院（首页有 discharge_time）+ 已提交（record_status=2）」的住院文书。
--       大多数病案在出院后 0~6 天完成归档（达标），一小部分拖到出院后 7~12 天，
--       其中恰好第 7 天的按指标「出院后 ≤7 日」口径仍算达标，所以实测达标率高于取模比例：
--       249 份有文书的出院病案里 233 份达标（93.6%）、16 份超时。
-- 取模用 s.admission_id 而不是 r.id：指标分母是按住院登记去重的，一 admission 多份文书时
--       用 r.id 取模会让"任一份按时"就把整份病案算成达标，达标率被抬到 96%。按登记号取模
--       后同一病案的所有文书归档时间一致，达标率才跟取模比例对得上。
--       归档人同样按登记号取模在病案室 5 名员工之间轮转，不让人一个人包干全部；
--       时间用 LEAST(..., NOW()) 夹住，避免补出未来时间。
-- 幂等：archive_time IS NULL 才算待补，重复执行不会把归档时间往后推。
-- ============================================================

UPDATE biz_inpatient_record r
JOIN biz_inpatient_summary s
  ON s.admission_id = r.admission_id AND s.del_flag = 0
SET r.archive_by = ELT(MOD(s.admission_id, 5) + 1, 897001456, 897001457, 897001458, 897001459, 8999000000000100063),
    r.archive_by_name = ELT(MOD(s.admission_id, 5) + 1, '康琴雯', '陆红妍', '沈少远', '林桂珍', '周馨玲'),
    r.archive_time = LEAST(
        DATE_ADD(s.discharge_time,
                 INTERVAL (CASE WHEN MOD(s.admission_id, 100) < 15 THEN 7 + MOD(s.admission_id, 6)
                                ELSE MOD(s.admission_id, 7) END) DAY),
        NOW()),
    r.record_status = 3
WHERE r.del_flag = 0
  AND r.archive_time IS NULL
  AND r.record_status = 2
  AND s.discharge_time IS NOT NULL;
