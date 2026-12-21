-- 612 输血分级审批按量到人（阈值改回法规刻度 + 医务科只管大量用血）
-- 依据：《医疗机构临床用血管理办法》（卫生部令第 85 号，2019 修订）第二十条——
--   同一患者一天申请备血量 <800ml：中级以上医师提出，**上级医师核准签发**；
--   800ml（含）~1599ml：上级医师审核，**科室主任核准签发**；
--   ≥1600ml：科室主任核准签发后，**报医务部门批准**（本条不适用于急救用血）。
-- 现状两处偏差：
--   1) 代码阈值是 400/800（TransfusionRules#approveLevelOf），比法规提前一级；
--   2) 审批只挂一枚码 medtech:transfusion:audit（8910000000000003），授医务科 26 + 科主任 27 ——
--      谁点都能签任意级别：医务科的待办里躺着 200ml 的单子，科主任也能签 2000ml 的单子。
-- 本次：
--   §1 代码侧同批改：阈值 800/1600；approve() 按单子的 approve_level 查岗位权限
--      （3 级要 auditMass，1/2 级要 audit），canApprove 同步收紧。控制器放行两枚码。
--   §2 新增隐藏按钮码 medtech:transfusion:auditMass（8910000000000006，挂 406，is_visible=0）。
--   §3 26 收回 8910000000000003、改授 8910000000000006；27 保持 8910000000000003。
--   §4 存量重算：未审完（0-待审批 / 3-急诊待补审）的单子按新刻度重推级别，已审完的保留历史级别。
--   §5 列注释纠正（apply 表原注释「1-上级医师 400-799ml」是旧刻度的残句）。
-- 急救用血不受级别约束：is_emergency=1 的单子先配血发血、事后补审（approve_status=3），
-- 补审时仍按级别找对应岗位签，不存在"急诊就能跳过医务科"。

-- ---------------------------------------------------------------------------
-- §2 新增「输血管理-大量用血审批」隐藏按钮码
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`,
                      `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`,
                      `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 8910000000000006, '输血管理-大量用血审批', 406, 23, 3, NULL, NULL, 'medtech.transfusion:auditMass', NULL,
       'medtech:transfusion:auditMass', 0, 1, 1, 0, 1, 'sql612', '2026-12-21 14:00:00',
       'sql612', '2026-12-21 14:00:00', 0, '同一患者一天备血≥1600ml 报医务部门批准：只授医务科；1/2 级（<1600ml）仍走上级医师/科主任的 audit 码', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 8910000000000006);

-- ---------------------------------------------------------------------------
-- §3 授权换行：26 常规审批 → 大量用血审批
-- ---------------------------------------------------------------------------
DELETE FROM sys_role_menu WHERE role_id = 26 AND menu_id = 8910000000000003;

INSERT INTO sys_role_menu (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000006120001, 26, 8910000000000006, 'sql612', '2026-12-21 14:00:00', 'sql612', '2026-12-21 14:00:00', 0, 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 26 AND menu_id = 8910000000000006);

-- ---------------------------------------------------------------------------
-- §4 存量未审完的单子按新刻度重推级别（已通过的留历史，不按新刻度改写）
-- ---------------------------------------------------------------------------
UPDATE biz_transfusion_apply
SET approve_level = CASE
                        WHEN amount_ml IS NULL OR amount_ml >= 1600 THEN 3
                        WHEN amount_ml >= 800 THEN 2
                        ELSE 1
    END
WHERE approve_status IN (0, 3);

-- ---------------------------------------------------------------------------
-- §5 列注释纠正（码值刻度写进注释，避免下一次又照着旧注释改代码）
-- ---------------------------------------------------------------------------
ALTER TABLE biz_transfusion_apply
    MODIFY COLUMN `approve_level` tinyint NOT NULL DEFAULT '1'
        COMMENT '审批级别（1-上级医师(<800ml) 2-科主任(800-1599ml) 3-医务科(≥1600ml)）';

ALTER TABLE biz_transfusion_approve
    MODIFY COLUMN `approve_level` tinyint NOT NULL DEFAULT '0'
        COMMENT '审批级别（1-上级医师(<800ml) 2-科主任(800-1599ml) 3-医务科(≥1600ml)）';

-- ---------------------------------------------------------------------------
-- §6 回查
-- ---------------------------------------------------------------------------
-- 26 应为 1 行（8910000000000006）、26 的 8910000000000003 应为 0 行、27 的 8910000000000003 应为 1 行：
-- SELECT rm.role_id, rm.menu_id, m.menu_name, m.permission
--   FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.menu_id IN (8910000000000003, 8910000000000006) ORDER BY rm.role_id;
-- 未审完单子的级别分布（应无 800 以下落在 3 级）：
-- SELECT approve_level, approve_status, COUNT(*) FROM biz_transfusion_apply WHERE approve_status IN (0,3) GROUP BY 1,2;
-- 改完必须清权限缓存（否则 10 分钟内前端仍按旧码渲染按钮）：
--   redis-cli -h 192.168.88.132 -a 123456 --scan --pattern 'his:perm:role:*' | xargs -r redis-cli -h 192.168.88.132 -a 123456 del
