-- ============================================================================
-- 696-ICU专科监护菜单按重症医学科岗位归口.sql
--
-- 问题：ipd:icu:list / add / edit（菜单 314 / 2169 / 2170）挂在通用「医师 10013」
--      「病区护士长 10021」上 —— 全院 576 名医师 + 约 100 名护士长都带这个菜单。
--      非病区科室（口腔科等）折算不出病区，一进页面就报「当前岗位授权科室下没有
--      绑定的病区，无法查看相关数据」；而真正在 ICU 的 32 名住院护士、科主任
--      石淑娥（10037）反而没有权限。
--
-- 口径：ICU 专科监护属病区工作台，只对重症医学科岗位开放。照项目既有专科岗位
--      范式（急诊医师 10019 / 麻醉医师 10041 / 手术室护士 10042）新建两个专科角色，
--      菜单取通用角色全集 + 专科码，再从通用角色撤码；ICU 人员以「追加岗位」方式
--      授权（保留原岗位，顶栏切角色使用）。
--
-- 幂等：全部 INSERT ... SELECT + NOT EXISTS；删除按 role_code + menu_id 精确删。
-- 执行后必须 flush 权限缓存 his:perm:role:*（TTL 10 分钟兜底）。
-- 备注：本脚本只改数据，不改表结构；docs/02-铺底基础数据 的角色授权基线未同步。
--
-- ⚠ 执行记录（2026-12-25）：9 句全部 OK —— 备份 6 行；建角色 2；复制菜单 96 + 36 + 3；
--   撤通用授权 6 行；追加岗位 5（医师向）+ 33（护理向）。验证：口腔科徐秀萍无 ICU 菜单与码，
--   ICU 医师 5 人 / 护士 33 人在新角色下三码齐全，10013 与 10021 残留 icu 授权为 0。
--   注：落库时文件还叫 696，create_by 已统一回 sql697。
-- ============================================================================

-- 0) 备份将被删除的授权行（重建库时本表不存在才建）
CREATE TABLE IF NOT EXISTS sys_role_menu_bak_20261225_icu AS
SELECT rm.* FROM sys_role_menu rm
  JOIN sys_role r ON r.id = rm.role_id
 WHERE r.role_code IN ('10013','10021')
   AND rm.menu_id IN (314,2169,2170);

-- 1) 两个专科岗位角色
INSERT INTO sys_role (id, role_code, role_name, role_type, staff_type, data_scope,
                      sort_order, status, sign_required, create_by, create_by_id, remark)
SELECT 49, '10059', '重症医学科医师', 1, 1, 3, 49, 1, 1, 'sql696', 1,
       '重症医学专科岗：ICU 专科监护、入出科登记、监护记录单；患者范围限本科室病区。'
 WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_code = '10059');

INSERT INTO sys_role (id, role_code, role_name, role_type, staff_type, data_scope,
                      sort_order, status, sign_required, create_by, create_by_id, remark)
SELECT 50, '10060', '重症医学科护士', 1, 2, 3, 50, 1, 0, 'sql696', 1,
       '重症医学护理岗：ICU 床旁监护、入出科登记、监护记录单；患者范围限本科室病区。'
 WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_code = '10060');

-- 2) 菜单：医师侧取 10013 全集（96 条，含 ICU 三码）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id)
SELECT 9223122300000007100 + ROW_NUMBER() OVER (ORDER BY rm.menu_id), 49, rm.menu_id, 'sql696', 1
  FROM sys_role_menu rm
 WHERE rm.role_id = 2
   AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 49 AND x.menu_id = rm.menu_id);

-- 3) 菜单：护士侧取 10014 全集（36 条）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id)
SELECT 9223122300000007300 + ROW_NUMBER() OVER (ORDER BY rm.menu_id), 50, rm.menu_id, 'sql696', 1
  FROM sys_role_menu rm
 WHERE rm.role_id = 3
   AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 50 AND x.menu_id = rm.menu_id);

-- 4) 菜单：护士侧补 ICU 三码（10014 本身不带）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id)
SELECT 9223122300000007400 + m.id - 314, 50, m.id, 'sql696', 1
  FROM sys_menu m
 WHERE m.id IN (314, 2169, 2170)
   AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 50 AND x.menu_id = m.id);

-- 5) 撤通用角色的 ICU 授权（系统管理员 10012 保留）
DELETE rm FROM sys_role_menu rm
  JOIN sys_role r ON r.id = rm.role_id
 WHERE r.role_code IN ('10013', '10021')
   AND rm.menu_id IN (314, 2169, 2170);

-- 6) 追加岗位：重症医学科医师向（通用医师 / 急诊医师 / 科主任 → 10059）
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary,
                               effective_date, grant_source, create_by, create_by_id)
SELECT 9223122300000007200 + ROW_NUMBER() OVER (ORDER BY e.id), e.id, 49, 19580050, 0,
       '2026-12-25', 1, 'sql696', 1
  FROM sys_employee e
  JOIN sys_employee_post ep ON ep.employee_id = e.id AND ep.dept_id = 19580050
  JOIN sys_role r ON r.id = ep.role_id
 WHERE e.dept_id = 19580050
   AND e.del_flag = 0
   AND r.role_code IN ('10013', '10019', '10037')
   AND NOT EXISTS (SELECT 1 FROM sys_employee_post x
                    WHERE x.employee_id = e.id AND x.role_id = 49 AND x.dept_id = 19580050);

-- 7) 追加岗位：重症医学科护理向（住院护士 / 病区护士长 → 10060）
INSERT INTO sys_employee_post (id, employee_id, role_id, dept_id, is_primary,
                               effective_date, grant_source, create_by, create_by_id)
SELECT 9223122300000007500 + ROW_NUMBER() OVER (ORDER BY e.id), e.id, 50, 19580050, 0,
       '2026-12-25', 1, 'sql696', 1
  FROM sys_employee e
  JOIN sys_employee_post ep ON ep.employee_id = e.id AND ep.dept_id = 19580050
  JOIN sys_role r ON r.id = ep.role_id
 WHERE e.dept_id = 19580050
   AND e.del_flag = 0
   AND r.role_code IN ('10014', '10021')
   AND NOT EXISTS (SELECT 1 FROM sys_employee_post x
                    WHERE x.employee_id = e.id AND x.role_id = 50 AND x.dept_id = 19580050);
