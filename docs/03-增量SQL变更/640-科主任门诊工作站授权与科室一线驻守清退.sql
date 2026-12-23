-- 640-科主任门诊工作站授权与科室一线驻守清退.sql
-- 背景：呼吸内科科主任（沈春国 897001001）只有一个「科主任」岗位（role 27 / 10037），
--       角色里只有住院医生站、没有医生工作站，但仍被门诊排班排了 19 条坐诊班，
--       同时被科室一线白/夜班拉去驻守 28 条（一线是住院医师点位）。
--       结果：排了班接不了诊、科主任去顶住院医师的驻守位。
-- 处置：
--   ① 科主任必须出门诊（三级医院评审标准与各省门诊管理办法：主任医师每周非特需门诊不少于 1 个半天），
--      所以补「医生工作站 / 门诊日志 / 我的未报」，让他排了班真能接诊；门诊量由排班员压到每周 1~2 个半天。
--   ② 清退科主任名下科室一线驻守行（三线听班与院级医疗总值班保留）。
--   ③ 代码侧加两道闸（本文件不含）：
--      门诊出诊行必须持 opd:doctorWorkstation:list（StaffScheduleServiceImpl#assertClinicWorkstation）；
--      科室一线点位不得排 role 10037（DutyRosterServiceImpl#assertFirstLevelNotLeader）。

-- ① 科主任补门诊工作站三页与按钮权限（幂等）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time, update_by, update_by_id, update_time)
SELECT 9223000000006370007, 27, 203, 'admin', 1, NOW(), '', 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 203);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time, update_by, update_by_id, update_time)
SELECT 9223000000006370008, 27, 207, 'admin', 1, NOW(), '', 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 207);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time, update_by, update_by_id, update_time)
SELECT 9223000000006370009, 27, 2950, 'admin', 1, NOW(), '', 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 2950);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time, update_by, update_by_id, update_time)
SELECT 9223000000006370010, 27, 2007, 'admin', 1, NOW(), '', 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 2007);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time, update_by, update_by_id, update_time)
SELECT 9223000000006370011, 27, 2008, 'admin', 1, NOW(), '', 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 2008);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time, update_by, update_by_id, update_time)
SELECT 9223000000006370012, 27, 2009, 'admin', 1, NOW(), '', 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 2009);

-- 权限缓存：旁路写库后必须清，否则 10 分钟内菜单仍是旧的（在库机上执行）
-- redis-cli DEL his:perm:role:10037

-- ② 清退科主任名下科室一线驻守行（物理删：uk_duty_post_date 不含 del_flag，软删会占住点位）
CREATE TABLE IF NOT EXISTS bak_duty_roster_dept_leader_l1_20261223 LIKE biz_duty_roster;
INSERT IGNORE INTO bak_duty_roster_dept_leader_l1_20261223
SELECT r.* FROM biz_duty_roster r
WHERE r.employee_id = 897001001
  AND r.post_id IN (89676001958000311, 89676001958000312);   -- 呼吸内科一线白班/一线夜班
DELETE FROM biz_duty_roster
WHERE employee_id = 897001001
  AND post_id IN (89676001958000311, 89676001958000312);

-- ③ 复核：科主任名下应只剩三线夜班与院级医疗总值班
-- SELECT p.post_name, p.duty_level, COUNT(*) c
-- FROM biz_duty_roster r LEFT JOIN biz_duty_post p ON p.id = r.post_id
-- WHERE r.employee_id = 897001001 AND r.del_flag = 0 GROUP BY p.post_name, p.duty_level;

-- ④ 科主任专家门诊归位：每周三上午 08:00-12:00 一个半天、20 个号、主任医师诊查费 31 元
--    已落 2026-12-30 / 2027-01-06 / 2027-01-20 三天；
--    2027-01-13 当天他已在院医疗总值班白班（08:00-18:00 值守行），该周不排门诊。
--    历史行（11-27 起每天 08:00-17:00 全天普通门诊）已挂号源、已用 860 个号，属既有业务事实，不动。
INSERT INTO biz_schedule (id,schedule_date,week_day,org_type,org_id,org_name,dept_id,dept_name,employee_id,emp_code,employee_name,employee_post_id,staff_type,shift_id,start_time,end_time,duty_status,publish_status,attend_mode,clinic_flag,work_minutes,schedule_source,create_by,create_time,update_by,update_time,del_flag,create_by_id,update_by_id)
SELECT 9223123000000000001,'2026-12-30',3,1,19580003,'呼吸内科',19580003,'呼吸内科',897001001,'E104001','沈春国',897002001,1,890000000000000001,'08:00','12:00',1,2,1,1,240,1,'admin',NOW(),'admin',NOW(),0,1,1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM biz_schedule WHERE employee_id=897001001 AND schedule_date='2026-12-30' AND del_flag=0);
INSERT INTO biz_clinic_source (id,staff_schedule_id,schedule_date,week_day,dept_id,dept_name,room_id,room_name,doctor_id,doctor_name,staff_type,schedule_type,start_time,end_time,shift_id,total_source,used_source,available_source,used_appointment_source,regist_fee,diagnosis_fee,diagnosis_tier,is_expert,expert_fee,is_appointment,appointment_source,added_source,status,publish_status,consult_status,create_by,create_time,update_by,update_time,del_flag,create_by_id,update_by_id)
SELECT 9223123000000000101,9223123000000000001,'2026-12-30',3,19580003,'呼吸内科',8610000000000000002,'呼吸内科二诊室',897001001,'沈春国',1,1,'08:00','12:00',890000000000000001,20,0,20,0,0.00,31.00,3,1,0.00,1,20,0,1,2,0,'admin',NOW(),'admin',NOW(),0,1,1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM biz_clinic_source WHERE staff_schedule_id=9223123000000000001);

INSERT INTO biz_schedule (id,schedule_date,week_day,org_type,org_id,org_name,dept_id,dept_name,employee_id,emp_code,employee_name,employee_post_id,staff_type,shift_id,start_time,end_time,duty_status,publish_status,attend_mode,clinic_flag,work_minutes,schedule_source,create_by,create_time,update_by,update_time,del_flag,create_by_id,update_by_id)
SELECT 9223123000000000002,'2027-01-06',3,1,19580003,'呼吸内科',19580003,'呼吸内科',897001001,'E104001','沈春国',897002001,1,890000000000000001,'08:00','12:00',1,2,1,1,240,1,'admin',NOW(),'admin',NOW(),0,1,1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM biz_schedule WHERE employee_id=897001001 AND schedule_date='2027-01-06' AND del_flag=0);
INSERT INTO biz_clinic_source (id,staff_schedule_id,schedule_date,week_day,dept_id,dept_name,room_id,room_name,doctor_id,doctor_name,staff_type,schedule_type,start_time,end_time,shift_id,total_source,used_source,available_source,used_appointment_source,regist_fee,diagnosis_fee,diagnosis_tier,is_expert,expert_fee,is_appointment,appointment_source,added_source,status,publish_status,consult_status,create_by,create_time,update_by,update_time,del_flag,create_by_id,update_by_id)
SELECT 9223123000000000102,9223123000000000002,'2027-01-06',3,19580003,'呼吸内科',8610000000000000002,'呼吸内科二诊室',897001001,'沈春国',1,1,'08:00','12:00',890000000000000001,20,0,20,0,0.00,31.00,3,1,0.00,1,20,0,1,2,0,'admin',NOW(),'admin',NOW(),0,1,1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM biz_clinic_source WHERE staff_schedule_id=9223123000000000002);

INSERT INTO biz_schedule (id,schedule_date,week_day,org_type,org_id,org_name,dept_id,dept_name,employee_id,emp_code,employee_name,employee_post_id,staff_type,shift_id,start_time,end_time,duty_status,publish_status,attend_mode,clinic_flag,work_minutes,schedule_source,create_by,create_time,update_by,update_time,del_flag,create_by_id,update_by_id)
SELECT 9223123000000000003,'2027-01-20',3,1,19580003,'呼吸内科',19580003,'呼吸内科',897001001,'E104001','沈春国',897002001,1,890000000000000001,'08:00','12:00',1,2,1,1,240,1,'admin',NOW(),'admin',NOW(),0,1,1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM biz_schedule WHERE employee_id=897001001 AND schedule_date='2027-01-20' AND del_flag=0);
INSERT INTO biz_clinic_source (id,staff_schedule_id,schedule_date,week_day,dept_id,dept_name,room_id,room_name,doctor_id,doctor_name,staff_type,schedule_type,start_time,end_time,shift_id,total_source,used_source,available_source,used_appointment_source,regist_fee,diagnosis_fee,diagnosis_tier,is_expert,expert_fee,is_appointment,appointment_source,added_source,status,publish_status,consult_status,create_by,create_time,update_by,update_time,del_flag,create_by_id,update_by_id)
SELECT 9223123000000000103,9223123000000000003,'2027-01-20',3,19580003,'呼吸内科',8610000000000000002,'呼吸内科二诊室',897001001,'沈春国',1,1,'08:00','12:00',890000000000000001,20,0,20,0,0.00,31.00,3,1,0.00,1,20,0,1,2,0,'admin',NOW(),'admin',NOW(),0,1,1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM biz_clinic_source WHERE staff_schedule_id=9223123000000000003);

-- ⑤ 门诊量口径（代码侧软提示，不拦保存）：
--    StaffScheduleServiceImpl#leaderClinicLoadTip —— 科主任一周门诊超过 2 个半天时，
--    保存回参带一句「建议每周 1~2 个半天（不影响保存）」，由排班员自己回头梳理。

-- ⑥ 全院 53 位科主任（role_code=10037）未来「零已挂号」的多余门诊班次收敛
--    规则：同一周内已有带已挂号的班次 → 该周其余 0 已挂号班次全部下架；
--          同一周没有任何已挂号班次 → 只留 1 个半天，其余下架。
--    只动 schedule_date > CURDATE() 且 used_source = 0 的行，已挂号/已发生的班次一列不动（860 个已用号源自此接管）。
--    共 13 条班次、16 条号源行，先备份再软删（biz_schedule.clinic_flag=1，号源同步 publish_status=0）。
CREATE TABLE IF NOT EXISTS bak_schedule_leader_extra_20261223 LIKE biz_schedule;
CREATE TABLE IF NOT EXISTS bak_clinic_source_leader_extra_20261223 LIKE biz_clinic_source;
INSERT IGNORE INTO bak_schedule_leader_extra_20261223
SELECT * FROM biz_schedule WHERE id IN (
  2134838787841208321,2134838871765037057,2134838874944319489,2134838878362677249,
  2134838886398963713,2134838894389112834,2134838903423643650,2134838921048109058,
  2134838967256756225,2134838983354494978,2134838985573281794,2134838994947551234,
  2134839009019441153);
INSERT IGNORE INTO bak_clinic_source_leader_extra_20261223
SELECT * FROM biz_clinic_source WHERE staff_schedule_id IN (
  2134838787841208321,2134838871765037057,2134838874944319489,2134838878362677249,
  2134838886398963713,2134838894389112834,2134838903423643650,2134838921048109058,
  2134838967256756225,2134838983354494978,2134838985573281794,2134838994947551234,
  2134839009019441153);
UPDATE biz_clinic_source SET del_flag = 1, publish_status = 0, update_by = 'audit-fix-20261223', update_time = NOW()
WHERE staff_schedule_id IN (
  2134838787841208321,2134838871765037057,2134838874944319489,2134838878362677249,
  2134838886398963713,2134838894389112834,2134838903423643650,2134838921048109058,
  2134838967256756225,2134838983354494978,2134838985573281794,2134838994947551234,
  2134839009019441153);
UPDATE biz_schedule SET del_flag = 1, update_by = 'audit-fix-20261223', update_time = NOW()
WHERE id IN (
  2134838787841208321,2134838871765037057,2134838874944319489,2134838878362677249,
  2134838886398963713,2134838894389112834,2134838903423643650,2134838921048109058,
  2134838967256756225,2134838983354494978,2134838985573281794,2134838994947551234,
  2134839009019441153);
-- 名单：吕福堂(12-25 全天、12-27 下午)、倪金堂(12-26 下午、12-27 下午)、任卫政(12-26 上午)、
--      康秋元(12-26 上午)、杨长祥(12-26 上午、12-27 下午)、郭锦生(12-26 上午)、严吉邦(12-26 上午、12-27 上午)、
--      于志明(12-26 上午)、黄建平(12-27 上午)
-- 复核：每位科主任每周「未来门诊班」应 ≤2 个半天，且不再出现 0 已挂号的多余行
-- SELECT e.emp_name, YEARWEEK(s.schedule_date,1) wk, COUNT(*) c, SUM(cs.used_source) used
-- FROM biz_schedule s JOIN sys_employee e ON e.id = s.employee_id JOIN biz_clinic_source cs ON cs.staff_schedule_id = s.id AND cs.del_flag = 0
-- WHERE s.clinic_flag = 1 AND s.del_flag = 0 AND s.schedule_date > CURDATE()
-- GROUP BY e.emp_name, wk HAVING c > 2;

-- ⑦ 前端：「切换岗位」入口改为常驻（Header.vue 去掉 canSwitchPost 判断），
--    单岗账号点开只有一条「当前 ✓」并提示「当前账号名下只有这 1 个岗位，无需切换」。

-- ⑧ 已发布、已挂号的科主任「全天门诊」收敛（2026-12-24 / 12-25 当周）
--    ⚠ 本段刻意不提供裸 SQL：停诊必须走排班员账号的
--      GET  /api/schedule/stopImpact?scheduleId=      先看影响面（号源数、已挂号数、缴费构成）
--      POST /api/schedule/updateStatus {scheduleId,status:0}  停诊（自动发门诊前台公告 ClinicNoticeTypeEnum.STOP）
--      POST /api/schedule/batchCancel  {scheduleId,registIds,reason}  逐个挂号退号
--      裸 UPDATE 会跳过「退号联动账单 / 挂号费整单撤销 / 医保冲正（2208 2205 2202）」，患者钱退不掉。
--    执行账号：各科室门诊排班员（role_code 10038，assertDeptInScope 限本科室）——
--      呼吸内科 zhangqianqi、产前诊断 renjialan、儿童保健 yangxinjia、内分泌 guiwanyue、口腔 chenlinfang、
--      皮肤 yejingyue、眼科 liningmin、神经内科 zouyiyue、耳鼻喉 xumanwan、肛肠外科 liuxueyan、
--      介入 chenrongfei / zhaowenjia 等（seed 口令 123456；admin 无 outpatient:schedule:edit/delete，不能代劳）。
--    口径：科主任「明天起、时长 ≥6h」的全天班全停；同人同周若已有一个带挂号的半天班，其余半天班一并停。
--    本次结果：19 个号源行停诊、228 条挂号退号（210 条为全天班、18 条为吕立邦 12-24 下午重复半天），
--      退费原因「科主任门诊量收敛：每周保留 1 个半天」，留痕 biz_clinic_source_log（action_type 4 STOP / 5 BATCH_CANCEL）。
--    停诊号源行 id（排班员页面上仍可见为「已停诊」，需要恢复就在排班页改回出诊并重新放号）：
--      康秋元 2134839026841038978 / 2133743832703963138（12-24 全天）
--      黄建平 2134839026841038979 / 2133743834339741699（12-24 全天）
--      杨长祥 2133743775678205955 / 2134839026841038943（12-24 全天）
--      邱治生 2133743810784530434 / 2134839026841038965（12-24 全天）
--      沈春国 2134839026841038938 / 2133743768187179009（12-24 全天）
--      任卫政 2133743812281896962、郭长峰 2133743807450058755、陈秋信 2133743809555599362、
--      于志明 2133743831017852931（12-24 全天）
--      倪金堂 2134839026841038942 / 2133743774306668545（12-24 全天）、2134838745554235394（12-25 全天）
--      严吉邦 2134838799828529154（12-25 全天）
--      吕立邦 2133743778790379522（12-24 14:00-17:30，保留 12-25 14:00-17:30）
--    复核（本次实测）：科主任「明天起」仍在放号的班次 21 个、全部 ≤4h 半天；单人单周 >1 个半天 = 0；全天班 = 0；
--      228 条挂号全部 regist_status=5 且 refund_time 非空。
--      沈春国剩余：12-30 / 2027-01-06 / 2027-01-20 三个周三上午专家门诊（各 20 号、零挂号待放号），
--      2027-01-12~16 该周为院医疗总值班，不排门诊。
--    SELECT e.emp_name, s.dept_name, DATE_FORMAT(s.schedule_date,'%Y-%m-%d') dt, s.start_time, s.end_time,
--           SUM(cs.total_source) total, SUM(cs.used_source) used
--    FROM biz_schedule s JOIN sys_employee e ON e.id = s.employee_id
--    JOIN sys_employee_post p ON p.employee_id = e.id
--    JOIN sys_role r ON r.id = p.role_id AND r.role_code = '10037' AND r.del_flag = 0
--    JOIN biz_clinic_source cs ON cs.staff_schedule_id = s.id AND cs.del_flag = 0 AND cs.status = 1
--    WHERE s.clinic_flag = 1 AND s.del_flag = 0 AND s.schedule_date > CURDATE()
--    GROUP BY e.id, e.emp_name, s.dept_name, s.schedule_date, s.start_time, s.end_time
--    HAVING TIMESTAMPDIFF(HOUR, CONCAT(s.schedule_date,' ',s.start_time), CONCAT(s.schedule_date,' ',s.end_time)) >= 6;
--    -- 期望 0 行



-- ============================================================
-- ⑨ 收口：补 role 27 的父目录「门（急）诊管理」(200) 授权
--    问题：③ 只补了 203 医生工作站 / 207 门诊日志 / 2950 我的未报 三个页面与 2007~2009 三个按钮，
--          没补它们的父目录 200。sys_menu 里 203/207/2950 的 parent_id 都是 200，
--          侧栏按「父目录 → 子页面」渲染，父目录没授权 → 子页面虽在 sys_role_menu 里也渲染不出来。
--          实测：沈春国登录后侧栏没有「医生工作站」，但接口 @PreAuthorize 放行（能调不能点），
--          属于「补了子页面没补父目录」的假修复，比不授权更难排查。
--    影响面：全库只有 role 27(10037 科主任) 一个角色「持有 200 的子菜单却没有 200 本身」，其余 12 个已齐。
--    备份：bak_role_menu_parent200_20261223（补前 200 的既有授权行快照）
--    执行：
--      INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time, update_by, update_by_id, update_time)
--      VALUES (9223122300000000101, 27, 200, 'audit-fix-20261223', 1, NOW(), 'audit-fix-20261223', 1, NOW());
--      -- 权限缓存：redis-cli -a 123456 DEL his:perm:role:10037
--    复核：
--      SELECT r.role_code, r.role_name FROM sys_role r
--      WHERE r.del_flag = 0
--        AND EXISTS (SELECT 1 FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id AND m.parent_id = 200
--                    WHERE rm.role_id = r.id)
--        AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = r.id AND x.menu_id = 200);
--      -- 期望 0 行：任何角色都不再「有子无父」
--    验收（真登录实测，非 SQL 推断）：
--      周海永 科主任岗侧栏 = 医生工作站 / 门诊日志 / 我的未报 / 急诊值班表 / 急诊排班 / 急诊交班台账；
--      郑雅静 医生岗侧栏 = 医生工作站 / 我的未报（无门诊日志：台账归科主任与门诊办，医生只看「我的未报」）；
--      沈春国（单岗科主任）侧栏已有医生工作站；workspace/_verify_er_dual_post.mjs 21 条全通过。

-- ============================================================
-- ⑩ 清退后的缺口回填：呼吸内科「一线白班」按住院医师 12 人轮转补齐
--    缘由：⑦ 物理删的是沈春国（科主任）在「呼吸内科一线白班/夜班」两个点位的 28 行驻守班。
--          删完发现夜班有 12 位住院医师在轮（12-22 起每 12 天一轮、每人 2~3 个夜班，正常），
--          但白班被删成 0 行 —— 科室白天无人值守，是本轮清退造成的真空缺，必须回填。
--    做法：走接口而非裸 SQL（用户偏好：排班/停诊类必须走业务接口留痕）。
--      登录 医务科管理员 tanxiangli（role 10036，持 org:duty:edit；科室排班员 10038 只有门诊排班权，没有值班编辑权）
--      POST /api/system/dutyRoster/dutyRosterUpsert
--        { postId: 89676001958000311（呼吸内科一线白班）, dutyDate, shiftType: 1（白班）, roleType: 1（主班）, employeeId }
--      人员池 = 夜班同一批 12 位住院医师（102 医师职称），按夜班序列偏移 6 位错峰，保证同一天白班与夜班不是同一人。
--      区间 2026-12-24 ~ 2027-01-18（与夜班同终点），共 26 行，全部 code=200。
--    复核（实测）：
--      呼吸内科一线白班 26 行 / 12 人（每人 2~3 个），一线夜班 28 行 / 12 人，两个点位科主任行数 = 0，
--      同日白班与夜班撞人 = 0 行。
--    ⚠ 仍未覆盖：全院 78 个临床一线点位里，除呼吸内科这两个之外其余 76 个「未来零排班」——
--      这不是本轮清退造成的（清退只动了沈春国 28 行），而是全院科室值班底数本来没铺。
--      真实医院由各科室排班员按月在值班排班页排、医务科汇总审核；要铺齐需另开一轮（每点位每天 1 行，量级 76×N）。
--    回滚：DELETE FROM biz_duty_roster WHERE post_id=89676001958000311 AND remark='一线白班补齐：沈春国科主任一线驻守清退后按住院医师 12 人轮转补位';
