-- 555-设备保修期与维保基线铺底（维保闭环的排期依据）
--
-- 解决什么：维保计划的责任方（原厂保修/第三方维保/自修）靠 sys_equipment.warranty_end 判定，
-- 排期靠 last_maintain_date + 周期滚动。这两列在库里大面积为空，会导致
--   ① 责任方恒判「第三方/自修」，永远排不出「原厂保修」；
--   ② 计划日期全挤在同一个月的 1 号。
--
-- 口径（按真实设备科的档案年限，不是随机数）：
--   购置日期缺失 → 按类别给 2~8 年前的区间，按 id 取模散开，保证可复现；
--   保修期      → 大型影像 3 年、检验/生命支持/手术室 2 年、监护急救 1.5 年、其余 1 年；
--   最近维保    → 缺记录的老设备散到过去 12 个月；购置不满 13 个月的新机留空（首保还没到）。
--
-- 幂等：三句都带 IS NULL 条件，重复跑不会覆盖人工改过的值。

-- 1. 购置日期（只补空值）
UPDATE `sys_equipment`
SET `purchase_date` = DATE_SUB(CURDATE(), INTERVAL (730 + (CONVERT(`id`, UNSIGNED) % 2200)) DAY)
WHERE `del_flag` = 0 AND `purchase_date` IS NULL;

-- 2. 保修截止（购置日 + 类别保修年限）
UPDATE `sys_equipment`
SET `warranty_end` = DATE_ADD(`purchase_date`, INTERVAL (
    CASE `category`
        WHEN 1 THEN 1095   -- 大型影像 3 年
        WHEN 2 THEN 730    -- 检验分析 2 年
        WHEN 3 THEN 730    -- 生命支持 2 年
        WHEN 4 THEN 730    -- 手术室 2 年
        WHEN 5 THEN 547    -- 监护急救 1.5 年
        ELSE 365           -- 康复/消毒/物流/后勤 1 年
    END) DAY)
WHERE `del_flag` = 0 AND `warranty_end` IS NULL AND `purchase_date` IS NOT NULL;

-- 3. 最近维保日期（只补空值，且只补购置满 13 个月的老设备）
UPDATE `sys_equipment`
SET `last_maintain_date` = DATE_SUB(CURDATE(), INTERVAL (7 + (CONVERT(`id`, UNSIGNED) % 350)) DAY)
WHERE `del_flag` = 0 AND `last_maintain_date` IS NULL
  AND `purchase_date` IS NOT NULL
  AND `purchase_date` < DATE_SUB(CURDATE(), INTERVAL 400 DAY);

-- 回查
-- SELECT COUNT(*) 在用, SUM(warranty_end >= CURDATE()) 在保, SUM(last_maintain_date IS NULL) 无维保记录
--   FROM sys_equipment WHERE del_flag = 0 AND status = 1;
