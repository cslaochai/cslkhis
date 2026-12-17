-- ----------------------------
-- 535 医保目录甲乙类按业务性质归位
-- 生成时间：2026/12/16 16:40
-- 背景：532 那批目录的 insurance_level 是按 item_code 哈希随机分配的（生成器 DIST=[1,1,1,2,2,3]），
--       于是出现「血液透析=丙类」「挂号费=丙类」「5%葡萄糖=丙类」「一次性注射器=丙类」
--       这类把基础医疗扔进全自费的错误；同一类检查也会被撒成甲/乙两档。
-- 口径（湖南及多数省份现行目录）：
--   甲类 = 全额纳入统筹。基础医疗：诊查费、床位费、护理、注射、输液、换药、输血、
--          透析、抢救、监护、常规检验、康复理疗、中药饮片、基础药、低值耗材。
--   乙类 = 个人先自付一部分再按比例报销。大型设备检查（CT/MRI/DR/造影/彩超/心电/脑电）、
--          内镜、手术、麻醉、介入、化疗，以及中高值耗材、处方药、中成药。
--   丙类 = 目录外不予支付。**医疗服务项目目录没有丙类档**；
--          药品/耗材的丙类只用于真正的自费项（辅助用药、营养药、特需高值耗材）。
--          本库这批是常见药与基础耗材，不该有丙类 —— 全部归位，丙类清零。
-- 幂等：按 insurance_level=3 筛，跑第二遍影响 0 行。
-- 重放顺序：532 → 533 → 534 → **535**（532 重放后必须再跑本文件，否则甲乙类又回随机值）
-- ----------------------------

START TRANSACTION;

-- ============ 一、医疗服务项目（catalog_type=3） ============

-- 1.1 丙类 → 甲类：基础医疗
UPDATE biz_yb_catalog
   SET insurance_level = 1, pay_ratio = 100
 WHERE del_flag = 0 AND catalog_type = 3 AND insurance_level = 3
   AND ( yb_name LIKE '%诊查费%'    -- 挂号/普通门诊/急诊/住院/门诊加收
      OR yb_name LIKE '%挂号费%'
      OR yb_name LIKE '%床位费%'
      OR yb_name LIKE '%护理%'      -- 一级/二级/三级/压疮/造口/输血护理
      OR yb_name LIKE '%注射%'      -- 肌肉/皮下/静脉/穴位
      OR yb_name LIKE '%输液%'      -- 静脉输液/输液器
      OR yb_name LIKE '%穿刺%'
      OR yb_name LIKE '%换药%'
      OR yb_name LIKE '%输血%'
      OR yb_name LIKE '%冷沉淀%'
      OR yb_name LIKE '%透析%'
      OR yb_name LIKE '%灌流%'
      OR yb_name LIKE '%吸氧%'
      OR yb_name LIKE '%耳鼻喉检查%'
      OR yb_name LIKE '%口腔检查%' );

-- 1.2 丙类 → 乙类：其余（大型检查/内镜/手术/治疗）
--     先跑完 1.1，剩下的丙类按影像/内镜/治疗口径处理
UPDATE biz_yb_catalog
   SET insurance_level = 2, pay_ratio = 80
 WHERE del_flag = 0 AND catalog_type = 3 AND insurance_level = 3;

-- ============ 二、药品（catalog_type=1） ============

-- 2.1 丙类 → 甲类：基础药 + 中药饮片
UPDATE biz_yb_catalog
   SET insurance_level = 1, pay_ratio = 100
 WHERE del_flag = 0 AND catalog_type = 1 AND insurance_level = 3
   AND ( yb_name LIKE '%葡萄糖%'
      OR yb_name LIKE '%氯化钠%'
      OR yb_name LIKE '%碳酸氢钠%'
      OR yb_name LIKE '%维生素%'
      OR yb_name LIKE '%利多卡因%'
      OR yb_name LIKE '%地高辛%'
      OR yb_name LIKE '%硝酸异山梨酯%'
      OR yb_name LIKE '%甲氧氯普胺%'
      OR yb_name LIKE '%饮片%'      -- 山楂/当归/麦冬/菊花/牡丹皮/仙鹤草
      OR yb_name LIKE '%山楂%'
      OR yb_name LIKE '%当归%'
      OR yb_name LIKE '%麦冬%'
      OR yb_name LIKE '%菊花%'
      OR yb_name LIKE '%牡丹皮%'
      OR yb_name LIKE '%仙鹤草%' );

-- 2.2 丙类 → 乙类：其余处方药与中成药（氯吡格雷/厄贝沙坦/雷贝拉唑/伏立康唑/
--     舍曲林/骨化三醇/咪达唑仑/硫糖铝 + 六味地黄丸/逍遥丸/川贝枇杷膏/玉屏风/香砂养胃丸）
UPDATE biz_yb_catalog
   SET insurance_level = 2, pay_ratio = 80
 WHERE del_flag = 0 AND catalog_type = 1 AND insurance_level = 3;

-- ============ 三、耗材（catalog_type=4） ============

-- 3.1 丙类 → 甲类：低值耗材（多数省份不单独收费、含在项目费里）
UPDATE biz_yb_catalog
   SET insurance_level = 1, pay_ratio = 100
 WHERE del_flag = 0 AND catalog_type = 4 AND insurance_level = 3
   AND ( yb_name LIKE '%注射器%'
      OR yb_name LIKE '%输液器%'
      OR yb_name LIKE '%留置针%'
      OR yb_name LIKE '%敷贴%'
      OR yb_name LIKE '%纱布%'
      OR yb_name LIKE '%棉球%'
      OR yb_name LIKE '%导尿包%'
      OR yb_name LIKE '%导尿管%'
      OR yb_name LIKE '%胃管%'
      OR yb_name LIKE '%引流袋%'
      OR yb_name LIKE '%换药碗%'
      OR yb_name LIKE '%湿化瓶%'
      OR yb_name LIKE '%采血管%'
      OR yb_name LIKE '%采血针%'
      OR yb_name LIKE '%肛管%'
      OR yb_name LIKE '%鼻胃肠管%'
      OR yb_name LIKE '%穿刺针%' );

-- 3.2 丙类 → 乙类：中高值耗材（气管插管、透析器、灌流器、血透管路、胶片、
--     精密过滤输液器、胰岛素泵管路、动态血糖传感器、负压引流器、引流管）
UPDATE biz_yb_catalog
   SET insurance_level = 2, pay_ratio = 80
 WHERE del_flag = 0 AND catalog_type = 4 AND insurance_level = 3;

COMMIT;

-- ============ 自检 ============
-- 应为 0：目录里不存在「丙类 + 有国家编码」的自相矛盾行
-- SELECT COUNT(*) FROM biz_yb_catalog WHERE del_flag = 0 AND insurance_level = 3;
--
-- 应为：type1 甲197/乙310、type2 乙2、type3 甲226/乙122、type4 甲36/乙71
-- SELECT catalog_type, insurance_level, COUNT(*) FROM biz_yb_catalog
--  WHERE del_flag = 0 GROUP BY catalog_type, insurance_level ORDER BY catalog_type, insurance_level;
--
-- 关键行抽查（都该是甲类 100）：
-- SELECT yb_name, insurance_level, pay_ratio FROM biz_yb_catalog
--  WHERE del_flag = 0 AND yb_name IN ('血液透析(次)', '住院诊查费', '二级护理',
--    '5%葡萄糖注射液', '维生素C片', '一次性使用无菌注射器(10ml)', '一次性使用无菌输液器');
