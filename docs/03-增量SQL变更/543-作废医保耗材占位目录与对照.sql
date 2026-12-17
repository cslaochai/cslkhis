-- 543 作废医保耗材占位目录与对照
-- 背景：biz_yb_catalog.catalog_type=4 的 107 条 C0006xxxxxxxxxx 是 532 阶段生成器按序号造的占位码，
--       不是国家医保医用耗材分类与代码。国家耗材编码库需机构账号从医保信息平台同步，暂未取得。
-- 口径：留空显示「未对照」，等医保办导出标准库后从页面「导入目录」补录，再逐条对照。
--       留着占位码会让页面误以为已对接完成（117/117 的假达标）。
-- 删除方式：物理删。biz_yb_catalog / biz_yb_mapping 的唯一键都不含 del_flag，
--       软删会占着 uk 让后续导入的真码插不进来。

DELETE FROM biz_yb_mapping WHERE item_type = 4;

DELETE FROM biz_yb_catalog WHERE catalog_type = 4;

-- 自检：耗材目录与对照应归零
SELECT (SELECT COUNT(*) FROM biz_yb_catalog WHERE catalog_type = 4) AS catalog_left,
       (SELECT COUNT(*) FROM biz_yb_mapping WHERE item_type = 4) AS mapping_left;
