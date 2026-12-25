-- =============================================================
-- 651 慢病长处方患者签字【已作废，勿再执行；反向见 654】
--
-- 作废原因：患者签字改为纸质留痕（医生打印《长期处方患者知情同意书》交患者签署归档），
--           HIS 不采集患者笔迹、不以系统内签字拦截开方与审方。654 已删除本次新增的两列。
--
-- 依据：湖南省长期处方管理实施细则（湘卫医发〔2024〕1 号）第五条
--       「超过 4 周的长期处方，医师应当严格评估，强化患者教育，充分告知用药风险，
--         并在病历中记录，患者通过签字等方式确认。」
--       国家《长期处方管理规范（试行）》（国卫办医发〔2021〕17 号）第十一条同口径。
--
-- 此前系统只有审方药师勾选 longRxEvalConfirmed，缺「患者本人确认」这一侧的证据：
-- 一旦发生超量用药争议或医保飞检，无法证明患者已知情同意。
--
-- 改动：处方主表加两列
--   patient_signature  患者签字笔迹（PNG dataURL），与 doctor_signature 同形态同上限
--   patient_sign_time  签字时刻（服务端落库时间，不取前端）
-- 口径：仅「长处方 + 用药天数 > 28」强制；≤4 周的长处方与普通处方不要求。
--
-- 影响：mediumtext 可空列，MySQL 8 加列 ALGORITHM=INSTANT，不锁表、不重建。
-- 回滚：ALTER TABLE `biz_prescription` DROP COLUMN `patient_signature`, DROP COLUMN `patient_sign_time`;
-- =============================================================
SET NAMES utf8mb4;

ALTER TABLE `biz_prescription`
    ADD COLUMN `patient_signature` mediumtext COMMENT '长处方患者签字笔迹（PNG dataURL，超 4 周须患者本人签字确认）' AFTER `long_prescription_disease_name`,
    ADD COLUMN `patient_sign_time` datetime COMMENT '长处方患者签字时间' AFTER `patient_signature`,
    ALGORITHM = INSTANT;
