-- 496-处方提交状态回填与上传目录下划线命名
-- 2026-12-14
-- 1) 存量回填：结诊已提交、但处方仍停在「草稿(1)」的行，推进到「已提交待审方(2)」。
--    根因是 recordSubmitDirect 只建草稿、结诊分支没有推进处方状态，导致药房/处方查询按
--    「已提交」过滤时一张都看不到（现象：患者像没开处方）。
UPDATE biz_prescription p
    JOIN biz_medical_record r ON r.id = p.record_id
SET p.prescription_status = 2,
    p.submit_time         = IFNULL(p.submit_time, r.submit_time)
WHERE p.prescription_status = 1
  AND r.record_status = 2;

-- 2) 上传目录统一小写下划线：examImage → exam_image、reportPdf → report_pdf、
--    erDutyPdf → er_duty_pdf、dischargeArchive → discharge_archive。
--    路径列存的是不带前导斜杠的相对路径（uploads/xxx/...），按前缀整体替换。
UPDATE biz_exam_image
SET file_url = REPLACE(file_url, 'uploads/examImage/', 'uploads/exam_image/')
WHERE file_url LIKE 'uploads/examImage/%';

UPDATE biz_laboratory_record
SET report_pdf_path = REPLACE(report_pdf_path, 'uploads/reportPdf/', 'uploads/report_pdf/')
WHERE report_pdf_path LIKE 'uploads/reportPdf/%';

UPDATE biz_inspection_record
SET report_pdf_path = REPLACE(report_pdf_path, 'uploads/reportPdf/', 'uploads/report_pdf/')
WHERE report_pdf_path LIKE 'uploads/reportPdf/%';

UPDATE biz_report
SET report_file_path = REPLACE(report_file_path, 'uploads/reportPdf/', 'uploads/report_pdf/')
WHERE report_file_path LIKE 'uploads/reportPdf/%';

UPDATE biz_medical_record
SET guide_pdf_path = REPLACE(guide_pdf_path, 'uploads/dischargeArchive/', 'uploads/discharge_archive/')
WHERE guide_pdf_path LIKE 'uploads/dischargeArchive/%';

UPDATE biz_medical_record
SET rx_pdf_path = REPLACE(rx_pdf_path, 'uploads/dischargeArchive/', 'uploads/discharge_archive/')
WHERE rx_pdf_path LIKE 'uploads/dischargeArchive/%';

UPDATE sys_attachment
SET file_path = REPLACE(file_path, 'uploads/examImage/', 'uploads/exam_image/')
WHERE file_path LIKE '%uploads/examImage/%';

UPDATE sys_attachment
SET file_path = REPLACE(file_path, 'uploads/reportPdf/', 'uploads/report_pdf/')
WHERE file_path LIKE '%uploads/reportPdf/%';