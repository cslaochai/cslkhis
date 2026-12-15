-- ============================================================================
-- 509-专项质控数据修正（单病种病例补费用/住院日·清理验证病种）
-- 背景：早期联调手工造的 12 条病例只写了姓名/诊断，total_amount 为空、inpatient_days=1~2，
--       病种指标页因此出现「¥0.00 / 平均住院日 1」这类不像真实业务的数；且 SDTEST-J18 是验证病种。
-- 处理：按各病种真实住院区间回填金额与住院日；把这些行退回「待质控」重走质控；
--       验证病种软删（del_flag=1），不再进病种目录与指标口径。
-- 可重复执行：按 case_no 定点更新。
-- ============================================================================

-- ---------- 1. 蛛网膜下腔出血（SD-I60）：介入/开颅，14~21 天，7~13 万；1 例抢救无效死亡 ----------
UPDATE biz_single_disease_case SET inpatient_days = 16, total_amount = 86500.00, curative_effect = 1 WHERE case_no = 'SD2026121300005';
UPDATE biz_single_disease_case SET inpatient_days = 18, total_amount = 112400.00, curative_effect = 1 WHERE case_no = 'SD2026121300006';
UPDATE biz_single_disease_case SET inpatient_days = 14, total_amount = 78400.00, curative_effect = 1 WHERE case_no = 'SD2026121300007';
UPDATE biz_single_disease_case SET inpatient_days = 21, total_amount = 129800.00, curative_effect = 1 WHERE case_no = 'SD2026121300008';
UPDATE biz_single_disease_case SET inpatient_days = 3, total_amount = 46800.00, curative_effect = 4 WHERE case_no = 'SD2026121300009';
UPDATE biz_single_disease_case SET inpatient_days = 15, total_amount = 92800.00, curative_effect = 1 WHERE case_no = 'SD2026121300010';
UPDATE biz_single_disease_case SET inpatient_days = 17, total_amount = 101200.00, curative_effect = 1 WHERE case_no = 'SD2026121300011';

-- ---------- 2. 社区获得性肺炎（SD-J18）：6~10 天，0.7~1.6 万 ----------
UPDATE biz_single_disease_case SET inpatient_days = 8, total_amount = 9860.00, curative_effect = 2 WHERE case_no = 'SD2026121300001';
UPDATE biz_single_disease_case SET inpatient_days = 7, total_amount = 8420.00, curative_effect = 1 WHERE case_no = 'SD2026121300002';
UPDATE biz_single_disease_case SET inpatient_days = 7, total_amount = 7650.00, curative_effect = 1 WHERE case_no = 'SD2026121300003';
UPDATE biz_single_disease_case SET inpatient_days = 9, total_amount = 15630.00, curative_effect = 2 WHERE case_no = 'SD2026121300004';

-- ---------- 3. 颅脑损伤（SD-S06）：保守治疗 11 天 ----------
UPDATE biz_single_disease_case SET inpatient_days = 11, total_amount = 42300.00, curative_effect = 1 WHERE case_no = 'SD2026121300012';

-- ---------- 4. 金额补齐后，原先「费用缺失」的质控结论作废，退回待质控 ----------
UPDATE biz_single_disease_case
SET qc_status = 0, qc_issues = NULL
WHERE del_flag = 0 AND qc_issues = '住院总费用缺失或非法';

-- ---------- 5. 验证病种 SDTEST-J18 软删（联调用，不进正式病种目录） ----------
UPDATE sys_single_disease SET del_flag = 1 WHERE disease_code = 'SDTEST-J18' AND del_flag = 0;

-- ---------- 6. 联调遗留「UI验证-全髋置换路径」（停用态 + 1 条测试入径）一并软删 ----------
UPDATE biz_pathway_variance SET del_flag = 1
WHERE del_flag = 0 AND enroll_id IN (SELECT id FROM biz_pathway_enroll WHERE pathway_id = '2103376643757195266');
UPDATE biz_pathway_enroll SET del_flag = 1, status = 3, abort_reason = '联调数据清理'
WHERE del_flag = 0 AND pathway_id = '2103376643757195266';
UPDATE biz_pathway SET del_flag = 1 WHERE del_flag = 0 AND pathway_code = 'CPFX001';

-- ---------- 7. 疗效/死亡标志一致性 + 两个病种偏离真实住院区间的行 ----------
-- 死亡标志必须与疗效（4-死亡）同进同退，否则指标页会出现「治愈 100% + 死亡 100%」
UPDATE biz_single_disease_case SET death_flag = 0 WHERE case_no = 'SD2026121300004';
UPDATE biz_single_disease_case SET death_flag = 1 WHERE case_no = 'SD2026121300009';
UPDATE biz_single_disease_case SET death_flag = 0 WHERE case_no = 'SD2026121300012';
-- 细菌性肠道感染（SD-A04）：20 天/3.1 万偏离区间，按 7~9 天、0.6~0.9 万回填；一例未愈改为好转
UPDATE biz_single_disease_case SET inpatient_days = 9, total_amount = 8650.00 WHERE case_no = 'SD2026121300013';
UPDATE biz_single_disease_case SET inpatient_days = 7, total_amount = 6480.00, curative_effect = 2, death_flag = 0 WHERE case_no = 'SD2026121300014';

-- ---------- 8. 疗效分布打散：早期每个病种都是「治愈+好转」对半，指标页整列 50.0% 不像真实病种 ----------
UPDATE biz_single_disease_case SET curative_effect = 2 WHERE case_no IN
  ('SD2026121500057', 'SD2026121500013', 'SD2026121500031', 'SD2026121500051');
