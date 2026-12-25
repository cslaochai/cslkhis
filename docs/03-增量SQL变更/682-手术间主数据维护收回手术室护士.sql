-- 682 手术间主数据维护收回手术室护士（只留设备与供应室管理员）
--
-- 起因：681 把 ipd:surgery:roomMaintain 同时授给了手术室护士(10042) 与 设备与供应室管理员(10049)。
--       业务口径确认：手术间主数据（房间编码/名称/位置/排序/启停/删除）由设备科维护，
--       手术室护士只填「装备清单」实有台账（ipd:surgery:roomEquipment），不管房间本身的增删改停。
-- 做法：删掉 10042 → 8930000000000000003 的授权行，10049 保留。

SET NAMES utf8mb4;

DELETE rm
FROM sys_role_menu rm
         JOIN sys_role r ON r.id = rm.role_id
WHERE rm.menu_id = '8930000000000000003'
  AND r.role_code = '10042';
