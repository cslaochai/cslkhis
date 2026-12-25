-- =====================================================================
-- 622 公卫上报停用传染病档位 + 清理验证夹具病历 + 成人手足口病归感染科
--
-- 背景：
--   1) 传染病（1）档位在公卫台账里能选，选了也照建一张上报行，与传染病报告卡
--      重复承接同一病例（那张卡带乙/丙类时限倒计时与疾控直报口径）。停用该档位，
--      历史行保留（字典行只置 status=0，label 仍可取，历史详情不会变空白）。
--   2) biz_medical_record 里残留 3 条验证夹具（患者名/诊断名带 G4VERIFY、验证），
--      regist_id 指向的挂号行不存在，属孤立垃圾行。
--   3) 手足口病（B08.4）85 条全挂在小儿内科，其中 34 条患者年龄 >14 岁。
--      小儿内科只接诊 ≤14 岁，成人手足口病应归感染科门诊。本次把这 34 条的
--      病历/挂号/报卡三处科室与医师一起改到感染科（医师取该科主治/副主任，
--      按病历 id 哈希轮转，保证重放结果一致）；诊断、日期、金额、号源凭证均不动。
--
-- 可重放：各段均带 WHERE 条件，重放不重复改；第 2 段软删后第二次跑命中 0 行。
-- 所属：docs/03-增量SQL变更/
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 公卫上报停用「传染病」档位（1）
--    字典行保留，只停用；历史行的类型文案仍能取到。
-- ---------------------------------------------------------------------
UPDATE sys_dict_data
SET status      = 0,
    update_by   = 'admin',
    update_time = NOW()
WHERE dict_type = 'his_ph_report_type'
  AND dict_value = '1'
  AND status = 1;

-- 字典缓存按类型整块存（sys:dict:his_ph_report_type，TTL 24h）。
-- 本档位停用不影响任何读取（getDicDataLabel 不过滤 status），这里只清一次缓存
-- 让后台字典管理页立刻看到停用态。

-- ---------------------------------------------------------------------
-- 2. 清理验证夹具病历（3 条）
--    2101516032853229570 陈张伟「自动化验证用夹具诊断」
--    890000000000000002  G4VERIFY-0002「验证诊断」J18.9
--    890000000000000001  G4VERIFY-0001「验证诊断」J18.9
--    三条的 regist_id 在 biz_appoint_info 里都没有对应挂号行。
-- ---------------------------------------------------------------------
UPDATE biz_medical_record
SET del_flag    = 1,
    update_by   = 'admin',
    update_time = NOW()
WHERE del_flag = 0
  AND id IN (890000000000000001, 890000000000000002, 2101516032853229570)
  AND (diagnosis LIKE '%验证%' OR diagnosis LIKE '%VERIFY%');

-- ---------------------------------------------------------------------
-- 3. 成人（>14 岁）手足口病：小儿内科 → 感染科
--    科室：小儿内科 19580026 → 感染科 19580099
--    医师：蔡凯武(201) / 李奕德(201) / 张军刚(201)，按病历 id 哈希三选一
--    同步范围：病历 biz_medical_record、挂号 biz_appoint_info、报卡 biz_infectious_report
-- ---------------------------------------------------------------------
UPDATE biz_medical_record mr
    JOIN biz_appoint_info ai ON ai.id = mr.regist_id
SET mr.dept_id     = 19580099,
    mr.dept_name   = '感染科',
    mr.doctor_id   = ELT(MOD(CRC32(mr.id), 3) + 1,
                         8999000000000100125, 8999000000000100124, 8999000000000100126),
    mr.doctor_name = ELT(MOD(CRC32(mr.id), 3) + 1, '蔡凯武', '李奕德', '张军刚'),
    ai.dept_id     = 19580099,
    ai.dept_name   = '感染科',
    ai.doctor_id   = ELT(MOD(CRC32(mr.id), 3) + 1,
                         8999000000000100125, 8999000000000100124, 8999000000000100126),
    ai.doctor_name = ELT(MOD(CRC32(mr.id), 3) + 1, '蔡凯武', '李奕德', '张军刚')
WHERE mr.del_flag = 0
  AND mr.diagnosis_code LIKE 'B08.4%'
  AND mr.age > 14
  AND mr.dept_id = 19580026;

-- 报卡的科室/填卡医生是快照，跟病历同一映射
UPDATE biz_infectious_report ir
    JOIN biz_medical_record mr ON mr.regist_id = ir.regist_id AND mr.del_flag = 0
SET ir.visit_dept_id   = 19580099,
    ir.visit_dept_name = '感染科',
    ir.report_by       = ELT(MOD(CRC32(mr.id), 3) + 1,
                             8999000000000100125, 8999000000000100124, 8999000000000100126),
    ir.report_by_name  = ELT(MOD(CRC32(mr.id), 3) + 1, '蔡凯武', '李奕德', '张军刚')
WHERE ir.del_flag = 0
  AND mr.diagnosis_code LIKE 'B08.4%'
  AND mr.age > 14;
