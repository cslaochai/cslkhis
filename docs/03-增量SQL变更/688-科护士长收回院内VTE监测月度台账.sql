-- 688 科护士长收回「院内 VTE 监测」月度台账（菜单 333）
--
-- 口径（2026-12-25 确认）：
--   院内 VTE 监测(333) 是月度指标快照 + VTE 事件登记台账，服务等级评审/VTE 防治中心申报，
--   归口护理部与质控，不是科护士长的日常操作页。科护士长(role 30 / role_code 10040)保留：
--     332 VTE 防控与监测（床旁 Caprini 评估、措施落实）
--     334 护理质控（检查单录入与月度指标）
--     8920614350000000001 护士长手册（聚合只读看板）
--   护理部主任(role 29 / 10039) 的 333 授权保留不动。
-- 按钮 2655 事件登记 / 2656 生成统计 / 2657 导出 是 333 的子权限，一并收回；
-- 铺底快照里 role 30 只有父菜单 333 一行，按钮 IN 删除是给经界面单独补授过按钮的环境兜底。
-- 执行后清权限缓存 his:perm:role:*（TTL 10 分钟），或让科护士长重新登录。

SET NAMES utf8mb4;

START TRANSACTION;

DELETE rm
FROM sys_role_menu rm
         JOIN sys_role r ON r.id = rm.role_id
WHERE r.role_code = '10040'
  AND rm.menu_id IN (333, 2655, 2656, 2657);

COMMIT;

-- 核对（可选）：结果中不应再出现 role_code=10040；10039 等护理部口径角色保留。
-- SELECT r.role_code, rm.menu_id
-- FROM sys_role_menu rm
--          JOIN sys_role r ON r.id = rm.role_id
-- WHERE rm.menu_id IN (333, 2655, 2656, 2657)
-- ORDER BY r.role_code, rm.menu_id;
