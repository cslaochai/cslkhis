-- 443-医保付费·FB1 瓣膜伴冠脉手术拆双集合（修冠脉支架误入瓣膜组）
--
-- 现象：急性心梗 + 冠脉药物涂层支架置入（36.0601）被判进 FB1「瓣膜手术伴冠脉手术」，
--       权重 1.39、应付 ¥16,680，而实际费用 ¥45,124 —— 患者根本没做瓣膜手术。
-- 根因：OP_FB1 把 35.xx 瓣膜手术与 36.xx/00.66x/17.55x 冠脉手术装进同一个集合，
--       规则写成单条件 ZYSS in OP_FB1，任一命中即成立。
-- 改法：拆成 OP_FB1_VALVE（瓣膜侧）与 OP_FB1_COR（冠脉侧），规则改为两侧都命中：
--       ZYSS in OP_FB1_VALVE and {ZYSS, QTSS} in OP_FB1_COR
-- 影响：纯冠脉支架不再进 FB1，继续按目录顺序落到 FM3「经皮冠状动脉支架植入」。
-- 原 OP_FB1 的 121 行置 status=0（停用）保留，便于回归比对；不物理删。

SET NAMES utf8mb4;

-- 幂等：先清掉本脚本产生的两个派生集合
DELETE FROM biz_drg_set WHERE version = 'chs-drg-2.0' AND set_code IN ('OP_FB1_VALVE', 'OP_FB1_COR');

-- 停用原混装箱
UPDATE biz_drg_set SET status = 0, update_time = NOW(), remark = '443 停用：拆为 OP_FB1_VALVE / OP_FB1_COR'
 WHERE version = 'chs-drg-2.0' AND set_code = 'OP_FB1' AND del_flag = 0;

-- 瓣膜侧：35.xx（心脏瓣膜手术）
INSERT INTO biz_drg_set (id, set_code, icd_code, icd_name, set_type, version, status, create_by, create_time, update_by, update_time, del_flag, remark)
SELECT 8938000000000000000 + ROW_NUMBER() OVER (ORDER BY s.icd_code),
       'OP_FB1_VALVE', s.icd_code, s.icd_name, 'OP', 'chs-drg-2.0', 1,
       'system', NOW(), 'system', NOW(), 0, '443 拆分自 OP_FB1：瓣膜手术侧'
  FROM biz_drg_set s
 WHERE s.version = 'chs-drg-2.0' AND s.set_code = 'OP_FB1' AND s.del_flag = 0 AND s.icd_code LIKE '35.%';

-- 冠脉侧：36.xx 搭桥与冠脉介入 + 00.66x PTCA + 17.55x 冠脉斑块切除
INSERT INTO biz_drg_set (id, set_code, icd_code, icd_name, set_type, version, status, create_by, create_time, update_by, update_time, del_flag, remark)
SELECT 8938100000000000000 + ROW_NUMBER() OVER (ORDER BY s.icd_code),
       'OP_FB1_COR', s.icd_code, s.icd_name, 'OP', 'chs-drg-2.0', 1,
       'system', NOW(), 'system', NOW(), 0, '443 拆分自 OP_FB1：冠脉手术侧'
  FROM biz_drg_set s
 WHERE s.version = 'chs-drg-2.0' AND s.set_code = 'OP_FB1' AND s.del_flag = 0
   AND (s.icd_code LIKE '36.%' OR s.icd_code LIKE '00.66%' OR s.icd_code LIKE '17.55%');

-- 双侧都命中才进 FB1
UPDATE biz_drg_adrg
   SET adrg_rule = 'ZYSS in OP_FB1_VALVE and {ZYSS, QTSS} in OP_FB1_COR',
       update_time = NOW(),
       remark = '443 双集合 and 规则：瓣膜 + 冠脉同时做才命中'
 WHERE version = 'chs-drg-2.0' AND adrg_code = 'FB1' AND del_flag = 0;

-- 回查
SELECT 'OP_FB1(停用)' AS set_code, SUM(status = 1) AS enabled, COUNT(*) AS total
  FROM biz_drg_set WHERE version = 'chs-drg-2.0' AND set_code = 'OP_FB1' AND del_flag = 0
UNION ALL
SELECT 'OP_FB1_VALVE', SUM(status = 1), COUNT(*)
  FROM biz_drg_set WHERE version = 'chs-drg-2.0' AND set_code = 'OP_FB1_VALVE' AND del_flag = 0
UNION ALL
SELECT 'OP_FB1_COR', SUM(status = 1), COUNT(*)
  FROM biz_drg_set WHERE version = 'chs-drg-2.0' AND set_code = 'OP_FB1_COR' AND del_flag = 0;

SELECT adrg_code, adrg_name, adrg_rule FROM biz_drg_adrg WHERE version = 'chs-drg-2.0' AND adrg_code = 'FB1';
