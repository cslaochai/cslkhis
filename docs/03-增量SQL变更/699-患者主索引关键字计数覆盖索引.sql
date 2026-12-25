-- 699-患者主索引关键字计数覆盖索引.sql
-- 背景：biz_patient 29.4 万行，单行含 address / allergy_history 等宽列（data 86MB + idx 131MB）。
-- 患者主索引关键字搜索按四列 UNION COUNT：姓名 patient_name LIKE '%kw%'、病历号 patient_no kw%、电话 phone kw%、身份证 id_card kw%。
-- 后三列本有单列索引（uk_patient_no / idx_phone / idx_id_card），但语句恒带 del_flag = 0 与可选 merge_status = 0，
-- 优化器据此改挑 idx_patient_create 做 ref、再逐行过滤 LIKE，等于扫 14.5 万行宽行：
--   姓名分支 4727ms；身份证分支输入「4301」（湖南证号前缀，命中 96945 条）4935ms。
-- 两个覆盖索引把 del_flag、merge_status 收进尾列，配合 BizPatientMapper#countIndexPage 的 FORCE INDEX：
--   姓名 4727ms → 226~476ms，身份证 4935ms → 124~157ms（结果行数逐条一致）。
-- 病历号 / 电话两支本身就走 uk_patient_no / idx_phone 的 range（1~2ms），不加索引也不加 FORCE。

ALTER TABLE biz_patient
    ADD INDEX idx_empi_name (patient_name, del_flag, merge_status), ALGORITHM = INPLACE, LOCK = NONE;

ALTER TABLE biz_patient
    ADD INDEX idx_empi_idcard (id_card, del_flag, merge_status), ALGORITHM = INPLACE, LOCK = NONE;
