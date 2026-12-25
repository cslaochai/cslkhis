-- ============================================================================
-- 699-专科模块扩码（内镜/麻醉）+ ICU 归口从「专科角色」回退到「科室开通」
--
-- 背景：697 用「重症医学科医师/护士」两个新角色解决了 ICU 越权，698 又补了科室模块层。
--      两层并存会让 ICU 成为特例：同一个人上班要先切角色，护士调科室要换身份，
--      角色数随专科线性膨胀。真实厂商口径是「角色少而稳 + 科室维度授权」
--      （腾讯云医疗系统案例：全局 7 个角色 + sys_user_dept 科室多选；
--       地纬「工作台＝科室×子系统」；BSHRP「员工在各系统的科室权限」；
--       移动护理招标「按用户权限自动获取管辖科室/病区、可自由切换登录病区」）。
--      本脚本把 ICU 统一到「科室开通」这一层，角色只留职能。
--
-- 口径（本脚本之后全院唯一规则）：
--   · 角色 = 岗位职能（医师/住院护士/病区护士长/科主任…），全院一套，不按科室新增；
--   · 专科工作台可见性 = sys_menu.module_code ∩ sys_department.module_scope；
--   · 通用角色可以「持有」专科权限码（授权行在 sys_role_menu 里），但岗位科室没开通就
--     既拿不到码、也看不到菜单（SysMenuMapper.DEPT_MODULE_COND 的 fail-closed）。
--
-- 营养膳食不标 module_code：营养风险筛查(424)、膳食医嘱执行(425) 是临床科室医生护士
--   在用，营养会诊(427) 是临床发起、营养科应答，只有订餐配送(426)、指标监测(428)
--   归营养科。整块标 nutrition 会把临床入口一起挡掉；等营养科工作台拆成独立页面再标。
--
-- 幂等：UPDATE 带值判断；INSERT 走 INSERT IGNORE（uk_role_menu / uk_role_code 兜底）；
--      DELETE 按 role_id 收敛，重跑 0 行。
-- ============================================================================

-- ---------------------------------------------------------------------------
-- 一、专科模块码扩到内镜、麻醉
-- ---------------------------------------------------------------------------

-- 1) 内镜检查工作站（医技医辅→检查工作站 401 下的页面与按钮）
UPDATE sys_menu
   SET module_code = 'endoscopy', update_by = 'sql699', update_time = NOW()
 WHERE id IN (408, 2055, 2056, 2057, 29820, 29821, 29822, 29823)
   AND (module_code IS NULL OR module_code <> 'endoscopy');

-- 2) 麻醉工作站（手术管理→二级菜单 + 两个按钮）
UPDATE sys_menu
   SET module_code = 'anesthesia', update_by = 'sql699', update_time = NOW()
 WHERE id IN (309, 2033, 2034)
   AND (module_code IS NULL OR module_code <> 'anesthesia');

-- 3) 内镜中心、消化内科、呼吸内科开通内镜模块（呼吸内科做支气管镜）
UPDATE sys_department
   SET module_scope = IF(module_scope IS NULL OR module_scope = '', 'endoscopy', CONCAT(module_scope, ',endoscopy')),
       update_by = 'sql699', update_time = NOW()
 WHERE id IN (19580110, 19580004, 19580003)
   AND FIND_IN_SET('endoscopy', IFNULL(module_scope, '')) = 0;

-- 4) 麻醉医学中心开通麻醉模块（手术科室不开：麻醉记录只由麻醉医师书写）
UPDATE sys_department
   SET module_scope = IF(module_scope IS NULL OR module_scope = '', 'anesthesia', CONCAT(module_scope, ',anesthesia')),
       update_by = 'sql699', update_time = NOW()
 WHERE id = 19580039
   AND FIND_IN_SET('anesthesia', IFNULL(module_scope, '')) = 0;

-- ---------------------------------------------------------------------------
-- 二、ICU 归口回退：删掉 10059/10060 两个专科角色，ICU 三码还给通用角色
--
-- 回退前已核对（2026-12-25）：
--   · 38 条 role 49/50 岗位全部是 is_primary=0 的追加行，删掉后每人都还留着主岗
--     （ICU 医师 3 人=10013、科主任=10037、护士长=10021、住院护士 32 人=10014、
--       石爱燕=10019@重症医学科），不存在「删完无岗位、登不进去」；
--   · sys_perm_apply / sys_workbench_role 均 0 条引用；
--   · sys_role_menu 的 uk_role_menu、sys_role 的 uk_role_code、sys_employee_post 的
--     uk_emp_role_dept_date 三个唯一键都不含 del_flag → 只能物理删，软删会占着键位。
-- ---------------------------------------------------------------------------

-- 5) 不再另建备份表：49/50 的授权与岗位（139 + 38 行）是可复原的派生数据 ——
--    授权 = 10013/10014 全集 + ICU 三码，岗位 = 697 里那 5 条医师向 + 33 条护理向（id 见 697）。
--    697 删掉的 6 行（10013/10021 的 ICU 三码）原件仍在 sys_role_menu_bak_20261225_icu。

-- 6) 恢复 10013 医师(role 2)、10021 病区护士长(role 10) 的 ICU 三码
--    （697 删除时的原行留在 sys_role_menu_bak_20261225_icu，原 id 复用）
INSERT IGNORE INTO sys_role_menu
  (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT b.id, b.role_id, b.menu_id, 'sql699', NOW(), 'sql699', NOW(), 1, 1
  FROM sys_role_menu_bak_20261225_icu b
 WHERE b.role_id IN (2, 10);

-- 7) 住院护士(3)、急诊医师(8)、科主任(27) 补 ICU 三码
--    授权行 ≠ 可见：这三个角色没挂 ICU 科室时，module_scope 不放行，菜单与权限码都拿不到。
--    急诊医师那条是石爱燕的主岗在重症医学科（急诊科与 ICU 双岗），删掉 10059 后靠这条进来。
INSERT IGNORE INTO sys_role_menu
  (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES
  (9223122300000007611, 3,  314,  'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007612, 3,  2169, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007613, 3,  2170, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007614, 8,  314,  'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007615, 8,  2169, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007616, 8,  2170, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007617, 27, 314,  'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007618, 27, 2169, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007619, 27, 2170, 'sql699', NOW(), 'sql699', NOW(), 1, 1);

-- 7b) 内镜码原本只授给「医技人员(6)」，做胃肠镜的医师反而没有 —— 与 ICU 同一类错配。
--     10013 医师补「开单/登记/执行/写报告」，10037 科主任再补「删除/审核/发布」；
--     模块过滤把可见范围收到内镜中心、消化内科、呼吸内科三个科室（约 50 人）。
INSERT IGNORE INTO sys_role_menu
  (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES
  (9223122300000007621, 2,  408,  'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007622, 2,  2055, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007623, 2,  2056, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007624, 2,  29820, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007625, 2,  29821, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007626, 27, 2057, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007627, 27, 29822, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007628, 27, 29823, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  -- 内镜中心的护士要登记/签到台次（exec），护士长要能看列表
  (9223122300000007629, 3,  408,  'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007630, 3,  29820, 'sql699', NOW(), 'sql699', NOW(), 1, 1),
  (9223122300000007631, 10, 408,  'sql699', NOW(), 'sql699', NOW(), 1, 1);

-- 8) 删 697 追加的 38 条专科岗位（物理删，唯一键撞位）
DELETE FROM sys_employee_post WHERE role_id IN (49, 50);

-- 9) 删两个专科角色的菜单授权（物理删，唯一键撞位）
DELETE FROM sys_role_menu WHERE role_id IN (49, 50);

-- 10) 删两个专科角色（role_code 唯一键不含 del_flag，只能物理删）
DELETE FROM sys_role WHERE id IN (49, 50) AND role_code IN ('10059', '10060');

-- 11) 执行后必须 flush 权限缓存 his:perm:role:*（含 dept 维度键），否则最长 10 分钟才生效
