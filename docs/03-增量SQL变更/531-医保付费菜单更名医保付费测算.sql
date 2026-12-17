-- ============================================================
-- 531 菜单 907 更名：「医保付费」→「医保付费测算」
-- 背景：907 是医保管理域的聚合壳（DRG 分组测算 / DIP 分组测算 / 医保结算测算三页签），
--       原名容易被当成「医保付费结算」本身，与 909「医保付费结算」混淆；
--       改为「医保付费测算」后，与壳内三页签的「测算/预判」定位一致。
-- 范围：只改 menu_name，路由、组件、权限码（medpay:entry）、排序全部不动。
-- 幂等：只在旧名称时更新一次。
-- ============================================================

UPDATE `sys_menu`
SET `menu_name`   = '医保付费测算',
    `update_by`   = 'admin',
    `update_time` = NOW()
WHERE `id` = 907
  AND `menu_name` = '医保付费'
  AND `del_flag` = 0;

-- 回查：应为一行，menu_name = 医保付费测算，path 仍为 /drgsim
-- SELECT `id`, `menu_name`, `path`, `component`, `perm` FROM `sys_menu` WHERE `id` = 907;

-- 菜单名进 Redis 权限与菜单树缓存，跑完必须清（TTL 10 分钟，不清则顶部菜单仍旧名）
-- redis-cli -h 192.168.88.132 -p 6379 -a 123456 --no-auth-warning --scan --pattern 'his:perm:role:*' | xargs -r redis-cli -h 192.168.88.132 -p 6379 -a 123456 --no-auth-warning DEL
