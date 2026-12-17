-- 545 补录在院患者缺失的管床团队与首页主要诊断
-- 背景：急诊收治走 InpatientFacadeServiceImpl.admit（急诊没床位时的一条独立实现），
--       与入出院管理 InpatientServiceImpl.admit 两份逻辑漂移：漏了「按病区包床配置带出管床医师/责任护士」
--       和「首页草稿同时落一条入院主诊断」。结果 12-16 下午 ~ 12-17 经急诊收治的在院患者，
--       住院详情里管床团队 / 责任护士 / 诊断明细全空。代码已在 InpatientFacadeServiceImpl 补齐，
--       本文件把已落库的缺口按同一口径补上（只补没有「有效管床关系」且没有任何诊断的在院患者）。
--
-- 口径与 autoBindTeam / createSummaryDraft 完全一致：
--   主管医师   = 入院医生（admit_doctor_id），relation_type=1
--   主诊组长   = 该床包床医疗组 leader_id，与主管不是同一人才建，relation_type=2
--   责任护士   = 该床默认责任护士（sys_ward_nurse_bed，shift 0 优先），relation_type=1
--   入院主诊断 = seq_no=1、diag_type=1、icd_name 取 admit_diagnosis_name 否则 diagnosis、admit_condition=1、cc_level=NONE
--
-- id 用 8910 段（本文件专属），唯一键 (admission_id, relation_type, employee_id) / (admission_id, relation_type, nurse_id) 判重，
-- 每条 INSERT 都带 NOT EXISTS，可重复执行。

-- 1) 主管医师
INSERT INTO `biz_attending_relation`
(`id`, `admission_id`, `patient_id`, `patient_name`, `employee_id`, `employee_name`,
 `dept_id`, `dept_name`, `ward_id`, `bed_id`, `relation_type`, `status`,
 `effective_time`, `expire_time`, `create_by`, `create_time`, `update_by`, `update_time`,
 `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 891000000000000000
           + ROW_NUMBER() OVER (ORDER BY src.admission_id),
       src.admission_id, src.patient_id, src.patient_name, src.employee_id, src.employee_name,
       src.dept_id, src.dept_name, src.ward_id, src.bed_id, 1, 1,
       src.admit_time, NULL, '系统补录', NOW(), '系统补录', NOW(),
       0, src.remark, 1, 1
FROM (
    SELECT a.admission_id, a.patient_id, p.patient_name,
           a.admit_doctor_id AS employee_id, e.emp_name AS employee_name,
           a.dept_id, IFNULL(d.dept_name, '') AS dept_name, a.ward_id, IFNULL(a.bed_id, 0) AS bed_id,
           a.admit_time,
           CONCAT('补录：入院漏带出（病区包床配置：', IFNULL(mg.group_name, '未分组'), '）') AS remark
      FROM biz_admission a
      JOIN biz_patient p ON p.id = a.patient_id
      JOIN sys_employee e ON e.id = a.admit_doctor_id AND e.del_flag = 0
      LEFT JOIN sys_department d ON d.id = a.dept_id AND d.del_flag = 0
      LEFT JOIN sys_med_group_bed mgb ON mgb.bed_id = a.bed_id AND mgb.del_flag = 0 AND mgb.status = 1
      LEFT JOIN sys_med_group mg ON mg.id = mgb.group_id AND mg.del_flag = 0 AND mg.status = 1
     WHERE a.discharge_time IS NULL AND a.del_flag = 0
       AND a.admit_doctor_id IS NOT NULL AND a.admit_doctor_id <> 0
       AND NOT EXISTS (SELECT 1 FROM biz_attending_relation r
                        WHERE r.admission_id = a.admission_id AND r.del_flag = 0 AND r.status = 1)
) src
WHERE NOT EXISTS (SELECT 1 FROM biz_attending_relation r
                   WHERE r.admission_id = src.admission_id AND r.relation_type = 1 AND r.employee_id = src.employee_id);

-- 2) 主诊组长（包床医疗组主诊，与主管同一人时不重复建）
INSERT INTO `biz_attending_relation`
(`id`, `admission_id`, `patient_id`, `patient_name`, `employee_id`, `employee_name`,
 `dept_id`, `dept_name`, `ward_id`, `bed_id`, `relation_type`, `status`,
 `effective_time`, `expire_time`, `create_by`, `create_time`, `update_by`, `update_time`,
 `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 891000000000200000
           + ROW_NUMBER() OVER (ORDER BY src.admission_id),
       src.admission_id, src.patient_id, src.patient_name, src.employee_id, src.employee_name,
       src.dept_id, src.dept_name, src.ward_id, src.bed_id, 2, 1,
       src.admit_time, NULL, '系统补录', NOW(), '系统补录', NOW(),
       0, src.remark, 1, 1
FROM (
    SELECT a.admission_id, a.patient_id, p.patient_name,
           mg.leader_id AS employee_id, e.emp_name AS employee_name,
           a.dept_id, IFNULL(d.dept_name, '') AS dept_name, a.ward_id, IFNULL(a.bed_id, 0) AS bed_id,
           a.admit_time,
           CONCAT('补录：入院漏带出（病区包床配置：', IFNULL(mg.group_name, '未分组'), '）') AS remark
      FROM biz_admission a
      JOIN biz_patient p ON p.id = a.patient_id
      JOIN sys_med_group_bed mgb ON mgb.bed_id = a.bed_id AND mgb.del_flag = 0 AND mgb.status = 1
      JOIN sys_med_group mg ON mg.id = mgb.group_id AND mg.del_flag = 0 AND mg.status = 1
      JOIN sys_employee e ON e.id = mg.leader_id AND e.del_flag = 0
      LEFT JOIN sys_department d ON d.id = a.dept_id AND d.del_flag = 0
     WHERE a.discharge_time IS NULL AND a.del_flag = 0
       AND mg.leader_id IS NOT NULL AND mg.leader_id <> 0
       AND mg.leader_id <> IFNULL(a.admit_doctor_id, 0)
       AND NOT EXISTS (SELECT 1 FROM biz_attending_relation r
                        WHERE r.admission_id = a.admission_id AND r.relation_type = 2 AND r.del_flag = 0 AND r.status = 1)
) src
WHERE NOT EXISTS (SELECT 1 FROM biz_attending_relation r
                   WHERE r.admission_id = src.admission_id AND r.relation_type = 2 AND r.employee_id = src.employee_id);

-- 3) 责任护士（该床默认责任护士：shift 0 优先，其次白班、夜班）
INSERT INTO `biz_charge_nurse_relation`
(`id`, `admission_id`, `patient_id`, `patient_name`, `nurse_id`, `nurse_name`,
 `dept_id`, `dept_name`, `ward_id`, `bed_id`, `relation_type`, `status`,
 `effective_time`, `expire_time`, `create_by`, `create_time`, `update_by`, `update_time`,
 `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 891000000000400000
           + ROW_NUMBER() OVER (ORDER BY src.admission_id),
       src.admission_id, src.patient_id, src.patient_name, src.nurse_id, src.nurse_name,
       src.dept_id, src.dept_name, src.ward_id, src.bed_id, 1, 1,
       src.admit_time, NULL, '系统补录', NOW(), '系统补录', NOW(),
       0, src.remark, 1, 1
FROM (
    SELECT a.admission_id, a.patient_id, p.patient_name,
           nb.nurse_id, nb.nurse_name,
           a.dept_id, IFNULL(d.dept_name, '') AS dept_name, a.ward_id, IFNULL(a.bed_id, 0) AS bed_id,
           a.admit_time,
           CONCAT('补录：入院漏带出（病区包床配置：', IFNULL(mg.group_name, '未分组'), '）') AS remark
      FROM biz_admission a
      JOIN biz_patient p ON p.id = a.patient_id
      JOIN sys_ward_nurse_bed nb ON nb.id = (
           SELECT n.id FROM sys_ward_nurse_bed n
            WHERE n.bed_id = a.bed_id AND n.del_flag = 0 AND n.status = 1
            ORDER BY CASE n.shift WHEN 0 THEN 0 WHEN 1 THEN 1 ELSE 2 END, n.id LIMIT 1)
      LEFT JOIN sys_med_group_bed mgb ON mgb.bed_id = a.bed_id AND mgb.del_flag = 0 AND mgb.status = 1
      LEFT JOIN sys_med_group mg ON mg.id = mgb.group_id AND mg.del_flag = 0 AND mg.status = 1
      LEFT JOIN sys_department d ON d.id = a.dept_id AND d.del_flag = 0
     WHERE a.discharge_time IS NULL AND a.del_flag = 0
       AND NOT EXISTS (SELECT 1 FROM biz_charge_nurse_relation r
                        WHERE r.admission_id = a.admission_id AND r.del_flag = 0 AND r.status = 1)
) src
WHERE NOT EXISTS (SELECT 1 FROM biz_charge_nurse_relation r
                   WHERE r.admission_id = src.admission_id AND r.relation_type = 1 AND r.nurse_id = src.nurse_id);

-- 4) 首页主要诊断（在院且一条诊断明细都没有的）
INSERT INTO `biz_inpatient_diagnosis`
(`id`, `admission_id`, `seq_no`, `diag_type`, `icd_code`, `icd_name`,
 `admit_condition`, `cc_level`, `create_by`, `create_time`, `update_by`, `update_time`,
 `del_flag`, `create_by_id`, `update_by_id`)
SELECT 891000000000600000
           + ROW_NUMBER() OVER (ORDER BY src.admission_id),
       src.admission_id, 1, 1,
       NULLIF(IFNULL(src.admit_diagnosis_code, ''), ''),
       src.diag_name,
       1, 'NONE', '系统补录', NOW(), '系统补录', NOW(),
       0, 1, 1
FROM (
    SELECT a.admission_id, a.admit_diagnosis_code,
           COALESCE(NULLIF(a.admit_diagnosis_name, ''), NULLIF(a.diagnosis, '')) AS diag_name
      FROM biz_admission a
     WHERE a.discharge_time IS NULL AND a.del_flag = 0
       AND COALESCE(NULLIF(a.admit_diagnosis_name, ''), NULLIF(a.diagnosis, '')) IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM biz_inpatient_diagnosis d
                        WHERE d.admission_id = a.admission_id AND d.del_flag = 0)
) src;

-- 回查：三项应全部为 0
-- SELECT COUNT(*) AS no_team FROM biz_admission a
--   WHERE a.discharge_time IS NULL AND a.del_flag=0
--     AND NOT EXISTS (SELECT 1 FROM biz_attending_relation r WHERE r.admission_id=a.admission_id AND r.del_flag=0 AND r.status=1);
-- SELECT COUNT(*) AS no_nurse FROM biz_admission a
--   WHERE a.discharge_time IS NULL AND a.del_flag=0
--     AND NOT EXISTS (SELECT 1 FROM biz_charge_nurse_relation r WHERE r.admission_id=a.admission_id AND r.del_flag=0 AND r.status=1);
-- SELECT COUNT(*) AS no_diag FROM biz_admission a
--   WHERE a.discharge_time IS NULL AND a.del_flag=0
--     AND NOT EXISTS (SELECT 1 FROM biz_inpatient_diagnosis d WHERE d.admission_id=a.admission_id AND d.del_flag=0);