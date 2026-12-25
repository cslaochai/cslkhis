-- 680 器械包灭菌方式改由供应室在灭菌节点确定
--
-- 起因：临床科室（护士站 / 手术室）申请回收器械包时被要求逐只选「灭菌方式」（高压蒸汽 / 环氧乙烷 / 低温等离子）。
--       灭菌方式与锅次/批次一样是消毒供应室的处置决定，护士只该报「哪些包、各几只」；
--       原列 NOT NULL DEFAULT 1 还会把「没填」静默兜成高压蒸汽 —— 等于替设备科把方法定了。
-- 做法：放空该列（空 = 待供应室在灭菌节点确定）；申请接口不再要求传灭菌方式，
--       供应室推进到灭菌节点时与锅次/批次一起写回（CssdDTO.Advance#sterilizeMethod，条件必填）。

SET NAMES utf8mb4;

ALTER TABLE `biz_cssd_pack`
    MODIFY COLUMN `sterilize_method` tinyint NULL DEFAULT NULL
        COMMENT '灭菌方式（1-高压蒸汽 2-环氧乙烷 3-低温等离子；空=待供应室灭菌节点确定）';
