-- ============================================================================
-- 698-专科模块按科室开通（菜单 module_code + 科室 module_scope）
--
-- 背景：697 把 ICU 专科监护归口到「重症医学科医师/护士」两个新角色，解决了当下的越权。
--      但每个专科都建一套角色，角色数会随专科数量线性膨胀（产科、口腔、五官、内镜、
--      血透、康复……）。真实医院的口径是两层：
--        · 角色 = 岗位职能（医师/护士/护士长/科主任），全院一套；
--        · 专科模块 = 按科室开通（地纬「工作台＝科室×子系统」、BSHRP「员工在各系统的
--          科室权限」、Philips profile「only on this department's computers」）。
--      本脚本补上第二层：菜单标记所属专科模块，科室声明已开通的模块，二者取交集。
--
-- 用法：
--   · sys_menu.module_code 为空 → 通用菜单，只要有角色授权就可见（现状行为不变）。
--   · sys_menu.module_code 非空 → 该菜单还要求「当前岗位科室」开通了同码模块。
--   · 开通只在 sys_department.module_scope 里加码，不需要新增角色。
--
-- 代码侧（同批改动）：
--   SysMenuMapper 三个查询 + SysUserMapper.selectPermissionsByRoleCode 加科室模块条件；
--   RolePermissionCache 的键改为 his:perm:role:{roleCode}:dept:{deptId}（同角色不同科室码不同）；
--   JwtAuthenticationFilter 先落 deptId 再算权限。系统管理员 10012 豁免模块过滤（应急处置）。
--
-- 幂等：ALTER 走 information_schema 判存在；UPDATE 带值判断，重跑 0 行。
--
-- ⚠ 执行记录（2026-12-25）：10 句全部 OK —— 两列已加；菜单 314/2169/2170 → module_code='icu'；
--   重症医学科(19580050).module_scope='icu'。验证：10059 @ ICU 84 码含 icu 三码、@ 口腔科 81 码无；
--   10060 @ ICU 29 码含三码、@ 急诊科 26 码无；10013/10019 无 icu 码；10012 超管 266 码含 icu:list。
-- 待补界面：菜单管理加「专科模块」输入、科室管理加「已开通模块」多选（后端字段与查询已就绪）。
-- ============================================================================

-- 1) sys_menu.module_code：所属专科模块编码（空-通用菜单）
SET @ddl := IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_menu' AND COLUMN_NAME = 'module_code') = 0,
  'ALTER TABLE sys_menu ADD COLUMN module_code varchar(32) DEFAULT NULL COMMENT ''所属专科模块编码（空-通用菜单）'' AFTER permission',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2) sys_department.module_scope：已开通的专科模块编码（逗号分隔）
SET @ddl := IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_department' AND COLUMN_NAME = 'module_scope') = 0,
  'ALTER TABLE sys_department ADD COLUMN module_scope varchar(200) DEFAULT NULL COMMENT ''已开通专科模块编码（逗号分隔）'' AFTER dept_type',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3) ICU 三个菜单标记为 icu 模块
UPDATE sys_menu
   SET module_code = 'icu', update_by = 'sql698', update_time = NOW()
 WHERE id IN (314, 2169, 2170)
   AND (module_code IS NULL OR module_code <> 'icu');

-- 4) 重症医学科开通 icu 模块（其余科室不开通）
UPDATE sys_department
   SET module_scope = IF(module_scope IS NULL OR module_scope = '', 'icu', CONCAT(module_scope, ',icu')),
       update_by = 'sql698', update_time = NOW()
 WHERE id = 19580050
   AND FIND_IN_SET('icu', IFNULL(module_scope, '')) = 0;

-- 5) 执行后必须 flush 权限缓存 his:perm:role:*（含新增的 dept 维度键），否则最长 10 分钟才生效
