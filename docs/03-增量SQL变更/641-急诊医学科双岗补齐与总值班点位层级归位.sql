-- =====================================================================================
-- 641-急诊医学科双岗补齐与总值班点位层级归位
-- 日期：2026-12-23   环境：132 / hn_biz_his（开发库，已直接在库上执行并复核）
-- 主题：一次把「岗位—权限—排班—值守」四条线的一致性缺口收干净
--
-- 依据（真实医院做法，非本项目发明）：
--   ① 科室三线听班由科主任/主任医师/高年资副主任承担（山东省立医院值班制度；
--      黔东南州人民医院一线住院、二线主治、三线科主任）；
--   ② 急诊以急诊专业医师为主体，固定医师不少于在岗 75%，急诊科主任须副高以上
--      （中华医学会急诊医学分会《急诊科建设与管理指南》）；
--   ③ 急会诊 10 分钟内到位、院总值班由临床医技科室负责人轮值
--      （国家卫健委《医疗质量安全核心制度要点》）。
--   → 结论：临床科室主任「到急诊」但「不坐急诊台」；急诊医学科自己的主任与医生必须进急诊工作站。
--
-- 本次不做的事（有意为之，见第 ⑤ 段）：不批量删悬空按钮码、不动历史值守台账、不补未来三线排班。
-- =====================================================================================


-- ─────────────────────────────────────────────────────────────────────────────
-- ① 急诊医学科两位医生补「急诊医生」岗（双岗，不动 10037 / 10013 的授权）
--    周海永：急诊医学科主任（主任医师），原来只有 10037 科主任岗 —— 有接诊码没急诊工作站页面；
--    郑雅静：急诊医学科医生（主任医师），原来只有 10013 医生岗 —— 挂急诊科却只能看门诊。
--    修法：各加一条 role_id=8（10019 急诊医生）岗位，29606/29607 随角色自动到位。
--    不给 10037 / 10013 直接加 29606：那会把急诊台开给全院 53 位科主任 / 576 位医生。
--    备份：bak_emp_post_er_20261223（两人原有岗位行）
-- ─────────────────────────────────────────────────────────────────────────────
INSERT INTO sys_employee_post
  (id, employee_id, role_id, dept_id, is_primary, effective_date, grant_source, apply_id,
   create_by, create_by_id, create_time, update_by, update_by_id, update_time)
SELECT 9223122300000000001, 9301, 8, 19580048, 0, CURDATE(), 1, NULL,
       'audit-fix-20261223', 1, NOW(), 'audit-fix-20261223', 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 9301 AND role_id = 8);

INSERT INTO sys_employee_post
  (id, employee_id, role_id, dept_id, is_primary, effective_date, grant_source, apply_id,
   create_by, create_by_id, create_time, update_by, update_by_id, update_time)
SELECT 9223122300000000002, 8999000000000300503, 8, 19580048, 0, CURDATE(), 1, NULL,
       'audit-fix-20261223', 1, NOW(), 'audit-fix-20261223', 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_employee_post WHERE employee_id = 8999000000000300503 AND role_id = 8);


-- ─────────────────────────────────────────────────────────────────────────────
-- ② 周海永主岗归位：他此前只有 1 个岗位（10037）却 is_primary=0，
--    单岗非主岗会让「当前岗位」判定落到 null，顶栏岗位切换弹框显示异常。
-- ─────────────────────────────────────────────────────────────────────────────
UPDATE sys_employee_post SET is_primary = 1, update_by = 'audit-fix-20261223', update_time = NOW()
WHERE id = 2115806922723680258;


-- ─────────────────────────────────────────────────────────────────────────────
-- ③ 总值班点位层级归位：医疗/护理/行政/院领导 4 类总值班共 12 个点位被灌成 duty_level=1/2，
--    导致值班表把「科主任值院总值班」渲染成「一线·坐班」，看起来就像科主任在排一线驻守班。
--    口径（DutyPostServiceImpl#applyDutyLevel 已强制）：duty_scope≠临床科室的点位层级只能是
--    DutyLevelEnum.NONE(0)，且临床点位必须指定层级 —— 这批数据是 SQL 直接灌进去绕过服务校验的。
--    attend_mode 保持 3（留院值班），不动；层级由 biz_duty_type + leader_layer 表达。
--    备份：bak_duty_post_level_20261223（12 行原值）
-- ─────────────────────────────────────────────────────────────────────────────
UPDATE biz_duty_post SET duty_level = 0, update_by = 'audit-fix-20261223', update_time = NOW()
WHERE id IN (896740000000000201, 896740000000000202, 896740000000000203, 896740000000000204,
             896740000000000211, 896740000000000212, 896740000000000213, 896740000000000214,
             896740000000000221, 896740000000000222, 896740000000000223, 896740000000000224);

-- 复核：总值班点位应全部 duty_level=0 / attend_mode=3
-- SELECT duty_level, attend_mode, COUNT(*) FROM biz_duty_post
-- WHERE del_flag = 0 AND post_name LIKE '%总值班%' GROUP BY duty_level, attend_mode;   -- 期望 0 / 3


-- ─────────────────────────────────────────────────────────────────────────────
-- ④ 医生角色清掉「医嘱基础字典-新增/删除」两条死码（role 10013）
--    医嘱基础字典属信息科/医务科维护项，医生角色持有增删码属越权；且该页面未授给 10013，
--    码值永远不可达（fail-closed，删掉不影响任何已授页面）。
--    备份：bak_role_menu_orderdict_20261223（2 行）
-- ─────────────────────────────────────────────────────────────────────────────
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id AND r.role_code = '10013'
JOIN sys_menu m ON m.id = rm.menu_id AND m.permission IN ('ipd:orderDict:add', 'ipd:orderDict:delete');


-- ─────────────────────────────────────────────────────────────────────────────
-- ⑤ 全库一致性体检结论（2026-12-23，hn_biz_his）
--    审计脚本：workspace/_audit_all_consistency.mjs（可重跑，只读）
--
--    ✅ 已一致，无需处理
--     1) 有未来门诊班但缺 opd:doctorWorkstation:list 的医生：0 人（389 位出诊医生全部持码）
--     2) 在职员工无任何岗位：0 人；多岗位无主岗：0 人（周海永那条已由 ② 修掉）
--     3) 离职/停用员工仍有未来门诊班或值守班：0 行
--     4) 科室一线值守（duty_level=1，排除总值班）里的科主任：未来 0 行
--     5) 科室一线值守里的副高及以上：未来 0 行
--     6) 科室一线点位耗材式重复排班（沈春国 28 行）已于 640 号清退
--     7) 孤儿菜单（父节点已删）：0 条；无任何菜单的角色：0 个
--
--    ⏸ 观察不动（有依据）
--     8) 一线/二线/三线点位的「未来排班」几乎为空（一线 78 点仅 1 个有未来、二线 80 点 3 个、三线 78 点 1 个）：
--        这是月底才排下月的正常节奏，不是缺数据；历史 10-25～12-22 台账是满的。
--     9) 三线听班里职称低于副高的历史 980 行（35 人）：历史台账不改；未来由
--        DutyRosterServiceImpl#assertFirstLevelNotLeader 与三线资质口径在写入侧把关。
--    10) 一线值守里副高以上 458 行（历史）：同上，不改历史。
--    11) 56 条「拿到增改删码但对应列表页未授」：不能批量删 ——
--        其中 emr:correction:apply（病历更正-发起申请）这类是刻意的跨页动作（医生从住院医生站发起、
--        台账页只给病案室），删了会打断业务；逐条人工判，本轮只清掉明确越权的医嘱字典两条（第 ④ 段）。
--
--    ⏳ 待拍板
--    12) 急诊医学科 10019 现有 42 人（含两位主任医师），要不要把急诊科其余医生（如挂 10013 的门诊线）
--        也统一收进 10019，让「在哪个科」与「进哪个台」彻底对齐。
-- ─────────────────────────────────────────────────────────────────────────────


-- ⑥ 复核：两人岗位与急诊台权限
-- SELECT e.emp_name, r.role_code, r.role_name, p.is_primary
-- FROM sys_employee_post p JOIN sys_employee e ON e.id = p.employee_id
-- JOIN sys_role r ON r.id = p.role_id
-- WHERE e.emp_name IN ('周海永', '郑雅静') ORDER BY e.emp_name, r.role_code;
-- 期望：周海永 10037(主1) + 10019(0)；郑雅静 10013(主1) + 10019(0)
--
-- SELECT e.emp_name,
--        MAX(m.permission = 'opd:emergencyDoctor:list') er_page,
--        MAX(m.permission = 'opd:emergencyDoctor:edit') er_edit
-- FROM sys_employee e
-- JOIN sys_employee_post p ON p.employee_id = e.id
-- JOIN sys_role_menu rm ON rm.role_id = p.role_id
-- JOIN sys_menu m ON m.id = rm.menu_id AND m.del_flag = 0
-- WHERE e.emp_name IN ('周海永', '郑雅静') GROUP BY e.id, e.emp_name;
-- 期望：两人均 1 / 1
