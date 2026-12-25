-- 690 术式目录挂默认器械包（排台带出「器械包需求单」的前置主数据）
-- 背景：689 已建 biz_cssd_demand 与 sys_operation_catalog.pack_template_ids，但 128 条启用术式
--       一个都没挂包，排台定版后会整批落空（需求单 0 行），功能等于空跑。
-- 口径（真实三甲）：器械包按台次自动带出，靠「术式 → 包模板」这一处主数据，不逐台申领审批。
--       每台手术都要铺巾敷料包，所以全部术式先挂 CSSDP091（手术衣方巾包）作基础包；
--       再按术式名追加对应专科器械包，一台手术就是「基础包 + 专科包」两只。
-- 幂等：追加语句一律以 pack_template_ids = 'CSSDP091' 为起点，重放不会重复追加。
-- 不挂测试术式（DSU/DSL 开头的 UI 验证与验证术式）。

-- 1) 基础铺巾包：全部启用术式
UPDATE sys_operation_catalog
SET pack_template_ids = 'CSSDP091'
WHERE status = 1 AND del_flag = 0
  AND (pack_template_ids IS NULL OR pack_template_ids = '')
  AND item_code NOT LIKE 'DSU%' AND item_code NOT LIKE 'DSL%';

-- 2) 腔镜类（先于同名开腹术式匹配）
UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP023'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%腹腔镜%胆囊%' OR item_name LIKE '%腔镜%胆囊%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP022'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%腹腔镜%阑尾%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP024'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%腹腔镜%疝%' OR item_name LIKE '%腔镜%疝%' OR item_name LIKE '%TAPP%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP020'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%腹腔镜%' AND (item_name LIKE '%卵巢%' OR item_name LIKE '%囊肿剥除%' OR item_name LIKE '%子宫%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP021'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%腹腔镜%' AND (item_name LIKE '%肾%' OR item_name LIKE '%输尿管%' OR item_name LIKE '%膀胱%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP014'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%腹腔镜%' AND item_name LIKE '%肝%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP061'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%胸腔镜%' AND item_name LIKE '%肺%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP059'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%胸腔镜%';

-- 3) 开放手术
UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP060'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%胸腔闭式引流%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP011'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%胃癌%' OR item_name LIKE '%胃切除%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP012'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%结肠切除%' OR item_name LIKE '%直肠%' OR item_name LIKE '%肠切除%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP013'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%阑尾%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP008'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%疝%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP009'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%甲状腺%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP010'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%胆囊%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP015'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%脾%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP016'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%胰%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP017'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%开腹探查%' OR item_name LIKE '%剖腹探查%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP018'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%肛瘘%' OR item_name LIKE '%挂线%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP019'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%痔%';

-- 4) 骨科
UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP026'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%内固定%' OR item_name LIKE '%骨折%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP027'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%全髋%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP028'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%全膝%' OR item_name LIKE '%膝关节置换%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP029'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%椎弓根%' OR item_name LIKE '%腰椎髓核%' OR item_name LIKE '%椎管减压%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP030'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%颈椎前路%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP036'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%关节镜%' OR item_name LIKE '%半月板%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP037'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%清创%' OR item_name LIKE '%植皮%' OR item_name LIKE '%VSD%' OR item_name LIKE '%皮瓣%');

-- 5) 妇产
UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP038'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%剖宫产%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP039'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%子宫切除%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP025'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%宫腔镜%' OR item_name LIKE '%诊刮%');

-- 6) 泌尿
UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP046'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%前列腺%' OR item_name LIKE '%TURP%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP047'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%膀胱肿瘤%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP048'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%经皮肾镜%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP050'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%包皮%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP051'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%输尿管支架%' OR item_name LIKE '%输尿管镜%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP052'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%肾穿刺%';

-- 7) 神经外科
UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP053'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%开颅%' OR item_name LIKE '%颅内血肿%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP054'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%钻孔引流%' OR item_name LIKE '%硬脑膜下%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP056'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%脑室%';

-- 8) 心胸（开胸类，放在胸腔镜之后）
UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP058'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%开胸%' OR item_name LIKE '%冠状动脉%' OR item_name LIKE '%心包%');

-- 9) 眼科 / 口腔 / 深静脉
UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP062'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%白内障%' OR item_name LIKE '%人工晶体%');

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP063'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%翼状胬肉%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP065'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%斜视%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP072'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND item_name LIKE '%阻生牙%';

UPDATE sys_operation_catalog SET pack_template_ids = 'CSSDP091,CSSDP007'
WHERE status = 1 AND del_flag = 0 AND pack_template_ids = 'CSSDP091'
  AND (item_name LIKE '%深静脉%' OR item_name LIKE '%中心静脉置管%' OR item_name LIKE '%输液港%');
