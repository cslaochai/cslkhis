-- 613 抗菌处方权按职称封顶 · 手术审批两级分码
-- 依据与归口（本轮"按真实三甲医院归口复核"后的口径）：
--   抗菌《抗菌药物临床应用管理办法》（卫生部令第 84 号）第二十四条——
--     高级专业技术职务 → 特殊使用级；中级以上 → 限制使用级；初级 → 非限制使用级。
--     处方权由医疗机构在培训考核后授予，不是"谁填表谁决定"。
--   手术《医疗机构手术分级管理办法》第十六/十七条——
--     一~三级由科室手术分级管理工作小组（科主任）评估授权；三、四级逐项授权，
--     科室评估后由医务管理部门复核、医疗技术临床应用管理委员会批准。顺序固定：科室先、医务后。
-- 现状两处偏差：
--   1) 抗菌授权 upsert 只写职称快照，不校验级别上限：医士、副主任药师、职称为空的账号都拿到了处方权；
--   2) 手术审批一枚码 ipd:surgery:approve 同时授科主任(27)与医务科(26)，谁都能签任意级别，
--      且医务科可以在科主任未签的情况下直接放行四级手术。
-- 本次：
--   §1 代码侧同批改（AntibioticAuthRules / TransfusionRules / 两个 ServiceImpl / 一个 Controller），
--      新增授权按职称封顶；手术两级各持一码；输血 <800ml 的核准人须主治及以上医师。
--   §2 新增隐藏按钮码 ipd:surgery:approveDept（8930000000000000121）只授科主任 27。
--   §3 27 收回 ipd:surgery:approve（101），只留 26；两行按钮码 is_visible 归 0（不参与菜单树，同 612 做法）。
--   §4 存量越级抗菌授权作废（status=3 取消，保留审计痕迹，不物理删）。
-- 数据事实（改动前，dev 库）：
--   biz_antibiotic_auth 12 条，其中 4 条职称不满足授予条件：
--     任皓宁(101 医士, 1 级) / 超级管理员(302 副主任药师, 1 级) / 字段变更探针账号(空职称, 1 级) ×2
--   biz_operation_apply 待审 669 条全部 approval_level=1(待审批)，四级 112 条——
--     改后这 112 条必须科主任先签，医务科复核按钮才会出现（顺序校验在 approve()）。

-- ---------------------------------------------------------------------------
-- §1 代码侧（同批提交，不在本文件内）
-- ---------------------------------------------------------------------------
-- his-ms-pharmacy/.../support/AntibioticAuthRules.java        新增：职称 → 最高可授级别
-- his-ms-pharmacy/.../service/impl/AntibioticServiceImpl.java  authUpsert 新增分支校验职称上限
-- his-ms-operation/.../service/impl/OperationApplyServiceImpl.java
--     approve() 按码 + 按级别 + 按顺序校验；approvalGate/canDeptApprove/canMedicalApprove 改按码算
-- his-ms-operation/.../controller/OperationApplyController.java  审批端点放行两枚码
-- his-ms-medicaltech/.../support/TransfusionRules.java        新增 isSuperiorDoctorTitle（主治及以上医师）
-- his-ms-medicaltech/.../service/impl/TransfusionApplyServiceImpl.java
--     1 级核准人须主治及以上医师；列表 canApprove 同步（一次查职称逐行复用）
-- 停止使用：OperationRoleConst.CHIEF_DOCTOR_ROLE_CODE / MEDICAL_ADMIN_ROLE_CODE（改按码判，已删）

-- ---------------------------------------------------------------------------
-- §2 新增「手术审批-科主任」隐藏按钮码
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`,
                      `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`,
                      `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000121, '手术审批-科主任', 306, 10, 3, NULL, NULL, 'ipd.surgery:approveDept', NULL,
       'ipd:surgery:approveDept', 0, 1, 1, 0, 1, 'sql613', '2026-12-22 10:00:00',
       'sql613', '2026-12-22 10:00:00', 0, '科主任审本科一~三级（终审）；四级须科主任先签，再由医务科复核', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 8930000000000000121);

-- ---------------------------------------------------------------------------
-- §3 两级换码：27 科主任 → approveDept；医务科 26 独持 approve
-- ---------------------------------------------------------------------------
-- 两行都是按钮码，不该出现在菜单树（同 612 的 medtech:transfusion:audit*）
UPDATE sys_menu
SET is_visible = 0, update_by = 'sql613', update_time = '2026-12-22 10:00:00'
WHERE id IN (8930000000000000101, 8930000000000000121);

-- 101 的 remark 还原为它现在的真实职责（原写「科主任审本科一~三级，医务科审四级与例外」已被 121 接管前半句）
UPDATE sys_menu
SET remark = '医务科复核：只签四级手术，且须科主任已核准（613 起与 approveDept 分码）',
    update_by = 'sql613', update_time = '2026-12-22 10:00:00'
WHERE id = 8930000000000000101;

DELETE FROM sys_role_menu WHERE role_id = 27 AND menu_id = 8930000000000000101;

INSERT INTO sys_role_menu (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000006130101, 27, 8930000000000000121, 'sql613', '2026-12-22 10:00:00', 'sql613', '2026-12-22 10:00:00', 0, 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 8930000000000000121);

-- ---------------------------------------------------------------------------
-- §4 存量越级授权作废（保留行，不物理删：这张表没有 del_flag，删了查不到中间那次作废）
-- ---------------------------------------------------------------------------
UPDATE biz_antibiotic_auth
SET status        = 3,
    revoke_reason = '越级授权作废：职称不具备授予条件（《抗菌药物临床应用管理办法》第二十四条），'
                    || '须按本人现职称重新申请（医士/药师/护师/技师等非医师职称不得授予抗菌药物处方权）',
    remark        = CONCAT(IFNULL(remark, ''), '［613］历史越级授权，已作废，见 revoke_reason'),
    update_by     = 'sql613',
    update_time   = '2026-12-22 10:00:00'
WHERE status = 1
  AND id IN (
    2104462163362979841, -- 字段变更探针账号   空职称    1 级
    2104468110726668290, -- 字段变更探针账号2  空职称    1 级
    2104461908617732097, -- 任皓宁             101 医士  1 级
    2104462162964520961  -- 超级管理员         302 副主任药师 1 级
);

-- ---------------------------------------------------------------------------
-- §5 回查
-- ---------------------------------------------------------------------------
-- 手术：27 只剩 121、26 只剩 101（应共 2 行）；两行 is_visible=0：
-- SELECT rm.role_id, r.role_code, rm.menu_id, m.permission, m.is_visible
--   FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id LEFT JOIN sys_role r ON r.id = rm.role_id
--  WHERE rm.menu_id IN (8930000000000000101, 8930000000000000121) ORDER BY rm.role_id;
-- 抗菌：有效授权应为 8 条，且级别不超职称：
-- SELECT title, auth_level, COUNT(*) FROM biz_antibiotic_auth WHERE status = 1 GROUP BY 1,2 ORDER BY 2,1;
-- 改完必须清权限缓存（否则旧码在缓存里，27 点审批仍会 403、26 仍看到两个按钮）：
--   redis-cli -h 192.168.88.132 -a 123456 --scan --pattern 'his:perm:role:*' | xargs -r redis-cli -h 192.168.88.132 -a 123456 del
