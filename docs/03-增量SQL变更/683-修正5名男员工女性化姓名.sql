-- 680 - 修正 5 名男员工的女性化姓名（姓名与性别倒挂）
-- 起因：员工名册里有 5 名性别=1（男）的员工，姓名只由女性专属用字构成，界面上"男医生叫邓雪、李慧、王蓉"很别扭。
-- 判定口径：用 simlab 造名男女字库（PersonaFactory 男池 197 字 / 女池 135 字）取"专属字"逐字比对，
--           男性且不含任何男性专属字、只含女性专属字 → 判倒挂。全库 2431 名员工里命中 7 条，
--           其中 姚清安、蒋清楷 的"清"是男女通用字（清和/清源/清扬 都是男名），保留不改，实改 5 条。
-- 改名口径：登录名 = 姓名全拼（全库唯一、不带数字后缀）；拼音能复用的直接复用，不另起登录名。
--           李慧→李辉（lihui）、王蓉→王荣（wangrong）登录名不变；邓雪→邓学军、彭秀→彭浩、邓颖→邓卫平 登录名跟着换。
-- 同步范围：主数据 + 账号 + 证书类 + 业务单据里的人员姓名快照。
--           历史留痕表（*_log / sys_audit_log / sys_login_log / bak_*）不改——那是当时的记录，改了等于篡改。
-- 影响行数：sys_employee 5、sys_user 5、biz_triage_record 16、biz_nursing_record 82、biz_nursing_assessment 5。
-- 回滚：workspace/_fix_gender_names_undo.json 存了逐行 表/主键/列/旧值，按需反向更新即可。

-- 1) 员工主数据
UPDATE sys_employee SET emp_name = '邓学军' WHERE id = 2132732688245796866 AND emp_name = '邓雪';
UPDATE sys_employee SET emp_name = '李辉'   WHERE id = 2132732693866164226 AND emp_name = '李慧';
UPDATE sys_employee SET emp_name = '王荣'   WHERE id = 2132732706780426242 AND emp_name = '王蓉';
UPDATE sys_employee SET emp_name = '彭浩'   WHERE id = 2132732718243459074 AND emp_name = '彭秀';
UPDATE sys_employee SET emp_name = '邓卫平' WHERE id = 2132732725029842945 AND emp_name = '邓颖';

-- 2) 账号（登录名按新姓名全拼重算；李慧/王蓉 两位拼音不变，不动 user_name）
UPDATE sys_user SET real_name = '邓学军', user_name = 'dengxuejun'  WHERE id = 2132732688245796868;
UPDATE sys_user SET real_name = '李辉'                              WHERE id = 2132732693929078787;
UPDATE sys_user SET real_name = '王荣'                              WHERE id = 2132732706780426244;
UPDATE sys_user SET real_name = '彭浩',   user_name = 'penghao'     WHERE id = 2132732718243459076;
UPDATE sys_user SET real_name = '邓卫平', user_name = 'dengweiping' WHERE id = 2132732725096951809;

-- 3) 业务单据里的人员姓名快照（按旧姓等值改；这 5 人没有签发过证书，sys_sign_cert / sys_sign_ca_apply 无行）
UPDATE biz_triage_record      SET triage_nurse_name   = '邓学军' WHERE triage_nurse_name = '邓雪';
UPDATE biz_triage_record      SET triage_nurse_name   = '彭浩'   WHERE triage_nurse_name = '彭秀';
UPDATE biz_nursing_record     SET nurse_name          = '王荣'   WHERE nurse_name = '王蓉';
UPDATE biz_nursing_assessment SET assess_nurse_name   = '王荣'   WHERE assess_nurse_name = '王蓉';
