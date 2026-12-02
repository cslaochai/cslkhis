-- ============================================================================
-- 449 监控大屏菜单收敛：一个「大屏导航」入口，其余各回业务域
--
-- 依据 docs/00-开发文档/108-监控大屏与门户工作台收敛-实现计划.md
--
-- 现状问题（改前实测）：
--   ① 顶层目录「监控大屏」(377, parent_id=0, sort 15) 挂 7 个页面，其中「病区床位安全」
--      /iot-bed 与「病区患者监护」/iot-ward 数据同源（同一份 bedMap + 同一路床垫遥测），
--      重叠约 90%，护士看到两张几乎一样的屏；
--   ② 护士(10014)被授了 /iot-bed，却没有 /iot-ward —— 她看不到波形和床旁设备明细；
--   ③ 冷链在「监控大屏」里，药库/药剂师要跨到 IoT 目录才找得到；气体/资产/设备/告警
--      本质是设备科的设备域，也不该和病区屏摆在一起。
--
-- 改后（四层界面里「岗位看板/大屏」这一层）：
--   377 → 大屏导航页 /board（页面里登记所有屏，开新窗口，不再一屏一个菜单）
--   359 病区患者监护 → 回住院管理(300)
--   371 病区床位安全 → 下线（能力并入 359 的床位卡：体动/累计翻身）
--   364 药房冷链监控 → 回药品供应链(29800)
--   357/368/375/386 → 回物资设备(900)
--
-- 跑完必须：
--   SELECT id,parent_id,menu_name,path,menu_type,permission,status,del_flag FROM sys_menu
--    WHERE id IN ('3770000000000000101','3590000000000000101','3710000000000000101',
--                 '3640000000000000101','3570000000000000101','3680000000000000101',
--                 '3750000000000000101','3860000000000000101');
--   redis 清 his:perm:role:*（角色菜单缓存 TTL 10 分钟）
-- ============================================================================
SET NAMES utf8mb4;
START TRANSACTION;

-- ---------- 1. 377 监控大屏目录 → 大屏导航页 ----------
UPDATE sys_menu
   SET menu_type   = 2,
       menu_name   = '大屏导航',
       path        = '/board',
       component   = 'board/BoardIndexView',
       menu_key    = 'board.index',
       permission  = '',
       icon        = 'Monitor',
       sort_order  = 15,
       status      = 1
 WHERE id = '3770000000000000101'
   AND del_flag = 0;

-- ---------- 2. 各页回业务域 ----------
-- 病区患者监护 → 住院管理（原 359 就是挂在 300 下，377 把它借走了）
UPDATE sys_menu SET parent_id = 300, sort_order = 40
 WHERE id = '3590000000000000101' AND del_flag = 0;

-- 药房冷链 → 药品供应链（药库/药剂师在自己的域里就能找到）
UPDATE sys_menu SET parent_id = 29800, sort_order = 90
 WHERE id = '3640000000000000101' AND del_flag = 0;

-- 设备四页 → 物资设备（设备科一条线：台账、气体、资产、告警）
UPDATE sys_menu SET parent_id = 900, sort_order = 15
 WHERE id = '3570000000000000101' AND del_flag = 0;
UPDATE sys_menu SET parent_id = 900, sort_order = 16
 WHERE id = '3680000000000000101' AND del_flag = 0;
UPDATE sys_menu SET parent_id = 900, sort_order = 17
 WHERE id = '3750000000000000101' AND del_flag = 0;
UPDATE sys_menu SET parent_id = 900, sort_order = 18
 WHERE id = '3860000000000000101' AND del_flag = 0;

-- ---------- 3. 病区床位安全下线 ----------
-- 页面与路由已删（前端 BedSafetyView.vue 不再存在），菜单留着点进去就是 404。
DELETE FROM sys_role_menu WHERE menu_id = '3710000000000000101';
UPDATE sys_menu SET del_flag = 1, status = 0
 WHERE id = '3710000000000000101';

-- ---------- 4. 授权补齐：父目录必须一起授，否则菜单树断链 ----------
-- id 段 44900000000000000xx 为本文件专用（改前实测该段 0 行），避免撞上雪花 id
-- 手术室护士(10042) 有「医用气体监测」但没「物资设备」目录
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4490000000000000001, r.id, 900, 'admin', NOW(), 'admin', NOW(), 1, 1
  FROM sys_role r
 WHERE r.del_flag = 0 AND r.role_code = '10042'
   AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = 900);

-- 大屏导航页本身：原来 377 是目录、没人单独授权，现在它是页面，要授给用得着屏的岗位
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4490000000000000100 + ROW_NUMBER() OVER (ORDER BY r.id), r.id, 3770000000000000101,
       'admin', NOW(), 'admin', NOW(), 1, 1
  FROM sys_role r
 WHERE r.del_flag = 0
   AND r.role_code IN ('10012','10014','10016','10021','10039','10040','10042','10047','10049')
   AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                    WHERE rm.role_id = r.id AND rm.menu_id = 3770000000000000101);

-- 护士/科护士长补「病区患者监护」：她们原先只有床位安全页，看不到波形和床旁设备明细
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4490000000000000200 + ROW_NUMBER() OVER (ORDER BY r.id), r.id, 3590000000000000101,
       'admin', NOW(), 'admin', NOW(), 1, 1
  FROM sys_role r
 WHERE r.del_flag = 0 AND r.role_code IN ('10014','10040')
   AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                    WHERE rm.role_id = r.id AND rm.menu_id = 3590000000000000101);

COMMIT;


