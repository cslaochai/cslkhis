-- ============================================================
-- 612 病案质控员补齐「住院病历」查看与归档权限
--
-- 背景：住院病案归档（/patient/inpatient/record/archive）在 InpatientRecordController
-- 上要求 ipd:record:list + ipd:record:edit，而这两条只授给了医生(2)/科主任(27)/系统管理员(1)，
-- 病案质控员(15, 10026) 一条都没有 —— 病案室的岗位点不动归档按钮，住院病案只能由医生自己归档。
-- 门诊归档走 emr:archive:edit 是另一套菜单，与住院文书无关。
--
-- 只补「查看 + 修改」：新增(ipd:record:add / 2022) 仍留给经治医师，
-- 出院记录必须由主管医师书写（MER-TL-03），病案室只做归档核验，权责不分家。
--
-- 幂等：role_id + menu_id 已存在则不插。
-- ============================================================

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 1590100201, 15, 304, 'menu-qc-archive-612', NOW(), 'menu-qc-archive-612', NOW(), 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 15 AND menu_id = 304);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 1590100202, 15, 2023, 'menu-qc-archive-612', NOW(), 'menu-qc-archive-612', NOW(), 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 15 AND menu_id = 2023);

-- 住院病案归档要先按 admissionId 找到这条住院（/patient/inpatient/listPage 要求 ipd:inpatient:list），
-- 病案质控员原先只能从门诊病案台账进，看不到住院登记，归档时连「这是谁的哪次住院」都取不到。
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 1590100203, 15, 301, 'menu-qc-archive-612', NOW(), 'menu-qc-archive-612', NOW(), 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 15 AND menu_id = 301);
