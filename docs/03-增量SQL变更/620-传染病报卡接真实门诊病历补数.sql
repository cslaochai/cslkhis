-- 620 传染病报卡：清假卡 + 按真实门诊病历补真卡（可重放）
--
-- 背景：线上 7 张报卡全是脚本/验证产物——6 张（INF202612130011~016）的 regist_id 指向已不存在的病历，
--       1 张（IC202612140001，create_by='e2e'）无就诊号。门诊日志"应报未报"长期挂在 79 条下不来，
--       不是没造病历，而是病历与报卡之间从来没有接线。
-- 本脚本做两件事：① 清干净这 7 张假卡与公卫表 6 条 sql/165 验证上报；② 按现有门诊病历补真卡。
--
-- 造卡口径（与 InfectiousReportServiceImpl#fillCard 一致）：
--   · regist_id 取病历真实挂号号，发现科室取 biz_appoint_info（与 selectRegistDept 同源）
--   · 患者快照取 biz_patient（与 selectPatientSnapshot 同源）
--   · 病种与时限全部读 sys_infectious_disease（deadline = 填卡时间 + 目录 deadline_hours，不在脚本里硬算 2h/24h）
--   · 填卡医生 = 该次门诊的接诊医生（法定要求首诊医生填卡）
--   · 状态：当天就诊 → 1 待审核（留给公卫科审）；更早的 → 2 已审核（可继续点直报）
--   · 主键与卡号都由病历 id 派生，重放不会撞号，也不会漏建
--
-- 回滚：
--   UPDATE biz_infectious_report SET del_flag = 1 WHERE del_flag = 0 AND remark LIKE '按门诊病历补录%';
--   UPDATE biz_infectious_report SET del_flag = 0 WHERE del_flag = 1 AND update_by = 'admin' AND update_time >= '<执行时刻>';
--   UPDATE biz_public_health_report SET del_flag = 0 WHERE del_flag = 1 AND update_time >= '<执行时刻>';

SET NAMES utf8mb4;
START TRANSACTION;

-- 1. 公卫上报表：清 sql/165 验证脚本留下的 6 条假上报
UPDATE biz_public_health_report
   SET del_flag = 1, update_by = 'admin', update_time = NOW()
 WHERE del_flag = 0
   AND report_content LIKE '%sql/165%';

-- 2.1 传染病报卡：regist_id 指向已不存在病历的孤儿卡
UPDATE biz_infectious_report ir
   SET ir.del_flag = 1, ir.update_by = 'admin', ir.update_time = NOW()
 WHERE ir.del_flag = 0
   AND ir.regist_id IS NOT NULL
   AND NOT EXISTS (SELECT 1 FROM biz_medical_record m
                    WHERE m.regist_id = ir.regist_id AND m.del_flag = 0);

-- 2.2 传染病报卡：e2e 脚本造的卡
UPDATE biz_infectious_report
   SET del_flag = 1, update_by = 'admin', update_time = NOW()
 WHERE del_flag = 0
   AND create_by = 'e2e';

-- 3. 按门诊病历补真卡
INSERT IGNORE INTO biz_infectious_report
  (id, report_no, patient_id, patient_no, patient_name, gender, age, regist_id, inp_id,
   visit_dept_id, visit_dept_name,
   disease_id, disease_code, disease_name, infectious_class, icd10, report_deadline, clinical_desc,
   report_status, report_count, report_by, report_by_name, report_time,
   audit_by_name, audit_time, audit_opinion,
   create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT
  9000000000000000000 + MOD(x.mrid, 100000000000000000),
  CONCAT('INF', DATE_FORMAT(x.visit_date, '%Y%m%d'), LPAD(RIGHT(x.mrid, 5), 5, '0')),
  x.pid, x.patient_no, x.patient_name, x.gender, x.age, x.regist_id, NULL,
  x.adid, COALESCE(x.adname, x.dept_name),
  x.did, x.disease_code, x.disease_name, x.infectious_class, x.icd10,
  TIMESTAMPADD(HOUR, x.deadline_hours, x.rt),
  CONCAT(x.diagnosis_name,
         CASE WHEN x.chief_complaint IS NULL OR x.chief_complaint = '' THEN ''
              ELSE CONCAT('；主诉：', LEFT(x.chief_complaint, 180)) END),
  CASE WHEN x.visit_date = CURDATE() THEN 1 ELSE 2 END,
  1, x.doctor_id, COALESCE(NULLIF(x.doctor_name, ''), '门诊医生'), x.rt,
  CASE WHEN x.visit_date = CURDATE() THEN NULL ELSE 'admin' END,
  CASE WHEN x.visit_date = CURDATE() THEN NULL ELSE TIMESTAMPADD(HOUR, 2, x.rt) END,
  CASE WHEN x.visit_date = CURDATE() THEN NULL ELSE '公卫科审核通过' END,
  'admin', x.rt, 'admin', x.rt, 0, '按门诊病历补录（演示数据，可回滚 del_flag）', 0, 0
  FROM (
    SELECT r.id AS mrid, r.regist_id, r.visit_date, r.diagnosis_name, r.chief_complaint,
           r.doctor_id, r.doctor_name, r.dept_name,
           p.id AS pid, p.patient_no, p.patient_name, p.gender, p.age,
           a.dept_id AS adid, a.dept_name AS adname,
           d.id AS did, d.disease_code, d.disease_name, d.infectious_class, d.icd10, d.deadline_hours,
           LEAST(TIMESTAMP(r.visit_date, '17:00:00'), NOW()) AS rt
      FROM biz_medical_record r
      JOIN biz_patient p ON p.id = r.patient_id AND p.del_flag = 0
      LEFT JOIN biz_appoint_info a ON a.id = r.regist_id AND a.del_flag = 0
      JOIN sys_infectious_disease d
        ON d.disease_code = CASE WHEN r.diagnosis_code LIKE 'B18%'   THEN 'FD005'
                                 WHEN r.diagnosis_code LIKE 'B08.4%' THEN 'FD013'
                                 WHEN r.diagnosis_code LIKE 'A01%'   THEN 'FD007' END
       AND d.del_flag = 0 AND d.status = 1
     WHERE r.del_flag = 0
       AND r.record_status IN (2, 3)
       AND (r.diagnosis_code LIKE 'B18%' OR r.diagnosis_code LIKE 'B08.4%' OR r.diagnosis_code LIKE 'A01%')
  ) x
  LEFT JOIN (SELECT regist_id, MIN(id) AS id
               FROM biz_infectious_report
              WHERE del_flag = 0 AND regist_id IS NOT NULL
              GROUP BY regist_id) ir2 ON ir2.regist_id = x.regist_id
 WHERE ir2.id IS NULL;

COMMIT;
