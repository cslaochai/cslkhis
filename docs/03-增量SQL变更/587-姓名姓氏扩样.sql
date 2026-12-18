-- 587 姓名姓氏扩样（长沙麓康医院仿真库 hn_biz_his）
-- 背景：585 的姓名池只用了 50 个高频姓，415 人里王姓 54、张 51、李 49，且无一个冷门姓/复姓。
-- 本次把姓氏池扩到 376 个单姓 + 12 个复姓，分配口径：
--   A 组 20 个人口大姓按权重取 220 人；B 组 80 个常见姓各 1-2 人；
--   C 组冷门姓各保 1 人（优先全院未出现过的）；D 组复姓 5 人（欧阳/司马/上官等）。
-- 结果：195 种姓氏，其中 155 个姓仅出现 1 人。
-- 影响范围：员工姓名 + 邮箱 415 条、账号登录名 + 实名 415 条。工号/岗位/权限不变。
-- 执行：mysql -h192.168.88.132 -uxz_feng -p hn_biz_his < 587-姓名姓氏扩样.sql

UPDATE sys_employee SET emp_name='杭斌哲', email='hangbinzhe@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100001; -- 唐建东 → 杭斌哲
UPDATE sys_user SET user_name='hangbinzhe', real_name='杭斌哲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100001; -- 唐建东 → 杭斌哲 / hangbinzhe
UPDATE sys_employee SET emp_name='高曼瑾', email='gaomanjin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100002; -- 梁艳婷 → 高曼瑾
UPDATE sys_user SET user_name='gaomanjin', real_name='高曼瑾', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100002; -- 梁艳婷 → 高曼瑾 / gaomanjin
UPDATE sys_employee SET emp_name='赵燕涵', email='zhaoyanhan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100003; -- 梁梅媛 → 赵燕涵
UPDATE sys_user SET user_name='zhaoyanhan', real_name='赵燕涵', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100003; -- 梁梅媛 → 赵燕涵 / zhaoyanhan
UPDATE sys_employee SET emp_name='杨慧华', email='yanghuihua@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100004; -- 肖青琪 → 杨慧华
UPDATE sys_user SET user_name='yanghuihua', real_name='杨慧华', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100004; -- 肖青琪 → 杨慧华 / yanghuihua
UPDATE sys_employee SET emp_name='巴瑶妍', email='bayaoyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100005; -- 韩颖敏 → 巴瑶妍
UPDATE sys_user SET user_name='bayaoyan', real_name='巴瑶妍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100005; -- 韩颖敏 → 巴瑶妍 / bayaoyan
UPDATE sys_employee SET emp_name='王雯玥', email='wangwenyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100006; -- 曹宁梅 → 王雯玥
UPDATE sys_user SET user_name='wangwenyue', real_name='王雯玥', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100006; -- 曹宁梅 → 王雯玥 / wangwenyue
UPDATE sys_employee SET emp_name='王怡敏', email='wangyimin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100007; -- 于佳蓉 → 王怡敏
UPDATE sys_user SET user_name='wangyimin', real_name='王怡敏', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100007; -- 于佳蓉 → 王怡敏 / wangyimin
UPDATE sys_employee SET emp_name='李珂妍', email='likeyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100008; -- 罗英思 → 李珂妍
UPDATE sys_user SET user_name='likeyan', real_name='李珂妍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100008; -- 罗英思 → 李珂妍 / likeyan
UPDATE sys_employee SET emp_name='范莉艺', email='fanliyi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100009; -- 谢芳春 → 范莉艺
UPDATE sys_user SET user_name='fanliyi', real_name='范莉艺', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100009; -- 谢芳春 → 范莉艺 / fanliyi
UPDATE sys_employee SET emp_name='战桐青', email='zhantongqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100010; -- 郑琴玲 → 战桐青
UPDATE sys_user SET user_name='zhantongqing', real_name='战桐青', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100010; -- 郑琴玲 → 战桐青 / zhantongqing
UPDATE sys_employee SET emp_name='魏澜晴', email='weilanqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100011; -- 韩兰青 → 魏澜晴
UPDATE sys_user SET user_name='weilanqing', real_name='魏澜晴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100011; -- 韩兰青 → 魏澜晴 / weilanqing
UPDATE sys_employee SET emp_name='江馨珂', email='jiangxinke@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100012; -- 郑媛悦 → 江馨珂
UPDATE sys_user SET user_name='jiangxinke', real_name='江馨珂', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100012; -- 郑媛悦 → 江馨珂 / jiangxinke
UPDATE sys_employee SET emp_name='那璇春', email='naxuanchun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100013; -- 谢思鑫 → 那璇春
UPDATE sys_user SET user_name='naxuanchun', real_name='那璇春', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100013; -- 谢思鑫 → 那璇春 / naxuanchun
UPDATE sys_employee SET emp_name='徐珂璐', email='xukelu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100014; -- 宋鑫娟 → 徐珂璐
UPDATE sys_user SET user_name='xukelu', real_name='徐珂璐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100014; -- 宋鑫娟 → 徐珂璐 / xukelu
UPDATE sys_employee SET emp_name='陈桐沁', email='chentongqin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100015; -- 唐华倩 → 陈桐沁
UPDATE sys_user SET user_name='chentongqin', real_name='陈桐沁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100015; -- 唐华倩 → 陈桐沁 / chentongqin
UPDATE sys_employee SET emp_name='罗菲雅', email='luofeiya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100016; -- 韩萍颖 → 罗菲雅
UPDATE sys_user SET user_name='luofeiya', real_name='罗菲雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100016; -- 韩萍颖 → 罗菲雅 / luofeiya
UPDATE sys_employee SET emp_name='黄秀馨', email='huangxiuxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100017; -- 冯慧雅 → 黄秀馨
UPDATE sys_user SET user_name='huangxiuxin', real_name='黄秀馨', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100017; -- 冯慧雅 → 黄秀馨 / huangxiuxin
UPDATE sys_employee SET emp_name='胡娴蕾', email='huxianlei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100018; -- 曾珍华 → 胡娴蕾
UPDATE sys_user SET user_name='huxianlei', real_name='胡娴蕾', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100018; -- 曾珍华 → 胡娴蕾 / huxianlei
UPDATE sys_employee SET emp_name='门晴青', email='menqingqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100019; -- 田怡红 → 门晴青
UPDATE sys_user SET user_name='menqingqing', real_name='门晴青', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100019; -- 田怡红 → 门晴青 / menqingqing
UPDATE sys_employee SET emp_name='盛慧华', email='shenghuihua@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100020; -- 于语云 → 盛慧华
UPDATE sys_user SET user_name='shenghuihua', real_name='盛慧华', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100020; -- 于语云 → 盛慧华 / shenghuihua
UPDATE sys_employee SET emp_name='辜霞兰', email='guxialan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100021; -- 罗洁宁 → 辜霞兰
UPDATE sys_user SET user_name='guxialan', real_name='辜霞兰', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100021; -- 罗洁宁 → 辜霞兰 / guxialan
UPDATE sys_employee SET emp_name='宋雅云', email='songyayun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100022; -- 郑敏月 → 宋雅云
UPDATE sys_user SET user_name='songyayun', real_name='宋雅云', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100022; -- 郑敏月 → 宋雅云 / songyayun
UPDATE sys_employee SET emp_name='米丹菲', email='midanfei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100023; -- 梁玲萍 → 米丹菲
UPDATE sys_user SET user_name='midanfei', real_name='米丹菲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100023; -- 梁玲萍 → 米丹菲 / midanfei
UPDATE sys_employee SET emp_name='厉青馨', email='liqingxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100024; -- 梁倩丹 → 厉青馨
UPDATE sys_user SET user_name='liqingxin', real_name='厉青馨', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100024; -- 梁倩丹 → 厉青馨 / liqingxin
UPDATE sys_employee SET emp_name='王梅莉', email='wangmeili@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100025; -- 梁云欣 → 王梅莉
UPDATE sys_user SET user_name='wangmeili', real_name='王梅莉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100025; -- 梁云欣 → 王梅莉 / wangmeili
UPDATE sys_employee SET emp_name='杨蓉婷', email='yangrongting@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100026; -- 王欣佳 → 杨蓉婷
UPDATE sys_user SET user_name='yangrongting', real_name='杨蓉婷', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100026; -- 王欣佳 → 杨蓉婷 / yangrongting
UPDATE sys_employee SET emp_name='王媛澜', email='wangyuanlan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100027; -- 王舒丽 → 王媛澜
UPDATE sys_user SET user_name='wangyuanlan', real_name='王媛澜', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100027; -- 王舒丽 → 王媛澜 / wangyuanlan
UPDATE sys_employee SET emp_name='朱桐梅', email='zhutongmei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100028; -- 王清慧 → 朱桐梅
UPDATE sys_user SET user_name='zhutongmei', real_name='朱桐梅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100028; -- 王清慧 → 朱桐梅 / zhutongmei
UPDATE sys_employee SET emp_name='黄璇蕾', email='huangxuanlei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100029; -- 王艳悦 → 黄璇蕾
UPDATE sys_user SET user_name='huangxuanlei', real_name='黄璇蕾', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100029; -- 王艳悦 → 黄璇蕾 / huangxuanlei
UPDATE sys_employee SET emp_name='邹雅洁', email='zouyajie@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100030; -- 王燕舒 → 邹雅洁
UPDATE sys_user SET user_name='zouyajie', real_name='邹雅洁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100030; -- 王燕舒 → 邹雅洁 / zouyajie
UPDATE sys_employee SET emp_name='周妍云', email='zhouyanyun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100031; -- 王婷英 → 周妍云
UPDATE sys_user SET user_name='zhouyanyun', real_name='周妍云', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100031; -- 王婷英 → 周妍云 / zhouyanyun
UPDATE sys_employee SET emp_name='张玥涵', email='zhangyuehan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100032; -- 王蓉霞 → 张玥涵
UPDATE sys_user SET user_name='zhangyuehan', real_name='张玥涵', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100032; -- 王蓉霞 → 张玥涵 / zhangyuehan
UPDATE sys_employee SET emp_name='但雪蕊', email='danxuerui@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100033; -- 王悦珍 → 但雪蕊
UPDATE sys_user SET user_name='danxuerui', real_name='但雪蕊', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100033; -- 王悦珍 → 但雪蕊 / danxuerui
UPDATE sys_employee SET emp_name='亢艳珍', email='kangyanzhen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100034; -- 王雅嘉 → 亢艳珍
UPDATE sys_user SET user_name='kangyanzhen', real_name='亢艳珍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100034; -- 王雅嘉 → 亢艳珍 / kangyanzhen
UPDATE sys_employee SET emp_name='顾怡璇', email='guyixuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100035; -- 王月清 → 顾怡璇
UPDATE sys_user SET user_name='guyixuan', real_name='顾怡璇', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100035; -- 王月清 → 顾怡璇 / guyixuan
UPDATE sys_employee SET emp_name='雷青雅', email='leiqingya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100036; -- 王芳红 → 雷青雅
UPDATE sys_user SET user_name='leiqingya', real_name='雷青雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100036; -- 王芳红 → 雷青雅 / leiqingya
UPDATE sys_employee SET emp_name='明妍丽', email='mingyanli@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100037; -- 王霞雪 → 明妍丽
UPDATE sys_user SET user_name='mingyanli', real_name='明妍丽', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100037; -- 王霞雪 → 明妍丽 / mingyanli
UPDATE sys_employee SET emp_name='尹红娴', email='yinhongxian@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100038; -- 王雪怡 → 尹红娴
UPDATE sys_user SET user_name='yinhongxian', real_name='尹红娴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100038; -- 王雪怡 → 尹红娴 / yinhongxian
UPDATE sys_employee SET emp_name='田汐舒', email='tianxishu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100039; -- 王洁琳 → 田汐舒
UPDATE sys_user SET user_name='tianxishu', real_name='田汐舒', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100039; -- 王洁琳 → 田汐舒 / tianxishu
UPDATE sys_employee SET emp_name='周婷琳', email='zhoutinglin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100040; -- 王妍静 → 周婷琳
UPDATE sys_user SET user_name='zhoutinglin', real_name='周婷琳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100040; -- 王妍静 → 周婷琳 / zhoutinglin
UPDATE sys_employee SET emp_name='陈涵倩', email='chenhanqian@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100041; -- 王琪琴 → 陈涵倩
UPDATE sys_user SET user_name='chenhanqian', real_name='陈涵倩', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100041; -- 王琪琴 → 陈涵倩 / chenhanqian
UPDATE sys_employee SET emp_name='何宁蕊', email='heningrui@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100042; -- 王春洁 → 何宁蕊
UPDATE sys_user SET user_name='heningrui', real_name='何宁蕊', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100042; -- 王春洁 → 何宁蕊 / heningrui
UPDATE sys_employee SET emp_name='徐琪婉', email='xuqiwan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100043; -- 王娟语 → 徐琪婉
UPDATE sys_user SET user_name='xuqiwan', real_name='徐琪婉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100043; -- 王娟语 → 徐琪婉 / xuqiwan
UPDATE sys_employee SET emp_name='吴玥蓉', email='wuyuerong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100044; -- 王慧丽 → 吴玥蓉
UPDATE sys_user SET user_name='wuyuerong', real_name='吴玥蓉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100044; -- 王慧丽 → 吴玥蓉 / wuyuerong
UPDATE sys_employee SET emp_name='杨璐丹', email='yangludan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100045; -- 王丹燕 → 杨璐丹
UPDATE sys_user SET user_name='yangludan', real_name='杨璐丹', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100045; -- 王丹燕 → 杨璐丹 / yangludan
UPDATE sys_employee SET emp_name='黄宁嘉', email='huangningjia@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100046; -- 王怡莉 → 黄宁嘉
UPDATE sys_user SET user_name='huangningjia', real_name='黄宁嘉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100046; -- 王怡莉 → 黄宁嘉 / huangningjia
UPDATE sys_employee SET emp_name='陈璇玲', email='chenxuanling@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100047; -- 王嘉妍 → 陈璇玲
UPDATE sys_user SET user_name='chenxuanling', real_name='陈璇玲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100047; -- 王嘉妍 → 陈璇玲 / chenxuanling
UPDATE sys_employee SET emp_name='胡雪珂', email='huxueke@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100048; -- 王琳洁 → 胡雪珂
UPDATE sys_user SET user_name='huxueke', real_name='胡雪珂', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100048; -- 王琳洁 → 胡雪珂 / huxueke
UPDATE sys_employee SET emp_name='罗艺敏', email='luoyimin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100049; -- 王娟倩 → 罗艺敏
UPDATE sys_user SET user_name='luoyimin', real_name='罗艺敏', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100049; -- 王娟倩 → 罗艺敏 / luoyimin
UPDATE sys_employee SET emp_name='刘莉萍', email='liuliping@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100050; -- 王艳婷 → 刘莉萍
UPDATE sys_user SET user_name='liuliping', real_name='刘莉萍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100050; -- 王艳婷 → 刘莉萍 / liuliping
UPDATE sys_employee SET emp_name='王婉怡', email='wangwanyi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100051; -- 王梅媛 → 王婉怡
UPDATE sys_user SET user_name='wangwanyi', real_name='王婉怡', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100051; -- 王梅媛 → 王婉怡 / wangwanyi
UPDATE sys_employee SET emp_name='许晴怡', email='xuqingyi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100052; -- 王青琪 → 许晴怡
UPDATE sys_user SET user_name='xuqingyi', real_name='许晴怡', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100052; -- 王青琪 → 许晴怡 / xuqingyi
UPDATE sys_employee SET emp_name='王霞珂', email='wangxiake@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100053; -- 王欣芳 → 王霞珂
UPDATE sys_user SET user_name='wangxiake', real_name='王霞珂', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100053; -- 王欣芳 → 王霞珂 / wangxiake
UPDATE sys_employee SET emp_name='邓媛菲', email='dengyuanfei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100054; -- 王宁梅 → 邓媛菲
UPDATE sys_user SET user_name='dengyuanfei', real_name='邓媛菲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100054; -- 王宁梅 → 邓媛菲 / dengyuanfei
UPDATE sys_employee SET emp_name='朱雯莉', email='zhuwenli@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100055; -- 王佳蓉 → 朱雯莉
UPDATE sys_user SET user_name='zhuwenli', real_name='朱雯莉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100055; -- 王佳蓉 → 朱雯莉 / zhuwenli
UPDATE sys_employee SET emp_name='杨佳珍', email='yangjiazhen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100056; -- 王英思 → 杨佳珍
UPDATE sys_user SET user_name='yangjiazhen', real_name='杨佳珍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100056; -- 王英思 → 杨佳珍 / yangjiazhen
UPDATE sys_employee SET emp_name='郭雪宁', email='guoxuening@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100057; -- 王芳春 → 郭雪宁
UPDATE sys_user SET user_name='guoxuening', real_name='郭雪宁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100057; -- 王芳春 → 郭雪宁 / guoxuening
UPDATE sys_employee SET emp_name='王璇舒', email='wangxuanshu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100058; -- 王琴玲 → 王璇舒
UPDATE sys_user SET user_name='wangxuanshu', real_name='王璇舒', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100058; -- 王琴玲 → 王璇舒 / wangxuanshu
UPDATE sys_employee SET emp_name='陆汐莉', email='luxili@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100059; -- 王兰青 → 陆汐莉
UPDATE sys_user SET user_name='luxili', real_name='陆汐莉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100059; -- 王兰青 → 陆汐莉 / luxili
UPDATE sys_employee SET emp_name='简慧语', email='jianhuiyu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100060; -- 王媛悦 → 简慧语
UPDATE sys_user SET user_name='jianhuiyu', real_name='简慧语', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100060; -- 王媛悦 → 简慧语 / jianhuiyu
UPDATE sys_employee SET emp_name='姬佳红', email='jijiahong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100061; -- 王思鑫 → 姬佳红
UPDATE sys_user SET user_name='jijiahong', real_name='姬佳红', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100061; -- 王思鑫 → 姬佳红 / jijiahong
UPDATE sys_employee SET emp_name='陈沁欣', email='chenqinxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100062; -- 王鑫娟 → 陈沁欣
UPDATE sys_user SET user_name='chenqinxin', real_name='陈沁欣', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100062; -- 王鑫娟 → 陈沁欣 / chenqinxin
UPDATE sys_employee SET emp_name='金晴莉', email='jinqingli@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100063; -- 王芳莉 → 金晴莉
UPDATE sys_user SET user_name='jinqingli', real_name='金晴莉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100063; -- 王芳莉 → 金晴莉 / jinqingli
UPDATE sys_employee SET emp_name='吴媛珍', email='wuyuanzhen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100064; -- 王萍颖 → 吴媛珍
UPDATE sys_user SET user_name='wuyuanzhen', real_name='吴媛珍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100064; -- 王萍颖 → 吴媛珍 / wuyuanzhen
UPDATE sys_employee SET emp_name='周琪汐', email='zhouqixi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100065; -- 王慧雅 → 周琪汐
UPDATE sys_user SET user_name='zhouqixi', real_name='周琪汐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100065; -- 王慧雅 → 周琪汐 / zhouqixi
UPDATE sys_employee SET emp_name='漆芳悦', email='qifangyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100066; -- 王珍华 → 漆芳悦
UPDATE sys_user SET user_name='qifangyue', real_name='漆芳悦', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100066; -- 王珍华 → 漆芳悦 / qifangyue
UPDATE sys_employee SET emp_name='孙华琪', email='sunhuaqi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100067; -- 王怡红 → 孙华琪
UPDATE sys_user SET user_name='sunhuaqi', real_name='孙华琪', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100067; -- 王怡红 → 孙华琪 / sunhuaqi
UPDATE sys_employee SET emp_name='薛丽婷', email='xueliting@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100068; -- 王语云 → 薛丽婷
UPDATE sys_user SET user_name='xueliting', real_name='薛丽婷', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100068; -- 王语云 → 薛丽婷 / xueliting
UPDATE sys_employee SET emp_name='付悦舒', email='fuyueshu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100069; -- 王洁宁 → 付悦舒
UPDATE sys_user SET user_name='fuyueshu', real_name='付悦舒', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100069; -- 王洁宁 → 付悦舒 / fuyueshu
UPDATE sys_employee SET emp_name='马璇春', email='maxuanchun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100070; -- 王敏月 → 马璇春
UPDATE sys_user SET user_name='maxuanchun', real_name='马璇春', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100070; -- 王敏月 → 马璇春 / maxuanchun
UPDATE sys_employee SET emp_name='普嘉芳', email='pujiafang@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100071; -- 王玲萍 → 普嘉芳
UPDATE sys_user SET user_name='pujiafang', real_name='普嘉芳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100071; -- 王玲萍 → 普嘉芳 / pujiafang
UPDATE sys_employee SET emp_name='尧薇梅', email='yaoweimei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100072; -- 王倩丹 → 尧薇梅
UPDATE sys_user SET user_name='yaoweimei', real_name='尧薇梅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100072; -- 王倩丹 → 尧薇梅 / yaoweimei
UPDATE sys_employee SET emp_name='凌慧清', email='linghuiqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100073; -- 王云欣 → 凌慧清
UPDATE sys_user SET user_name='linghuiqing', real_name='凌慧清', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100073; -- 王云欣 → 凌慧清 / linghuiqing
UPDATE sys_employee SET emp_name='陈蕊雅', email='chenruiya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100074; -- 王嘉春 → 陈蕊雅
UPDATE sys_user SET user_name='chenruiya', real_name='陈蕊雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100074; -- 王嘉春 → 陈蕊雅 / chenruiya
UPDATE sys_employee SET emp_name='钟雯菲', email='zhongwenfei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100075; -- 王琳玲 → 钟雯菲
UPDATE sys_user SET user_name='zhongwenfei', real_name='钟雯菲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100075; -- 王琳玲 → 钟雯菲 / zhongwenfei
UPDATE sys_employee SET emp_name='张妍艳', email='zhangyanyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100076; -- 王敏洁 → 张妍艳
UPDATE sys_user SET user_name='zhangyanyan', real_name='张妍艳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100076; -- 王敏洁 → 张妍艳 / zhangyanyan
UPDATE sys_employee SET emp_name='王慧静', email='wanghuijing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100077; -- 王玲语 → 王慧静
UPDATE sys_user SET user_name='wanghuijing', real_name='王慧静', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100077; -- 王玲语 → 王慧静 / wanghuijing
UPDATE sys_employee SET emp_name='覃琪蕊', email='qinqirui@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100078; -- 王梅鑫 → 覃琪蕊
UPDATE sys_user SET user_name='qinqirui', real_name='覃琪蕊', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100078; -- 王梅鑫 → 覃琪蕊 / qinqirui
UPDATE sys_employee SET emp_name='钱霞慧', email='qianxiahui@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100079; -- 王青娟 → 钱霞慧
UPDATE sys_user SET user_name='qianxiahui', real_name='钱霞慧', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100079; -- 王青娟 → 钱霞慧 / qianxiahui
UPDATE sys_employee SET emp_name='王薇艺', email='wangweiyi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100080; -- 李蓉霞 → 王薇艺
UPDATE sys_user SET user_name='wangweiyi', real_name='王薇艺', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100080; -- 李蓉霞 → 王薇艺 / wangweiyi
UPDATE sys_employee SET emp_name='来欣桐', email='laixintong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100081; -- 李悦珍 → 来欣桐
UPDATE sys_user SET user_name='laixintong', real_name='来欣桐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100081; -- 李悦珍 → 来欣桐 / laixintong
UPDATE sys_employee SET emp_name='刘琪丹', email='liuqidan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100082; -- 李雅嘉 → 刘琪丹
UPDATE sys_user SET user_name='liuqidan', real_name='刘琪丹', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100082; -- 李雅嘉 → 刘琪丹 / liuqidan
UPDATE sys_employee SET emp_name='曾舒青', email='zengshuqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100083; -- 李月清 → 曾舒青
UPDATE sys_user SET user_name='zengshuqing', real_name='曾舒青', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100083; -- 李月清 → 曾舒青 / zengshuqing
UPDATE sys_employee SET emp_name='赵婉洁', email='zhaowanjie@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100084; -- 李丽芳 → 赵婉洁
UPDATE sys_user SET user_name='zhaowanjie', real_name='赵婉洁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100084; -- 李丽芳 → 赵婉洁 / zhaowanjie
UPDATE sys_employee SET emp_name='朱然霞', email='zhuranxia@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100085; -- 李霞雪 → 朱然霞
UPDATE sys_user SET user_name='zhuranxia', real_name='朱然霞', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100085; -- 李霞雪 → 朱然霞 / zhuranxia
UPDATE sys_employee SET emp_name='居兰清', email='julanqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100086; -- 李雪怡 → 居兰清
UPDATE sys_user SET user_name='julanqing', real_name='居兰清', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100086; -- 李雪怡 → 居兰清 / julanqing
UPDATE sys_employee SET emp_name='王桐馨', email='wangtongxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100087; -- 李洁琳 → 王桐馨
UPDATE sys_user SET user_name='wangtongxin', real_name='王桐馨', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100087; -- 李洁琳 → 王桐馨 / wangtongxin
UPDATE sys_employee SET emp_name='杨瑶丹', email='yangyaodan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100088; -- 李妍静 → 杨瑶丹
UPDATE sys_user SET user_name='yangyaodan', real_name='杨瑶丹', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100088; -- 李妍静 → 杨瑶丹 / yangyaodan
UPDATE sys_employee SET emp_name='杨妍娟', email='yangyanjuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100089; -- 李琪琴 → 杨妍娟
UPDATE sys_user SET user_name='yangyanjuan', real_name='杨妍娟', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100089; -- 李琪琴 → 杨妍娟 / yangyanjuan
UPDATE sys_employee SET emp_name='冼语雅', email='xianyuya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100090; -- 李春洁 → 冼语雅
UPDATE sys_user SET user_name='xianyuya', real_name='冼语雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100090; -- 李春洁 → 冼语雅 / xianyuya
UPDATE sys_employee SET emp_name='陶璇晴', email='taoxuanqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100091; -- 李娟语 → 陶璇晴
UPDATE sys_user SET user_name='taoxuanqing', real_name='陶璇晴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100091; -- 李娟语 → 陶璇晴 / taoxuanqing
UPDATE sys_employee SET emp_name='夏璇语', email='xiaxuanyu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100092; -- 李红秀 → 夏璇语
UPDATE sys_user SET user_name='xiaxuanyu', real_name='夏璇语', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100092; -- 李红秀 → 夏璇语 / xiaxuanyu
UPDATE sys_employee SET emp_name='向洁汐', email='xiangjiexi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100093; -- 李丹燕 → 向洁汐
UPDATE sys_user SET user_name='xiangjiexi', real_name='向洁汐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100093; -- 李丹燕 → 向洁汐 / xiangjiexi
UPDATE sys_employee SET emp_name='杨清雅', email='yangqingya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100094; -- 李莉兰 → 杨清雅
UPDATE sys_user SET user_name='yangqingya', real_name='杨清雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100094; -- 李莉兰 → 杨清雅 / yangqingya
UPDATE sys_employee SET emp_name='李娟秀', email='lijuanxiu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100095; -- 李嘉妍 → 李娟秀
UPDATE sys_user SET user_name='lijuanxiu', real_name='李娟秀', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100095; -- 李嘉妍 → 李娟秀 / lijuanxiu
UPDATE sys_employee SET emp_name='高雪珍', email='gaoxuezhen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100096; -- 李琳洁 → 高雪珍
UPDATE sys_user SET user_name='gaoxuezhen', real_name='高雪珍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100096; -- 李琳洁 → 高雪珍 / gaoxuezhen
UPDATE sys_employee SET emp_name='唐婷清', email='tangtingqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100097; -- 李秀艳 → 唐婷清
UPDATE sys_user SET user_name='tangtingqing', real_name='唐婷清', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100097; -- 李秀艳 → 唐婷清 / tangtingqing
UPDATE sys_employee SET emp_name='刘梅佳', email='liumeijia@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100098; -- 李艳婷 → 刘梅佳
UPDATE sys_user SET user_name='liumeijia', real_name='刘梅佳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100098; -- 李艳婷 → 刘梅佳 / liumeijia
UPDATE sys_employee SET emp_name='汤曼春', email='tangmanchun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100099; -- 李梅媛 → 汤曼春
UPDATE sys_user SET user_name='tangmanchun', real_name='汤曼春', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100099; -- 李梅媛 → 汤曼春 / tangmanchun
UPDATE sys_employee SET emp_name='闫莉怡', email='yanliyi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100100; -- 李青琪 → 闫莉怡
UPDATE sys_user SET user_name='yanliyi', real_name='闫莉怡', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100100; -- 李青琪 → 闫莉怡 / yanliyi
UPDATE sys_employee SET emp_name='张玥怡', email='zhangyueyi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100101; -- 李颖敏 → 张玥怡
UPDATE sys_user SET user_name='zhangyueyi', real_name='张玥怡', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100101; -- 李颖敏 → 张玥怡 / zhangyueyi
UPDATE sys_employee SET emp_name='公孙雪雯', email='gongsunxuewen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100102; -- 李宁梅 → 公孙雪雯
UPDATE sys_user SET user_name='gongsunxuewen', real_name='公孙雪雯', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100102; -- 李宁梅 → 公孙雪雯 / gongsunxuewen
UPDATE sys_employee SET emp_name='劳雪蕾', email='laoxuelei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100103; -- 李佳蓉 → 劳雪蕾
UPDATE sys_user SET user_name='laoxuelei', real_name='劳雪蕾', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100103; -- 李佳蓉 → 劳雪蕾 / laoxuelei
UPDATE sys_employee SET emp_name='孔瑾琳', email='kongjinlin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100104; -- 李英思 → 孔瑾琳
UPDATE sys_user SET user_name='kongjinlin', real_name='孔瑾琳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100104; -- 李英思 → 孔瑾琳 / kongjinlin
UPDATE sys_employee SET emp_name='梁佳敏', email='liangjiamin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100105; -- 李芳春 → 梁佳敏
UPDATE sys_user SET user_name='liangjiamin', real_name='梁佳敏', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100105; -- 李芳春 → 梁佳敏 / liangjiamin
UPDATE sys_employee SET emp_name='胡曼珍', email='humanzhen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100106; -- 李琴玲 → 胡曼珍
UPDATE sys_user SET user_name='humanzhen', real_name='胡曼珍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100106; -- 李琴玲 → 胡曼珍 / humanzhen
UPDATE sys_employee SET emp_name='沈静雅', email='shenjingya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100107; -- 李兰青 → 沈静雅
UPDATE sys_user SET user_name='shenjingya', real_name='沈静雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100107; -- 李兰青 → 沈静雅 / shenjingya
UPDATE sys_employee SET emp_name='林丹媛', email='lindanyuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100108; -- 李媛悦 → 林丹媛
UPDATE sys_user SET user_name='lindanyuan', real_name='林丹媛', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100108; -- 李媛悦 → 林丹媛 / lindanyuan
UPDATE sys_employee SET emp_name='童然丹', email='tongrandan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100109; -- 李思鑫 → 童然丹
UPDATE sys_user SET user_name='tongrandan', real_name='童然丹', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100109; -- 李思鑫 → 童然丹 / tongrandan
UPDATE sys_employee SET emp_name='龙芳瑶', email='longfangyao@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100110; -- 李鑫娟 → 龙芳瑶
UPDATE sys_user SET user_name='longfangyao', real_name='龙芳瑶', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100110; -- 李鑫娟 → 龙芳瑶 / longfangyao
UPDATE sys_employee SET emp_name='黄琳馨', email='huanglinxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100111; -- 李华倩 → 黄琳馨
UPDATE sys_user SET user_name='huanglinxin', real_name='黄琳馨', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100111; -- 李华倩 → 黄琳馨 / huanglinxin
UPDATE sys_employee SET emp_name='哈云海', email='hayunhai@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100112; -- 李辉伟 → 哈云海
UPDATE sys_user SET user_name='hayunhai', real_name='哈云海', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100112; -- 李辉伟 → 哈云海 / hayunhai
UPDATE sys_employee SET emp_name='祁奕涛', email='qiyitao@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100113; -- 李德浩 → 祁奕涛
UPDATE sys_user SET user_name='qiyitao', real_name='祁奕涛', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100113; -- 李德浩 → 祁奕涛 / qiyitao
UPDATE sys_employee SET emp_name='邵杰国', email='shaojieguo@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100114; -- 李飞华 → 邵杰国
UPDATE sys_user SET user_name='shaojieguo', real_name='邵杰国', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100114; -- 李飞华 → 邵杰国 / shaojieguo
UPDATE sys_employee SET emp_name='熊春霞', email='xiongchunxia@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100115; -- 李怡红 → 熊春霞
UPDATE sys_user SET user_name='xiongchunxia', real_name='熊春霞', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100115; -- 李怡红 → 熊春霞 / xiongchunxia
UPDATE sys_employee SET emp_name='孟丽玥', email='mengliyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100116; -- 李语云 → 孟丽玥
UPDATE sys_user SET user_name='mengliyue', real_name='孟丽玥', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100116; -- 李语云 → 孟丽玥 / mengliyue
UPDATE sys_employee SET emp_name='王珊婷', email='wangshanting@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100117; -- 李洁宁 → 王珊婷
UPDATE sys_user SET user_name='wangshanting', real_name='王珊婷', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100117; -- 李洁宁 → 王珊婷 / wangshanting
UPDATE sys_employee SET emp_name='薛兰娴', email='xuelanxian@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100118; -- 李敏月 → 薛兰娴
UPDATE sys_user SET user_name='xuelanxian', real_name='薛兰娴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100118; -- 李敏月 → 薛兰娴 / xuelanxian
UPDATE sys_employee SET emp_name='周晴春', email='zhouqingchun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100119; -- 李玲萍 → 周晴春
UPDATE sys_user SET user_name='zhouqingchun', real_name='周晴春', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100119; -- 李玲萍 → 周晴春 / zhouqingchun
UPDATE sys_employee SET emp_name='谭兰红', email='tanlanhong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100120; -- 李倩丹 → 谭兰红
UPDATE sys_user SET user_name='tanlanhong', real_name='谭兰红', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100120; -- 李倩丹 → 谭兰红 / tanlanhong
UPDATE sys_employee SET emp_name='郭琪思', email='guoqisi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100121; -- 李云欣 → 郭琪思
UPDATE sys_user SET user_name='guoqisi', real_name='郭琪思', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100121; -- 李云欣 → 郭琪思 / guoqisi
UPDATE sys_employee SET emp_name='李婉媛', email='liwanyuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100122; -- 李欣佳 → 李婉媛
UPDATE sys_user SET user_name='liwanyuan', real_name='李婉媛', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100122; -- 李欣佳 → 李婉媛 / liwanyuan
UPDATE sys_employee SET emp_name='杨敏澜', email='yangminlan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100123; -- 李舒丽 → 杨敏澜
UPDATE sys_user SET user_name='yangminlan', real_name='杨敏澜', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100123; -- 李舒丽 → 杨敏澜 / yangminlan
UPDATE sys_employee SET emp_name='黎建澈', email='lijianche@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100124; -- 李柏德 → 黎建澈
UPDATE sys_user SET user_name='lijianche', real_name='黎建澈', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100124; -- 李柏德 → 黎建澈 / lijianche
UPDATE sys_employee SET emp_name='李凯泽', email='likaize@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100125; -- 李伟强 → 李凯泽
UPDATE sys_user SET user_name='likaize', real_name='李凯泽', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100125; -- 李伟强 → 李凯泽 / likaize
UPDATE sys_employee SET emp_name='马鹏志', email='mapengzhi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100126; -- 李峰鹏 → 马鹏志
UPDATE sys_user SET user_name='mapengzhi', real_name='马鹏志', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100126; -- 李峰鹏 → 马鹏志 / mapengzhi
UPDATE sys_employee SET emp_name='虞云琴', email='yuyunqin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100127; -- 李婷英 → 虞云琴
UPDATE sys_user SET user_name='yuyunqin', real_name='虞云琴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100127; -- 李婷英 → 虞云琴 / yuyunqin
UPDATE sys_employee SET emp_name='李颖华', email='liyinghua@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100128; -- 李颖倩 → 李颖华
UPDATE sys_user SET user_name='liyinghua', real_name='李颖华', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100128; -- 李颖倩 → 李颖华 / liyinghua
UPDATE sys_employee SET emp_name='李艳玥', email='liyanyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100129; -- 张悦珍 → 李艳玥
UPDATE sys_user SET user_name='liyanyue', real_name='李艳玥', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100129; -- 张悦珍 → 李艳玥 / liyanyue
UPDATE sys_employee SET emp_name='王曼蕊', email='wangmanrui@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100130; -- 张雅嘉 → 王曼蕊
UPDATE sys_user SET user_name='wangmanrui', real_name='王曼蕊', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100130; -- 张雅嘉 → 王曼蕊 / wangmanrui
UPDATE sys_employee SET emp_name='李蓉云', email='lirongyun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100131; -- 张月清 → 李蓉云
UPDATE sys_user SET user_name='lirongyun', real_name='李蓉云', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100131; -- 张月清 → 李蓉云 / lirongyun
UPDATE sys_employee SET emp_name='麻梅然', email='mameiran@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100132; -- 张丽芳 → 麻梅然
UPDATE sys_user SET user_name='mameiran', real_name='麻梅然', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100132; -- 张丽芳 → 麻梅然 / mameiran
UPDATE sys_employee SET emp_name='吴薇秀', email='wuweixiu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100133; -- 张霞雪 → 吴薇秀
UPDATE sys_user SET user_name='wuweixiu', real_name='吴薇秀', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100133; -- 张霞雪 → 吴薇秀 / wuweixiu
UPDATE sys_employee SET emp_name='何秀梅', email='hexiumei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100134; -- 张雪怡 → 何秀梅
UPDATE sys_user SET user_name='hexiumei', real_name='何秀梅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100134; -- 张雪怡 → 何秀梅 / hexiumei
UPDATE sys_employee SET emp_name='白丹汐', email='baidanxi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100135; -- 张洁琳 → 白丹汐
UPDATE sys_user SET user_name='baidanxi', real_name='白丹汐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100135; -- 张洁琳 → 白丹汐 / baidanxi
UPDATE sys_employee SET emp_name='湛梅雅', email='zhanmeiya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100136; -- 张妍静 → 湛梅雅
UPDATE sys_user SET user_name='zhanmeiya', real_name='湛梅雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100136; -- 张妍静 → 湛梅雅 / zhanmeiya
UPDATE sys_employee SET emp_name='张珍馨', email='zhangzhenxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100137; -- 张琪琴 → 张珍馨
UPDATE sys_user SET user_name='zhangzhenxin', real_name='张珍馨', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100137; -- 张琪琴 → 张珍馨 / zhangzhenxin
UPDATE sys_employee SET emp_name='胡睿松', email='huruisong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100138; -- 张凯志 → 胡睿松
UPDATE sys_user SET user_name='huruisong', real_name='胡睿松', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100138; -- 张凯志 → 胡睿松 / huruisong
UPDATE sys_employee SET emp_name='李汐清', email='lixiqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100139; -- 张娟语 → 李汐清
UPDATE sys_user SET user_name='lixiqing', real_name='李汐清', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100139; -- 张娟语 → 李汐清 / lixiqing
UPDATE sys_employee SET emp_name='刘艺璇', email='liuyixuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100140; -- 张红秀 → 刘艺璇
UPDATE sys_user SET user_name='liuyixuan', real_name='刘艺璇', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100140; -- 张红秀 → 刘艺璇 / liuyixuan
UPDATE sys_employee SET emp_name='刘汐璐', email='liuxilu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100141; -- 张珍慧 → 刘汐璐
UPDATE sys_user SET user_name='liuxilu', real_name='刘汐璐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100141; -- 张珍慧 → 刘汐璐 / liuxilu
UPDATE sys_employee SET emp_name='林丽雅', email='linliya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100142; -- 张莉兰 → 林丽雅
UPDATE sys_user SET user_name='linliya', real_name='林丽雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100142; -- 张莉兰 → 林丽雅 / linliya
UPDATE sys_employee SET emp_name='刘雅瑶', email='liuyayao@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100143; -- 张嘉妍 → 刘雅瑶
UPDATE sys_user SET user_name='liuyayao', real_name='刘雅瑶', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100143; -- 张嘉妍 → 刘雅瑶 / liuyayao
UPDATE sys_employee SET emp_name='池瑾菲', email='chijinfei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100144; -- 张琳洁 → 池瑾菲
UPDATE sys_user SET user_name='chijinfei', real_name='池瑾菲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100144; -- 张琳洁 → 池瑾菲 / chijinfei
UPDATE sys_employee SET emp_name='韦婷艳', email='weitingyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100145; -- 张秀艳 → 韦婷艳
UPDATE sys_user SET user_name='weitingyan', real_name='韦婷艳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100145; -- 张秀艳 → 韦婷艳 / weitingyan
UPDATE sys_employee SET emp_name='马珊玲', email='mashanling@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100146; -- 张艳婷 → 马珊玲
UPDATE sys_user SET user_name='mashanling', real_name='马珊玲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100146; -- 张艳婷 → 马珊玲 / mashanling
UPDATE sys_employee SET emp_name='陈琴琳', email='chenqinlin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100147; -- 张梅媛 → 陈琴琳
UPDATE sys_user SET user_name='chenqinlin', real_name='陈琴琳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100147; -- 张梅媛 → 陈琴琳 / chenqinlin
UPDATE sys_employee SET emp_name='乔月梅', email='qiaoyuemei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100148; -- 张青琪 → 乔月梅
UPDATE sys_user SET user_name='qiaoyuemei', real_name='乔月梅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100148; -- 张青琪 → 乔月梅 / qiaoyuemei
UPDATE sys_employee SET emp_name='郑媛清', email='zhengyuanqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100149; -- 张颖敏 → 郑媛清
UPDATE sys_user SET user_name='zhengyuanqing', real_name='郑媛清', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100149; -- 张颖敏 → 郑媛清 / zhengyuanqing
UPDATE sys_employee SET emp_name='陈雅岑', email='chenyacen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100150; -- 张宁梅 → 陈雅岑
UPDATE sys_user SET user_name='chenyacen', real_name='陈雅岑', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100150; -- 张宁梅 → 陈雅岑 / chenyacen
UPDATE sys_employee SET emp_name='娄娴桐', email='louxiantong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100151; -- 张佳蓉 → 娄娴桐
UPDATE sys_user SET user_name='louxiantong', real_name='娄娴桐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100151; -- 张佳蓉 → 娄娴桐 / louxiantong
UPDATE sys_employee SET emp_name='王菲雪', email='wangfeixue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100152; -- 张英思 → 王菲雪
UPDATE sys_user SET user_name='wangfeixue', real_name='王菲雪', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100152; -- 张英思 → 王菲雪 / wangfeixue
UPDATE sys_employee SET emp_name='王语宁', email='wangyuning@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100153; -- 张芳春 → 王语宁
UPDATE sys_user SET user_name='wangyuning', real_name='王语宁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100153; -- 张芳春 → 王语宁 / wangyuning
UPDATE sys_employee SET emp_name='都沁蕊', email='duqinrui@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100154; -- 张琴玲 → 都沁蕊
UPDATE sys_user SET user_name='duqinrui', real_name='都沁蕊', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100154; -- 张琴玲 → 都沁蕊 / duqinrui
UPDATE sys_employee SET emp_name='陈婷梅', email='chentingmei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100155; -- 张兰青 → 陈婷梅
UPDATE sys_user SET user_name='chentingmei', real_name='陈婷梅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100155; -- 张兰青 → 陈婷梅 / chentingmei
UPDATE sys_employee SET emp_name='李晴芳', email='liqingfang@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100156; -- 张媛悦 → 李晴芳
UPDATE sys_user SET user_name='liqingfang', real_name='李晴芳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100156; -- 张媛悦 → 李晴芳 / liqingfang
UPDATE sys_employee SET emp_name='莫悦蓉', email='moyuerong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100157; -- 张思鑫 → 莫悦蓉
UPDATE sys_user SET user_name='moyuerong', real_name='莫悦蓉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100157; -- 张思鑫 → 莫悦蓉 / moyuerong
UPDATE sys_employee SET emp_name='叶霞璐', email='yexialu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100158; -- 张鑫娟 → 叶霞璐
UPDATE sys_user SET user_name='yexialu', real_name='叶霞璐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100158; -- 张鑫娟 → 叶霞璐 / yexialu
UPDATE sys_employee SET emp_name='许娟蓉', email='xujuanrong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100159; -- 张华倩 → 许娟蓉
UPDATE sys_user SET user_name='xujuanrong', real_name='许娟蓉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100159; -- 张华倩 → 许娟蓉 / xujuanrong
UPDATE sys_employee SET emp_name='杜薇红', email='duweihong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100160; -- 张萍颖 → 杜薇红
UPDATE sys_user SET user_name='duweihong', real_name='杜薇红', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100160; -- 张萍颖 → 杜薇红 / duweihong
UPDATE sys_employee SET emp_name='惠桐悦', email='huitongyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100161; -- 张慧雅 → 惠桐悦
UPDATE sys_user SET user_name='huitongyue', real_name='惠桐悦', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100161; -- 张慧雅 → 惠桐悦 / huitongyue
UPDATE sys_employee SET emp_name='雍芳媛', email='yongfangyuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100162; -- 张珍华 → 雍芳媛
UPDATE sys_user SET user_name='yongfangyuan', real_name='雍芳媛', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100162; -- 张珍华 → 雍芳媛 / yongfangyuan
UPDATE sys_employee SET emp_name='黄璇桐', email='huangxuantong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100163; -- 张怡红 → 黄璇桐
UPDATE sys_user SET user_name='huangxuantong', real_name='黄璇桐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100163; -- 张怡红 → 黄璇桐 / huangxuantong
UPDATE sys_employee SET emp_name='缪涵怡', email='miaohanyi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100164; -- 张语云 → 缪涵怡
UPDATE sys_user SET user_name='miaohanyi', real_name='缪涵怡', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100164; -- 张语云 → 缪涵怡 / miaohanyi
UPDATE sys_employee SET emp_name='孙兰燕', email='sunlanyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100165; -- 张洁宁 → 孙兰燕
UPDATE sys_user SET user_name='sunlanyan', real_name='孙兰燕', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100165; -- 张洁宁 → 孙兰燕 / sunlanyan
UPDATE sys_employee SET emp_name='李珍琴', email='lizhenqin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100166; -- 张敏月 → 李珍琴
UPDATE sys_user SET user_name='lizhenqin', real_name='李珍琴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100166; -- 张敏月 → 李珍琴 / lizhenqin
UPDATE sys_employee SET emp_name='黄芳珂', email='huangfangke@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100167; -- 张玲萍 → 黄芳珂
UPDATE sys_user SET user_name='huangfangke', real_name='黄芳珂', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100167; -- 张玲萍 → 黄芳珂 / huangfangke
UPDATE sys_employee SET emp_name='陈璇雅', email='chenxuanya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100168; -- 张倩丹 → 陈璇雅
UPDATE sys_user SET user_name='chenxuanya', real_name='陈璇雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100168; -- 张倩丹 → 陈璇雅 / chenxuanya
UPDATE sys_employee SET emp_name='覃莉梅', email='qinlimei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100169; -- 张云欣 → 覃莉梅
UPDATE sys_user SET user_name='qinlimei', real_name='覃莉梅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100169; -- 张云欣 → 覃莉梅 / qinlimei
UPDATE sys_employee SET emp_name='王曼秀', email='wangmanxiu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100170; -- 张欣佳 → 王曼秀
UPDATE sys_user SET user_name='wangmanxiu', real_name='王曼秀', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100170; -- 张欣佳 → 王曼秀 / wangmanxiu
UPDATE sys_employee SET emp_name='阚秀舒', email='kanxiushu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100171; -- 张舒丽 → 阚秀舒
UPDATE sys_user SET user_name='kanxiushu', real_name='阚秀舒', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100171; -- 张舒丽 → 阚秀舒 / kanxiushu
UPDATE sys_employee SET emp_name='陈悦曼', email='chenyueman@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100172; -- 张清慧 → 陈悦曼
UPDATE sys_user SET user_name='chenyueman', real_name='陈悦曼', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100172; -- 张清慧 → 陈悦曼 / chenyueman
UPDATE sys_employee SET emp_name='崔岑琴', email='cuicenqin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100173; -- 张静莉 → 崔岑琴
UPDATE sys_user SET user_name='cuicenqin', real_name='崔岑琴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100173; -- 张静莉 → 崔岑琴 / cuicenqin
UPDATE sys_employee SET emp_name='谢娟悦', email='xiejuanyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100174; -- 张燕舒 → 谢娟悦
UPDATE sys_user SET user_name='xiejuanyue', real_name='谢娟悦', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100174; -- 张燕舒 → 谢娟悦 / xiejuanyue
UPDATE sys_employee SET emp_name='迟瑾云', email='chijinyun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100175; -- 张婷英 → 迟瑾云
UPDATE sys_user SET user_name='chijinyun', real_name='迟瑾云', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100175; -- 张婷英 → 迟瑾云 / chijinyun
UPDATE sys_employee SET emp_name='高娴雅', email='gaoxianya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100176; -- 张蓉霞 → 高娴雅
UPDATE sys_user SET user_name='gaoxianya', real_name='高娴雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100176; -- 张蓉霞 → 高娴雅 / gaoxianya
UPDATE sys_employee SET emp_name='周晴澜', email='zhouqinglan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100177; -- 张宁颖 → 周晴澜
UPDATE sys_user SET user_name='zhouqinglan', real_name='周晴澜', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100177; -- 张宁颖 → 周晴澜 / zhouqinglan
UPDATE sys_employee SET emp_name='李蓉沁', email='lirongqin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100178; -- 张佳雅 → 李蓉沁
UPDATE sys_user SET user_name='lirongqin', real_name='李蓉沁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100178; -- 张佳雅 → 李蓉沁 / lirongqin
UPDATE sys_employee SET emp_name='吴涵菲', email='wuhanfei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100179; -- 张英华 → 吴涵菲
UPDATE sys_user SET user_name='wuhanfei', real_name='吴涵菲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100179; -- 张英华 → 吴涵菲 / wuhanfei
UPDATE sys_employee SET emp_name='马怡燕', email='mayiyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100180; -- 刘丽芳 → 马怡燕
UPDATE sys_user SET user_name='mayiyan', real_name='马怡燕', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100180; -- 刘丽芳 → 马怡燕 / mayiyan
UPDATE sys_employee SET emp_name='侯艺婷', email='houyiting@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100181; -- 刘霞雪 → 侯艺婷
UPDATE sys_user SET user_name='houyiting', real_name='侯艺婷', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100181; -- 刘霞雪 → 侯艺婷 / houyiting
UPDATE sys_employee SET emp_name='马兰澜', email='malanlan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100182; -- 刘雪怡 → 马兰澜
UPDATE sys_user SET user_name='malanlan', real_name='马兰澜', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100182; -- 刘雪怡 → 马兰澜 / malanlan
UPDATE sys_employee SET emp_name='李清桐', email='liqingtong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100183; -- 刘洁琳 → 李清桐
UPDATE sys_user SET user_name='liqingtong', real_name='李清桐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100183; -- 刘洁琳 → 李清桐 / liqingtong
UPDATE sys_employee SET emp_name='万婉汐', email='wanwanxi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100184; -- 刘妍静 → 万婉汐
UPDATE sys_user SET user_name='wanwanxi', real_name='万婉汐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100184; -- 刘妍静 → 万婉汐 / wanwanxi
UPDATE sys_employee SET emp_name='王岑华', email='wangcenhua@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100185; -- 刘琪琴 → 王岑华
UPDATE sys_user SET user_name='wangcenhua', real_name='王岑华', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100185; -- 刘琪琴 → 王岑华 / wangcenhua
UPDATE sys_employee SET emp_name='晁佳嘉', email='chaojiajia@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100186; -- 刘春洁 → 晁佳嘉
UPDATE sys_user SET user_name='chaojiajia', real_name='晁佳嘉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100186; -- 刘春洁 → 晁佳嘉 / chaojiajia
UPDATE sys_employee SET emp_name='张瑶瑾', email='zhangyaojin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100187; -- 刘娟语 → 张瑶瑾
UPDATE sys_user SET user_name='zhangyaojin', real_name='张瑶瑾', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100187; -- 刘娟语 → 张瑶瑾 / zhangyaojin
UPDATE sys_employee SET emp_name='王英雅', email='wangyingya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100188; -- 刘红秀 → 王英雅
UPDATE sys_user SET user_name='wangyingya', real_name='王英雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100188; -- 刘红秀 → 王英雅 / wangyingya
UPDATE sys_employee SET emp_name='刘红玥', email='liuhongyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100189; -- 刘丹燕 → 刘红玥
UPDATE sys_user SET user_name='liuhongyue', real_name='刘红玥', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100189; -- 刘丹燕 → 刘红玥 / liuhongyue
UPDATE sys_employee SET emp_name='焦玲菲', email='jiaolingfei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100190; -- 刘莉兰 → 焦玲菲
UPDATE sys_user SET user_name='jiaolingfei', real_name='焦玲菲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100190; -- 刘莉兰 → 焦玲菲 / jiaolingfei
UPDATE sys_employee SET emp_name='赵蓉岑', email='zhaorongcen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100191; -- 刘嘉妍 → 赵蓉岑
UPDATE sys_user SET user_name='zhaorongcen', real_name='赵蓉岑', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100191; -- 刘嘉妍 → 赵蓉岑 / zhaorongcen
UPDATE sys_employee SET emp_name='马英玲', email='mayingling@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100192; -- 刘琳洁 → 马英玲
UPDATE sys_user SET user_name='mayingling', real_name='马英玲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100192; -- 刘琳洁 → 马英玲 / mayingling
UPDATE sys_employee SET emp_name='蒋语华', email='jiangyuhua@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100193; -- 刘秀艳 → 蒋语华
UPDATE sys_user SET user_name='jiangyuhua', real_name='蒋语华', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100193; -- 刘秀艳 → 蒋语华 / jiangyuhua
UPDATE sys_employee SET emp_name='杨芳宁', email='yangfangning@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100194; -- 刘艳婷 → 杨芳宁
UPDATE sys_user SET user_name='yangfangning', real_name='杨芳宁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100194; -- 刘艳婷 → 杨芳宁 / yangfangning
UPDATE sys_employee SET emp_name='寇思娟', email='kousijuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100195; -- 刘梅媛 → 寇思娟
UPDATE sys_user SET user_name='kousijuan', real_name='寇思娟', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100195; -- 刘梅媛 → 寇思娟 / kousijuan
UPDATE sys_employee SET emp_name='吴秀雯', email='wuxiuwen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100196; -- 刘青琪 → 吴秀雯
UPDATE sys_user SET user_name='wuxiuwen', real_name='吴秀雯', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100196; -- 刘青琪 → 吴秀雯 / wuxiuwen
UPDATE sys_employee SET emp_name='张娟曼', email='zhangjuanman@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100197; -- 刘颖敏 → 张娟曼
UPDATE sys_user SET user_name='zhangjuanman', real_name='张娟曼', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100197; -- 刘颖敏 → 张娟曼 / zhangjuanman
UPDATE sys_employee SET emp_name='张丹婉', email='zhangdanwan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100198; -- 刘宁梅 → 张丹婉
UPDATE sys_user SET user_name='zhangdanwan', real_name='张丹婉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100198; -- 刘宁梅 → 张丹婉 / zhangdanwan
UPDATE sys_employee SET emp_name='富颖娟', email='fuyingjuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100199; -- 刘佳蓉 → 富颖娟
UPDATE sys_user SET user_name='fuyingjuan', real_name='富颖娟', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100199; -- 刘佳蓉 → 富颖娟 / fuyingjuan
UPDATE sys_employee SET emp_name='丛慧婉', email='conghuiwan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100200; -- 刘英思 → 丛慧婉
UPDATE sys_user SET user_name='conghuiwan', real_name='丛慧婉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100200; -- 刘英思 → 丛慧婉 / conghuiwan
UPDATE sys_employee SET emp_name='朱岑舒', email='zhucenshu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100201; -- 刘芳春 → 朱岑舒
UPDATE sys_user SET user_name='zhucenshu', real_name='朱岑舒', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100201; -- 刘芳春 → 朱岑舒 / zhucenshu
UPDATE sys_employee SET emp_name='王雅涵', email='wangyahan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100202; -- 刘琴玲 → 王雅涵
UPDATE sys_user SET user_name='wangyahan', real_name='王雅涵', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100202; -- 刘琴玲 → 王雅涵 / wangyahan
UPDATE sys_employee SET emp_name='佟娴璐', email='tongxianlu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100203; -- 刘兰青 → 佟娴璐
UPDATE sys_user SET user_name='tongxianlu', real_name='佟娴璐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100203; -- 刘兰青 → 佟娴璐 / tongxianlu
UPDATE sys_employee SET emp_name='余语桐', email='yuyutong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100204; -- 刘媛悦 → 余语桐
UPDATE sys_user SET user_name='yuyutong', real_name='余语桐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100204; -- 刘媛悦 → 余语桐 / yuyutong
UPDATE sys_employee SET emp_name='李蕾瑾', email='lileijin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100205; -- 刘思鑫 → 李蕾瑾
UPDATE sys_user SET user_name='lileijin', real_name='李蕾瑾', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100205; -- 刘思鑫 → 李蕾瑾 / lileijin
UPDATE sys_employee SET emp_name='李红玥', email='lihongyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100206; -- 刘鑫娟 → 李红玥
UPDATE sys_user SET user_name='lihongyue', real_name='李红玥', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100206; -- 刘鑫娟 → 李红玥 / lihongyue
UPDATE sys_employee SET emp_name='毛薇燕', email='maoweiyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100207; -- 刘华倩 → 毛薇燕
UPDATE sys_user SET user_name='maoweiyan', real_name='毛薇燕', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100207; -- 刘华倩 → 毛薇燕 / maoweiyan
UPDATE sys_employee SET emp_name='李云蕊', email='liyunrui@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100208; -- 刘萍颖 → 李云蕊
UPDATE sys_user SET user_name='liyunrui', real_name='李云蕊', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100208; -- 刘萍颖 → 李云蕊 / liyunrui
UPDATE sys_employee SET emp_name='段嘉玥', email='duanjiayue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100209; -- 刘慧雅 → 段嘉玥
UPDATE sys_user SET user_name='duanjiayue', real_name='段嘉玥', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100209; -- 刘慧雅 → 段嘉玥 / duanjiayue
UPDATE sys_employee SET emp_name='林艳菲', email='linyanfei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100210; -- 刘珍华 → 林艳菲
UPDATE sys_user SET user_name='linyanfei', real_name='林艳菲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100210; -- 刘珍华 → 林艳菲 / linyanfei
UPDATE sys_employee SET emp_name='秦晴梅', email='qinqingmei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100211; -- 刘怡红 → 秦晴梅
UPDATE sys_user SET user_name='qinqingmei', real_name='秦晴梅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100211; -- 刘怡红 → 秦晴梅 / qinqingmei
UPDATE sys_employee SET emp_name='袁静妍', email='yuanjingyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100212; -- 刘语云 → 袁静妍
UPDATE sys_user SET user_name='yuanjingyan', real_name='袁静妍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100212; -- 刘语云 → 袁静妍 / yuanjingyan
UPDATE sys_employee SET emp_name='吴妍琴', email='wuyanqin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100213; -- 刘洁宁 → 吴妍琴
UPDATE sys_user SET user_name='wuyanqin', real_name='吴妍琴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100213; -- 刘洁宁 → 吴妍琴 / wuyanqin
UPDATE sys_employee SET emp_name='李晴曼', email='liqingman@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100214; -- 刘敏月 → 李晴曼
UPDATE sys_user SET user_name='liqingman', real_name='李晴曼', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100214; -- 刘敏月 → 李晴曼 / liqingman
UPDATE sys_employee SET emp_name='张梅涵', email='zhangmeihan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100215; -- 刘玲萍 → 张梅涵
UPDATE sys_user SET user_name='zhangmeihan', real_name='张梅涵', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100215; -- 刘玲萍 → 张梅涵 / zhangmeihan
UPDATE sys_employee SET emp_name='兰玥洁', email='lanyuejie@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100216; -- 刘倩丹 → 兰玥洁
UPDATE sys_user SET user_name='lanyuejie', real_name='兰玥洁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100216; -- 刘倩丹 → 兰玥洁 / lanyuejie
UPDATE sys_employee SET emp_name='燕敏欣', email='yanminxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100217; -- 刘云欣 → 燕敏欣
UPDATE sys_user SET user_name='yanminxin', real_name='燕敏欣', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100217; -- 刘云欣 → 燕敏欣 / yanminxin
UPDATE sys_employee SET emp_name='姜艳萍', email='jiangyanping@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100218; -- 刘欣佳 → 姜艳萍
UPDATE sys_user SET user_name='jiangyanping', real_name='姜艳萍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100218; -- 刘欣佳 → 姜艳萍 / jiangyanping
UPDATE sys_employee SET emp_name='李蕾华', email='lileihua@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100219; -- 刘舒丽 → 李蕾华
UPDATE sys_user SET user_name='lileihua', real_name='李蕾华', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100219; -- 刘舒丽 → 李蕾华 / lileihua
UPDATE sys_employee SET emp_name='张婷怡', email='zhangtingyi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100220; -- 陈清慧 → 张婷怡
UPDATE sys_user SET user_name='zhangtingyi', real_name='张婷怡', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100220; -- 陈清慧 → 张婷怡 / zhangtingyi
UPDATE sys_employee SET emp_name='吕雪语', email='lvxueyu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100221; -- 陈静莉 → 吕雪语
UPDATE sys_user SET user_name='lvxueyu', real_name='吕雪语', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100221; -- 陈静莉 → 吕雪语 / lvxueyu
UPDATE sys_employee SET emp_name='李玥然', email='liyueran@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100222; -- 陈燕舒 → 李玥然
UPDATE sys_user SET user_name='liyueran', real_name='李玥然', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100222; -- 陈燕舒 → 李玥然 / liyueran
UPDATE sys_employee SET emp_name='张英雅', email='zhangyingya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100223; -- 陈婷英 → 张英雅
UPDATE sys_user SET user_name='zhangyingya', real_name='张英雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100223; -- 陈婷英 → 张英雅 / zhangyingya
UPDATE sys_employee SET emp_name='孙雯澜', email='sunwenlan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100224; -- 陈蓉霞 → 孙雯澜
UPDATE sys_user SET user_name='sunwenlan', real_name='孙雯澜', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100224; -- 陈蓉霞 → 孙雯澜 / sunwenlan
UPDATE sys_employee SET emp_name='鲁曼怡', email='lumanyi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100225; -- 陈悦珍 → 鲁曼怡
UPDATE sys_user SET user_name='lumanyi', real_name='鲁曼怡', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100225; -- 陈悦珍 → 鲁曼怡 / lumanyi
UPDATE sys_employee SET emp_name='支萍英', email='zhipingying@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100226; -- 陈雅嘉 → 支萍英
UPDATE sys_user SET user_name='zhipingying', real_name='支萍英', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100226; -- 陈雅嘉 → 支萍英 / zhipingying
UPDATE sys_employee SET emp_name='郝蕊思', email='haoruisi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100227; -- 陈月清 → 郝蕊思
UPDATE sys_user SET user_name='haoruisi', real_name='郝蕊思', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100227; -- 陈月清 → 郝蕊思 / haoruisi
UPDATE sys_employee SET emp_name='黄媛珂', email='huangyuanke@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100228; -- 陈丽芳 → 黄媛珂
UPDATE sys_user SET user_name='huangyuanke', real_name='黄媛珂', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100228; -- 陈丽芳 → 黄媛珂 / huangyuanke
UPDATE sys_employee SET emp_name='王娴兰', email='wangxianlan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100229; -- 陈霞雪 → 王娴兰
UPDATE sys_user SET user_name='wangxianlan', real_name='王娴兰', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100229; -- 陈霞雪 → 王娴兰 / wangxianlan
UPDATE sys_employee SET emp_name='徐岑雅', email='xucenya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100230; -- 陈兰宁 → 徐岑雅
UPDATE sys_user SET user_name='xucenya', real_name='徐岑雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100230; -- 陈兰宁 → 徐岑雅 / xucenya
UPDATE sys_employee SET emp_name='刘沁媛', email='liuqinyuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100231; -- 陈洁琳 → 刘沁媛
UPDATE sys_user SET user_name='liuqinyuan', real_name='刘沁媛', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100231; -- 陈洁琳 → 刘沁媛 / liuqinyuan
UPDATE sys_employee SET emp_name='刁雯璇', email='diaowenxuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100232; -- 陈妍静 → 刁雯璇
UPDATE sys_user SET user_name='diaowenxuan', real_name='刁雯璇', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100232; -- 陈妍静 → 刁雯璇 / diaowenxuan
UPDATE sys_employee SET emp_name='植汐瑶', email='zhixiyao@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100233; -- 陈琪琴 → 植汐瑶
UPDATE sys_user SET user_name='zhixiyao', real_name='植汐瑶', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100233; -- 陈琪琴 → 植汐瑶 / zhixiyao
UPDATE sys_employee SET emp_name='朱婷璇', email='zhutingxuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100234; -- 陈春洁 → 朱婷璇
UPDATE sys_user SET user_name='zhutingxuan', real_name='朱婷璇', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100234; -- 陈春洁 → 朱婷璇 / zhutingxuan
UPDATE sys_employee SET emp_name='任芳云', email='renfangyun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100235; -- 陈娟语 → 任芳云
UPDATE sys_user SET user_name='renfangyun', real_name='任芳云', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100235; -- 陈娟语 → 任芳云 / renfangyun
UPDATE sys_employee SET emp_name='王霞璇', email='wangxiaxuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100236; -- 陈红秀 → 王霞璇
UPDATE sys_user SET user_name='wangxiaxuan', real_name='王霞璇', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100236; -- 陈红秀 → 王霞璇 / wangxiaxuan
UPDATE sys_employee SET emp_name='李佳桐', email='lijiatong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100237; -- 陈丹燕 → 李佳桐
UPDATE sys_user SET user_name='lijiatong', real_name='李佳桐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100237; -- 陈丹燕 → 李佳桐 / lijiatong
UPDATE sys_employee SET emp_name='武岑倩', email='wucenqian@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100238; -- 陈莉兰 → 武岑倩
UPDATE sys_user SET user_name='wucenqian', real_name='武岑倩', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100238; -- 陈莉兰 → 武岑倩 / wucenqian
UPDATE sys_employee SET emp_name='卓洁语', email='zhuojieyu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100239; -- 陈嘉妍 → 卓洁语
UPDATE sys_user SET user_name='zhuojieyu', real_name='卓洁语', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100239; -- 陈嘉妍 → 卓洁语 / zhuojieyu
UPDATE sys_employee SET emp_name='刘瑾珊', email='liujinshan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100240; -- 陈琳洁 → 刘瑾珊
UPDATE sys_user SET user_name='liujinshan', real_name='刘瑾珊', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100240; -- 陈琳洁 → 刘瑾珊 / liujinshan
UPDATE sys_employee SET emp_name='李雪倩', email='lixueqian@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100241; -- 陈秀艳 → 李雪倩
UPDATE sys_user SET user_name='lixueqian', real_name='李雪倩', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100241; -- 陈秀艳 → 李雪倩 / lixueqian
UPDATE sys_employee SET emp_name='杨汐蕾', email='yangxilei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100242; -- 陈艳婷 → 杨汐蕾
UPDATE sys_user SET user_name='yangxilei', real_name='杨汐蕾', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100242; -- 陈艳婷 → 杨汐蕾 / yangxilei
UPDATE sys_employee SET emp_name='解珊燕', email='xieshanyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100243; -- 陈梅媛 → 解珊燕
UPDATE sys_user SET user_name='xieshanyan', real_name='解珊燕', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100243; -- 陈梅媛 → 解珊燕 / xieshanyan
UPDATE sys_employee SET emp_name='史珂燕', email='shikeyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100244; -- 陈青琪 → 史珂燕
UPDATE sys_user SET user_name='shikeyan', real_name='史珂燕', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100244; -- 陈青琪 → 史珂燕 / shikeyan
UPDATE sys_employee SET emp_name='修蕊兰', email='xiuruilan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100245; -- 陈颖敏 → 修蕊兰
UPDATE sys_user SET user_name='xiuruilan', real_name='修蕊兰', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100245; -- 陈颖敏 → 修蕊兰 / xiuruilan
UPDATE sys_employee SET emp_name='丁琪婉', email='dingqiwan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100246; -- 陈宁梅 → 丁琪婉
UPDATE sys_user SET user_name='dingqiwan', real_name='丁琪婉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100246; -- 陈宁梅 → 丁琪婉 / dingqiwan
UPDATE sys_employee SET emp_name='陈丽清', email='chenliqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100247; -- 陈佳蓉 → 陈丽清
UPDATE sys_user SET user_name='chenliqing', real_name='陈丽清', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100247; -- 陈佳蓉 → 陈丽清 / chenliqing
UPDATE sys_employee SET emp_name='王然馨', email='wangranxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100248; -- 陈英思 → 王然馨
UPDATE sys_user SET user_name='wangranxin', real_name='王然馨', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100248; -- 陈英思 → 王然馨 / wangranxin
UPDATE sys_employee SET emp_name='李璐颖', email='liluying@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100249; -- 陈芳春 → 李璐颖
UPDATE sys_user SET user_name='liluying', real_name='李璐颖', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100249; -- 陈芳春 → 李璐颖 / liluying
UPDATE sys_employee SET emp_name='石春青', email='shichunqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100250; -- 陈琴玲 → 石春青
UPDATE sys_user SET user_name='shichunqing', real_name='石春青', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100250; -- 陈琴玲 → 石春青 / shichunqing
UPDATE sys_employee SET emp_name='黄琴玥', email='huangqinyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100251; -- 杨兰青 → 黄琴玥
UPDATE sys_user SET user_name='huangqinyue', real_name='黄琴玥', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100251; -- 杨兰青 → 黄琴玥 / huangqinyue
UPDATE sys_employee SET emp_name='李萍莉', email='lipingli@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100252; -- 杨媛悦 → 李萍莉
UPDATE sys_user SET user_name='lipingli', real_name='李萍莉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100252; -- 杨媛悦 → 李萍莉 / lipingli
UPDATE sys_employee SET emp_name='韩雪婉', email='hanxuewan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100253; -- 杨思鑫 → 韩雪婉
UPDATE sys_user SET user_name='hanxuewan', real_name='韩雪婉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100253; -- 杨思鑫 → 韩雪婉 / hanxuewan
UPDATE sys_employee SET emp_name='盘婉琴', email='panwanqin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100254; -- 杨鑫娟 → 盘婉琴
UPDATE sys_user SET user_name='panwanqin', real_name='盘婉琴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100254; -- 杨鑫娟 → 盘婉琴 / panwanqin
UPDATE sys_employee SET emp_name='毛雪艺', email='maoxueyi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100255; -- 杨华倩 → 毛雪艺
UPDATE sys_user SET user_name='maoxueyi', real_name='毛雪艺', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100255; -- 杨华倩 → 毛雪艺 / maoxueyi
UPDATE sys_employee SET emp_name='宿蕊晴', email='suruiqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100256; -- 杨萍颖 → 宿蕊晴
UPDATE sys_user SET user_name='suruiqing', real_name='宿蕊晴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100256; -- 杨萍颖 → 宿蕊晴 / suruiqing
UPDATE sys_employee SET emp_name='张晴雯', email='zhangqingwen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100257; -- 杨慧雅 → 张晴雯
UPDATE sys_user SET user_name='zhangqingwen', real_name='张晴雯', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100257; -- 杨慧雅 → 张晴雯 / zhangqingwen
UPDATE sys_employee SET emp_name='王琪倩', email='wangqiqian@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100258; -- 杨珍华 → 王琪倩
UPDATE sys_user SET user_name='wangqiqian', real_name='王琪倩', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100258; -- 杨珍华 → 王琪倩 / wangqiqian
UPDATE sys_employee SET emp_name='黄娴雯', email='huangxianwen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100259; -- 杨怡红 → 黄娴雯
UPDATE sys_user SET user_name='huangxianwen', real_name='黄娴雯', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100259; -- 杨怡红 → 黄娴雯 / huangxianwen
UPDATE sys_employee SET emp_name='林语洁', email='linyujie@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100260; -- 杨语云 → 林语洁
UPDATE sys_user SET user_name='linyujie', real_name='林语洁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100260; -- 杨语云 → 林语洁 / linyujie
UPDATE sys_employee SET emp_name='干澜岑', email='ganlancen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100261; -- 杨洁宁 → 干澜岑
UPDATE sys_user SET user_name='ganlancen', real_name='干澜岑', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100261; -- 杨洁宁 → 干澜岑 / ganlancen
UPDATE sys_employee SET emp_name='赵汐洁', email='zhaoxijie@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100262; -- 杨敏月 → 赵汐洁
UPDATE sys_user SET user_name='zhaoxijie', real_name='赵汐洁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100262; -- 杨敏月 → 赵汐洁 / zhaoxijie
UPDATE sys_employee SET emp_name='李媛语', email='liyuanyu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100263; -- 杨玲萍 → 李媛语
UPDATE sys_user SET user_name='liyuanyu', real_name='李媛语', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100263; -- 杨玲萍 → 李媛语 / liyuanyu
UPDATE sys_employee SET emp_name='何语嘉', email='heyujia@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100264; -- 杨倩丹 → 何语嘉
UPDATE sys_user SET user_name='heyujia', real_name='何语嘉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100264; -- 杨倩丹 → 何语嘉 / heyujia
UPDATE sys_employee SET emp_name='孙清媛', email='sunqingyuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100265; -- 杨云欣 → 孙清媛
UPDATE sys_user SET user_name='sunqingyuan', real_name='孙清媛', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100265; -- 杨云欣 → 孙清媛 / sunqingyuan
UPDATE sys_employee SET emp_name='宗雅云', email='zongyayun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100266; -- 杨欣佳 → 宗雅云
UPDATE sys_user SET user_name='zongyayun', real_name='宗雅云', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100266; -- 杨欣佳 → 宗雅云 / zongyayun
UPDATE sys_employee SET emp_name='胡萍澜', email='hupinglan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100267; -- 杨舒丽 → 胡萍澜
UPDATE sys_user SET user_name='hupinglan', real_name='胡萍澜', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100267; -- 杨舒丽 → 胡萍澜 / hupinglan
UPDATE sys_employee SET emp_name='武娟馨', email='wujuanxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100268; -- 杨清慧 → 武娟馨
UPDATE sys_user SET user_name='wujuanxin', real_name='武娟馨', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100268; -- 杨清慧 → 武娟馨 / wujuanxin
UPDATE sys_employee SET emp_name='刘秀月', email='liuxiuyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100269; -- 杨静莉 → 刘秀月
UPDATE sys_user SET user_name='liuxiuyue', real_name='刘秀月', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100269; -- 杨静莉 → 刘秀月 / liuxiuyue
UPDATE sys_employee SET emp_name='苏颖然', email='suyingran@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100270; -- 杨燕舒 → 苏颖然
UPDATE sys_user SET user_name='suyingran', real_name='苏颖然', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100270; -- 杨燕舒 → 苏颖然 / suyingran
UPDATE sys_employee SET emp_name='张萍澜', email='zhangpinglan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100271; -- 杨婷英 → 张萍澜
UPDATE sys_user SET user_name='zhangpinglan', real_name='张萍澜', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100271; -- 杨婷英 → 张萍澜 / zhangpinglan
UPDATE sys_employee SET emp_name='吉静清', email='jijingqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100272; -- 杨蓉霞 → 吉静清
UPDATE sys_user SET user_name='jijingqing', real_name='吉静清', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100272; -- 杨蓉霞 → 吉静清 / jijingqing
UPDATE sys_employee SET emp_name='仲语珍', email='zhongyuzhen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100273; -- 黄悦珍 → 仲语珍
UPDATE sys_user SET user_name='zhongyuzhen', real_name='仲语珍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100273; -- 黄悦珍 → 仲语珍 / zhongyuzhen
UPDATE sys_employee SET emp_name='徐嘉云', email='xujiayun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100274; -- 黄雅嘉 → 徐嘉云
UPDATE sys_user SET user_name='xujiayun', real_name='徐嘉云', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100274; -- 黄雅嘉 → 徐嘉云 / xujiayun
UPDATE sys_employee SET emp_name='潘雅汐', email='panyaxi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100275; -- 黄月清 → 潘雅汐
UPDATE sys_user SET user_name='panyaxi', real_name='潘雅汐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100275; -- 黄月清 → 潘雅汐 / panyaxi
UPDATE sys_employee SET emp_name='裴璐汐', email='peiluxi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100276; -- 黄丽芳 → 裴璐汐
UPDATE sys_user SET user_name='peiluxi', real_name='裴璐汐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100276; -- 黄丽芳 → 裴璐汐 / peiluxi
UPDATE sys_employee SET emp_name='张云静', email='zhangyunjing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100277; -- 黄霞雪 → 张云静
UPDATE sys_user SET user_name='zhangyunjing', real_name='张云静', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100277; -- 黄霞雪 → 张云静 / zhangyunjing
UPDATE sys_employee SET emp_name='张蕊菲', email='zhangruifei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100278; -- 黄雪怡 → 张蕊菲
UPDATE sys_user SET user_name='zhangruifei', real_name='张蕊菲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100278; -- 黄雪怡 → 张蕊菲 / zhangruifei
UPDATE sys_employee SET emp_name='周瑶蕊', email='zhouyaorui@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100279; -- 黄洁琳 → 周瑶蕊
UPDATE sys_user SET user_name='zhouyaorui', real_name='周瑶蕊', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100279; -- 黄洁琳 → 周瑶蕊 / zhouyaorui
UPDATE sys_employee SET emp_name='董涵婉', email='donghanwan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100280; -- 黄妍静 → 董涵婉
UPDATE sys_user SET user_name='donghanwan', real_name='董涵婉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100280; -- 黄妍静 → 董涵婉 / donghanwan
UPDATE sys_employee SET emp_name='陈澜蕊', email='chenlanrui@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100281; -- 黄琪琴 → 陈澜蕊
UPDATE sys_user SET user_name='chenlanrui', real_name='陈澜蕊', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100281; -- 黄琪琴 → 陈澜蕊 / chenlanrui
UPDATE sys_employee SET emp_name='古华云', email='guhuayun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100282; -- 黄春洁 → 古华云
UPDATE sys_user SET user_name='guhuayun', real_name='古华云', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100282; -- 黄春洁 → 古华云 / guhuayun
UPDATE sys_employee SET emp_name='杨玲雯', email='yanglingwen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100283; -- 黄娟语 → 杨玲雯
UPDATE sys_user SET user_name='yanglingwen', real_name='杨玲雯', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100283; -- 黄娟语 → 杨玲雯 / yanglingwen
UPDATE sys_employee SET emp_name='卢莉青', email='luliqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100284; -- 黄红秀 → 卢莉青
UPDATE sys_user SET user_name='luliqing', real_name='卢莉青', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100284; -- 黄红秀 → 卢莉青 / luliqing
UPDATE sys_employee SET emp_name='杜曼兰', email='dumanlan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100285; -- 黄丹燕 → 杜曼兰
UPDATE sys_user SET user_name='dumanlan', real_name='杜曼兰', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100285; -- 黄丹燕 → 杜曼兰 / dumanlan
UPDATE sys_employee SET emp_name='匡玥雅', email='kuangyueya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100286; -- 黄莉兰 → 匡玥雅
UPDATE sys_user SET user_name='kuangyueya', real_name='匡玥雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100286; -- 黄莉兰 → 匡玥雅 / kuangyueya
UPDATE sys_employee SET emp_name='连梅悦', email='lianmeiyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100287; -- 黄嘉妍 → 连梅悦
UPDATE sys_user SET user_name='lianmeiyue', real_name='连梅悦', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100287; -- 黄嘉妍 → 连梅悦 / lianmeiyue
UPDATE sys_employee SET emp_name='陈琪媛', email='chenqiyuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100288; -- 黄琳洁 → 陈琪媛
UPDATE sys_user SET user_name='chenqiyuan', real_name='陈琪媛', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100288; -- 黄琳洁 → 陈琪媛 / chenqiyuan
UPDATE sys_employee SET emp_name='郭青澜', email='guoqinglan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100289; -- 黄秀艳 → 郭青澜
UPDATE sys_user SET user_name='guoqinglan', real_name='郭青澜', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100289; -- 黄秀艳 → 郭青澜 / guoqinglan
UPDATE sys_employee SET emp_name='徐佳蓉', email='xujiarong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100290; -- 黄艳婷 → 徐佳蓉
UPDATE sys_user SET user_name='xujiarong', real_name='徐佳蓉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100290; -- 黄艳婷 → 徐佳蓉 / xujiarong
UPDATE sys_employee SET emp_name='云瑶琳', email='yunyaolin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100291; -- 黄梅媛 → 云瑶琳
UPDATE sys_user SET user_name='yunyaolin', real_name='云瑶琳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100291; -- 黄梅媛 → 云瑶琳 / yunyaolin
UPDATE sys_employee SET emp_name='贾颖琪', email='jiayingqi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100292; -- 黄青琪 → 贾颖琪
UPDATE sys_user SET user_name='jiayingqi', real_name='贾颖琪', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100292; -- 黄青琪 → 贾颖琪 / jiayingqi
UPDATE sys_employee SET emp_name='曾慧娟', email='zenghuijuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100293; -- 黄颖敏 → 曾慧娟
UPDATE sys_user SET user_name='zenghuijuan', real_name='曾慧娟', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100293; -- 黄颖敏 → 曾慧娟 / zenghuijuan
UPDATE sys_employee SET emp_name='刘琳语', email='liulinyu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100294; -- 赵宁梅 → 刘琳语
UPDATE sys_user SET user_name='liulinyu', real_name='刘琳语', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100294; -- 赵宁梅 → 刘琳语 / liulinyu
UPDATE sys_employee SET emp_name='严悦丹', email='yanyuedan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100295; -- 赵佳蓉 → 严悦丹
UPDATE sys_user SET user_name='yanyuedan', real_name='严悦丹', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100295; -- 赵佳蓉 → 严悦丹 / yanyuedan
UPDATE sys_employee SET emp_name='慕悦丽', email='muyueli@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100296; -- 赵英思 → 慕悦丽
UPDATE sys_user SET user_name='muyueli', real_name='慕悦丽', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100296; -- 赵英思 → 慕悦丽 / muyueli
UPDATE sys_employee SET emp_name='何馨梅', email='hexinmei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100297; -- 赵芳春 → 何馨梅
UPDATE sys_user SET user_name='hexinmei', real_name='何馨梅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100297; -- 赵芳春 → 何馨梅 / hexinmei
UPDATE sys_employee SET emp_name='蔡芳汐', email='caifangxi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100298; -- 赵琴玲 → 蔡芳汐
UPDATE sys_user SET user_name='caifangxi', real_name='蔡芳汐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100298; -- 赵琴玲 → 蔡芳汐 / caifangxi
UPDATE sys_employee SET emp_name='周佳清', email='zhoujiaqing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100299; -- 赵兰青 → 周佳清
UPDATE sys_user SET user_name='zhoujiaqing', real_name='周佳清', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100299; -- 赵兰青 → 周佳清 / zhoujiaqing
UPDATE sys_employee SET emp_name='勾沁倩', email='gouqinqian@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100300; -- 赵媛悦 → 勾沁倩
UPDATE sys_user SET user_name='gouqinqian', real_name='勾沁倩', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100300; -- 赵媛悦 → 勾沁倩 / gouqinqian
UPDATE sys_employee SET emp_name='冀嘉莉', email='jijiali@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100301; -- 赵思鑫 → 冀嘉莉
UPDATE sys_user SET user_name='jijiali', real_name='冀嘉莉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100301; -- 赵思鑫 → 冀嘉莉 / jijiali
UPDATE sys_employee SET emp_name='龙月娴', email='longyuexian@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100302; -- 赵鑫娟 → 龙月娴
UPDATE sys_user SET user_name='longyuexian', real_name='龙月娴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100302; -- 赵鑫娟 → 龙月娴 / longyuexian
UPDATE sys_employee SET emp_name='鞠慧红', email='juhuihong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100303; -- 赵华倩 → 鞠慧红
UPDATE sys_user SET user_name='juhuihong', real_name='鞠慧红', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100303; -- 赵华倩 → 鞠慧红 / juhuihong
UPDATE sys_employee SET emp_name='姜清秀', email='jiangqingxiu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100304; -- 赵萍颖 → 姜清秀
UPDATE sys_user SET user_name='jiangqingxiu', real_name='姜清秀', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100304; -- 赵萍颖 → 姜清秀 / jiangqingxiu
UPDATE sys_employee SET emp_name='马丹桐', email='madantong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100305; -- 赵慧雅 → 马丹桐
UPDATE sys_user SET user_name='madantong', real_name='马丹桐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100305; -- 赵慧雅 → 马丹桐 / madantong
UPDATE sys_employee SET emp_name='吴馨怡', email='wuxinyi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100306; -- 赵珍华 → 吴馨怡
UPDATE sys_user SET user_name='wuxinyi', real_name='吴馨怡', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100306; -- 赵珍华 → 吴馨怡 / wuxinyi
UPDATE sys_employee SET emp_name='肖洁思', email='xiaojiesi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100307; -- 赵怡红 → 肖洁思
UPDATE sys_user SET user_name='xiaojiesi', real_name='肖洁思', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100307; -- 赵怡红 → 肖洁思 / xiaojiesi
UPDATE sys_employee SET emp_name='吴婷丹', email='wutingdan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100308; -- 赵语云 → 吴婷丹
UPDATE sys_user SET user_name='wutingdan', real_name='吴婷丹', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100308; -- 赵语云 → 吴婷丹 / wutingdan
UPDATE sys_employee SET emp_name='周澜丹', email='zhoulandan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100309; -- 赵洁宁 → 周澜丹
UPDATE sys_user SET user_name='zhoulandan', real_name='周澜丹', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100309; -- 赵洁宁 → 周澜丹 / zhoulandan
UPDATE sys_employee SET emp_name='戴佳静', email='daijiajing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100310; -- 赵敏月 → 戴佳静
UPDATE sys_user SET user_name='daijiajing', real_name='戴佳静', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100310; -- 赵敏月 → 戴佳静 / daijiajing
UPDATE sys_employee SET emp_name='刘玥娴', email='liuyuexian@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100311; -- 赵玲萍 → 刘玥娴
UPDATE sys_user SET user_name='liuyuexian', real_name='刘玥娴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100311; -- 赵玲萍 → 刘玥娴 / liuyuexian
UPDATE sys_employee SET emp_name='赵欣霞', email='zhaoxinxia@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100312; -- 赵倩丹 → 赵欣霞
UPDATE sys_user SET user_name='zhaoxinxia', real_name='赵欣霞', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100312; -- 赵倩丹 → 赵欣霞 / zhaoxinxia
UPDATE sys_employee SET emp_name='廖婉丹', email='liaowandan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100313; -- 赵云欣 → 廖婉丹
UPDATE sys_user SET user_name='liaowandan', real_name='廖婉丹', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100313; -- 赵云欣 → 廖婉丹 / liaowandan
UPDATE sys_employee SET emp_name='刘琴悦', email='liuqinyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100314; -- 吴欣佳 → 刘琴悦
UPDATE sys_user SET user_name='liuqinyue', real_name='刘琴悦', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100314; -- 吴欣佳 → 刘琴悦 / liuqinyue
UPDATE sys_employee SET emp_name='刘桐蓉', email='liutongrong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100315; -- 吴舒丽 → 刘桐蓉
UPDATE sys_user SET user_name='liutongrong', real_name='刘桐蓉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100315; -- 吴舒丽 → 刘桐蓉 / liutongrong
UPDATE sys_employee SET emp_name='于秀媛', email='yuxiuyuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100316; -- 吴秀青 → 于秀媛
UPDATE sys_user SET user_name='yuxiuyuan', real_name='于秀媛', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100316; -- 吴秀青 → 于秀媛 / yuxiuyuan
UPDATE sys_employee SET emp_name='仇艳菲', email='qiuyanfei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100317; -- 吴静莉 → 仇艳菲
UPDATE sys_user SET user_name='qiuyanfei', real_name='仇艳菲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100317; -- 吴静莉 → 仇艳菲 / qiuyanfei
UPDATE sys_employee SET emp_name='欧阳雪琪', email='ouyangxueqi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100318; -- 吴燕舒 → 欧阳雪琪
UPDATE sys_user SET user_name='ouyangxueqi', real_name='欧阳雪琪', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100318; -- 吴燕舒 → 欧阳雪琪 / ouyangxueqi
UPDATE sys_employee SET emp_name='程佳珂', email='chengjiake@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100319; -- 吴婷英 → 程佳珂
UPDATE sys_user SET user_name='chengjiake', real_name='程佳珂', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100319; -- 吴婷英 → 程佳珂 / chengjiake
UPDATE sys_employee SET emp_name='李薇岑', email='liweicen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100320; -- 吴蓉霞 → 李薇岑
UPDATE sys_user SET user_name='liweicen', real_name='李薇岑', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100320; -- 吴蓉霞 → 李薇岑 / liweicen
UPDATE sys_employee SET emp_name='贺婷慧', email='hetinghui@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100321; -- 吴悦珍 → 贺婷慧
UPDATE sys_user SET user_name='hetinghui', real_name='贺婷慧', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100321; -- 吴悦珍 → 贺婷慧 / hetinghui
UPDATE sys_employee SET emp_name='汪宁莉', email='wangningli@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100322; -- 吴雅嘉 → 汪宁莉
UPDATE sys_user SET user_name='wangningli', real_name='汪宁莉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100322; -- 吴雅嘉 → 汪宁莉 / wangningli
UPDATE sys_employee SET emp_name='王桐宁', email='wangtongning@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100323; -- 吴月清 → 王桐宁
UPDATE sys_user SET user_name='wangtongning', real_name='王桐宁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100323; -- 吴月清 → 王桐宁 / wangtongning
UPDATE sys_employee SET emp_name='束艺桐', email='shuyitong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100324; -- 吴丽芳 → 束艺桐
UPDATE sys_user SET user_name='shuyitong', real_name='束艺桐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100324; -- 吴丽芳 → 束艺桐 / shuyitong
UPDATE sys_employee SET emp_name='莫宁璇', email='moningxuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100325; -- 吴霞雪 → 莫宁璇
UPDATE sys_user SET user_name='moningxuan', real_name='莫宁璇', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100325; -- 吴霞雪 → 莫宁璇 / moningxuan
UPDATE sys_employee SET emp_name='臧莉琳', email='zanglilin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100326; -- 吴雪怡 → 臧莉琳
UPDATE sys_user SET user_name='zanglilin', real_name='臧莉琳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100326; -- 吴雪怡 → 臧莉琳 / zanglilin
UPDATE sys_employee SET emp_name='杨珂悦', email='yangkeyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100327; -- 吴洁琳 → 杨珂悦
UPDATE sys_user SET user_name='yangkeyue', real_name='杨珂悦', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100327; -- 吴洁琳 → 杨珂悦 / yangkeyue
UPDATE sys_employee SET emp_name='陈珍蕊', email='chenzhenrui@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100328; -- 吴妍静 → 陈珍蕊
UPDATE sys_user SET user_name='chenzhenrui', real_name='陈珍蕊', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100328; -- 吴妍静 → 陈珍蕊 / chenzhenrui
UPDATE sys_employee SET emp_name='郭珂玥', email='guokeyue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100329; -- 吴琪琴 → 郭珂玥
UPDATE sys_user SET user_name='guokeyue', real_name='郭珂玥', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100329; -- 吴琪琴 → 郭珂玥 / guokeyue
UPDATE sys_employee SET emp_name='揭霞倩', email='jiexiaqian@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100330; -- 吴春洁 → 揭霞倩
UPDATE sys_user SET user_name='jiexiaqian', real_name='揭霞倩', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100330; -- 吴春洁 → 揭霞倩 / jiexiaqian
UPDATE sys_employee SET emp_name='葛云敏', email='geyunmin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100331; -- 吴娟语 → 葛云敏
UPDATE sys_user SET user_name='geyunmin', real_name='葛云敏', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100331; -- 吴娟语 → 葛云敏 / geyunmin
UPDATE sys_employee SET emp_name='饶萍雯', email='raopingwen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100332; -- 周红秀 → 饶萍雯
UPDATE sys_user SET user_name='raopingwen', real_name='饶萍雯', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100332; -- 周红秀 → 饶萍雯 / raopingwen
UPDATE sys_employee SET emp_name='范晴慧', email='fanqinghui@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100333; -- 周珍慧 → 范晴慧
UPDATE sys_user SET user_name='fanqinghui', real_name='范晴慧', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100333; -- 周珍慧 → 范晴慧 / fanqinghui
UPDATE sys_employee SET emp_name='高雅丹', email='gaoyadan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100334; -- 周莉兰 → 高雅丹
UPDATE sys_user SET user_name='gaoyadan', real_name='高雅丹', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100334; -- 周莉兰 → 高雅丹 / gaoyadan
UPDATE sys_employee SET emp_name='田红佳', email='tianhongjia@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100335; -- 周嘉妍 → 田红佳
UPDATE sys_user SET user_name='tianhongjia', real_name='田红佳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100335; -- 周嘉妍 → 田红佳 / tianhongjia
UPDATE sys_employee SET emp_name='王春瑾', email='wangchunjin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100336; -- 周琳洁 → 王春瑾
UPDATE sys_user SET user_name='wangchunjin', real_name='王春瑾', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100336; -- 周琳洁 → 王春瑾 / wangchunjin
UPDATE sys_employee SET emp_name='张璇倩', email='zhangxuanqian@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100337; -- 周秀艳 → 张璇倩
UPDATE sys_user SET user_name='zhangxuanqian', real_name='张璇倩', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100337; -- 周秀艳 → 张璇倩 / zhangxuanqian
UPDATE sys_employee SET emp_name='王娴芳', email='wangxianfang@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100338; -- 周艳婷 → 王娴芳
UPDATE sys_user SET user_name='wangxianfang', real_name='王娴芳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100338; -- 周艳婷 → 王娴芳 / wangxianfang
UPDATE sys_employee SET emp_name='张婉珍', email='zhangwanzhen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100339; -- 周梅媛 → 张婉珍
UPDATE sys_user SET user_name='zhangwanzhen', real_name='张婉珍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100339; -- 周梅媛 → 张婉珍 / zhangwanzhen
UPDATE sys_employee SET emp_name='刘兰璐', email='liulanlu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100340; -- 周青琪 → 刘兰璐
UPDATE sys_user SET user_name='liulanlu', real_name='刘兰璐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100340; -- 周青琪 → 刘兰璐 / liulanlu
UPDATE sys_employee SET emp_name='郝艳澜', email='haoyanlan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100341; -- 周颖敏 → 郝艳澜
UPDATE sys_user SET user_name='haoyanlan', real_name='郝艳澜', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100341; -- 周颖敏 → 郝艳澜 / haoyanlan
UPDATE sys_employee SET emp_name='东方蓉雪', email='dongfangrongxue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100342; -- 周宁梅 → 东方蓉雪
UPDATE sys_user SET user_name='dongfangrongxue', real_name='东方蓉雪', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100342; -- 周宁梅 → 东方蓉雪 / dongfangrongxue
UPDATE sys_employee SET emp_name='孙清妍', email='sunqingyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100343; -- 周佳蓉 → 孙清妍
UPDATE sys_user SET user_name='sunqingyan', real_name='孙清妍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100343; -- 周佳蓉 → 孙清妍 / sunqingyan
UPDATE sys_employee SET emp_name='赵雅沁', email='zhaoyaqin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100344; -- 周英思 → 赵雅沁
UPDATE sys_user SET user_name='zhaoyaqin', real_name='赵雅沁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100344; -- 周英思 → 赵雅沁 / zhaoyaqin
UPDATE sys_employee SET emp_name='姚欣岑', email='yaoxincen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100345; -- 周芳春 → 姚欣岑
UPDATE sys_user SET user_name='yaoxincen', real_name='姚欣岑', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100345; -- 周芳春 → 姚欣岑 / yaoxincen
UPDATE sys_employee SET emp_name='孙丽琳', email='sunlilin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100346; -- 周琴玲 → 孙丽琳
UPDATE sys_user SET user_name='sunlilin', real_name='孙丽琳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100346; -- 周琴玲 → 孙丽琳 / sunlilin
UPDATE sys_employee SET emp_name='张雯燕', email='zhangwenyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100347; -- 徐兰青 → 张雯燕
UPDATE sys_user SET user_name='zhangwenyan', real_name='张雯燕', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100347; -- 徐兰青 → 张雯燕 / zhangwenyan
UPDATE sys_employee SET emp_name='郭清馨', email='guoqingxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100348; -- 徐媛悦 → 郭清馨
UPDATE sys_user SET user_name='guoqingxin', real_name='郭清馨', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100348; -- 徐媛悦 → 郭清馨 / guoqingxin
UPDATE sys_employee SET emp_name='隆琳敏', email='longlinmin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100349; -- 徐思鑫 → 隆琳敏
UPDATE sys_user SET user_name='longlinmin', real_name='隆琳敏', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100349; -- 徐思鑫 → 隆琳敏 / longlinmin
UPDATE sys_employee SET emp_name='羊珂妍', email='yangkeyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100350; -- 徐鑫娟 → 羊珂妍
UPDATE sys_user SET user_name='yangkeyan', real_name='羊珂妍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100350; -- 徐鑫娟 → 羊珂妍 / yangkeyan
UPDATE sys_employee SET emp_name='张怡婉', email='zhangyiwan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100351; -- 徐华倩 → 张怡婉
UPDATE sys_user SET user_name='zhangyiwan', real_name='张怡婉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100351; -- 徐华倩 → 张怡婉 / zhangyiwan
UPDATE sys_employee SET emp_name='张蕾燕', email='zhangleiyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100352; -- 徐萍颖 → 张蕾燕
UPDATE sys_user SET user_name='zhangleiyan', real_name='张蕾燕', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100352; -- 徐萍颖 → 张蕾燕 / zhangleiyan
UPDATE sys_employee SET emp_name='初珂珍', email='chukezhen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100353; -- 徐慧雅 → 初珂珍
UPDATE sys_user SET user_name='chukezhen', real_name='初珂珍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100353; -- 徐慧雅 → 初珂珍 / chukezhen
UPDATE sys_employee SET emp_name='赵娟琴', email='zhaojuanqin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100354; -- 徐珍华 → 赵娟琴
UPDATE sys_user SET user_name='zhaojuanqin', real_name='赵娟琴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100354; -- 徐珍华 → 赵娟琴 / zhaojuanqin
UPDATE sys_employee SET emp_name='李静馨', email='lijingxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100355; -- 徐怡红 → 李静馨
UPDATE sys_user SET user_name='lijingxin', real_name='李静馨', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100355; -- 徐怡红 → 李静馨 / lijingxin
UPDATE sys_employee SET emp_name='赵馨琳', email='zhaoxinlin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100356; -- 徐语云 → 赵馨琳
UPDATE sys_user SET user_name='zhaoxinlin', real_name='赵馨琳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100356; -- 徐语云 → 赵馨琳 / zhaoxinlin
UPDATE sys_employee SET emp_name='黄秀颖', email='huangxiuying@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100357; -- 徐洁宁 → 黄秀颖
UPDATE sys_user SET user_name='huangxiuying', real_name='黄秀颖', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100357; -- 徐洁宁 → 黄秀颖 / huangxiuying
UPDATE sys_employee SET emp_name='徐晴欣', email='xuqingxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100358; -- 孙敏月 → 徐晴欣
UPDATE sys_user SET user_name='xuqingxin', real_name='徐晴欣', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100358; -- 孙敏月 → 徐晴欣 / xuqingxin
UPDATE sys_employee SET emp_name='麦红琴', email='maihongqin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100359; -- 孙玲萍 → 麦红琴
UPDATE sys_user SET user_name='maihongqin', real_name='麦红琴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100359; -- 孙玲萍 → 麦红琴 / maihongqin
UPDATE sys_employee SET emp_name='方燕佳', email='fangyanjia@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100360; -- 孙倩丹 → 方燕佳
UPDATE sys_user SET user_name='fangyanjia', real_name='方燕佳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100360; -- 孙倩丹 → 方燕佳 / fangyanjia
UPDATE sys_employee SET emp_name='孙琳兰', email='sunlinlan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100361; -- 孙云欣 → 孙琳兰
UPDATE sys_user SET user_name='sunlinlan', real_name='孙琳兰', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100361; -- 孙云欣 → 孙琳兰 / sunlinlan
UPDATE sys_employee SET emp_name='戚雯芳', email='qiwenfang@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100362; -- 孙欣佳 → 戚雯芳
UPDATE sys_user SET user_name='qiwenfang', real_name='戚雯芳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100362; -- 孙欣佳 → 戚雯芳 / qiwenfang
UPDATE sys_employee SET emp_name='庄汐艳', email='zhuangxiyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100363; -- 孙舒丽 → 庄汐艳
UPDATE sys_user SET user_name='zhuangxiyan', real_name='庄汐艳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100363; -- 孙舒丽 → 庄汐艳 / zhuangxiyan
UPDATE sys_employee SET emp_name='彭菲萍', email='pengfeiping@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100364; -- 孙清慧 → 彭菲萍
UPDATE sys_user SET user_name='pengfeiping', real_name='彭菲萍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100364; -- 孙清慧 → 彭菲萍 / pengfeiping
UPDATE sys_employee SET emp_name='赵婷娟', email='zhaotingjuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100365; -- 孙静莉 → 赵婷娟
UPDATE sys_user SET user_name='zhaotingjuan', real_name='赵婷娟', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100365; -- 孙静莉 → 赵婷娟 / zhaotingjuan
UPDATE sys_employee SET emp_name='罗璐欣', email='luoluxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100366; -- 孙燕舒 → 罗璐欣
UPDATE sys_user SET user_name='luoluxin', real_name='罗璐欣', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100366; -- 孙燕舒 → 罗璐欣 / luoluxin
UPDATE sys_employee SET emp_name='司徒娴华', email='situxianhua@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100367; -- 孙婷英 → 司徒娴华
UPDATE sys_user SET user_name='situxianhua', real_name='司徒娴华', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100367; -- 孙婷英 → 司徒娴华 / situxianhua
UPDATE sys_employee SET emp_name='周静秀', email='zhoujingxiu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100368; -- 孙蓉霞 → 周静秀
UPDATE sys_user SET user_name='zhoujingxiu', real_name='周静秀', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100368; -- 孙蓉霞 → 周静秀 / zhoujingxiu
UPDATE sys_employee SET emp_name='伊芳嘉', email='yifangjia@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100369; -- 马悦珍 → 伊芳嘉
UPDATE sys_user SET user_name='yifangjia', real_name='伊芳嘉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100369; -- 马悦珍 → 伊芳嘉 / yifangjia
UPDATE sys_employee SET emp_name='陈静菲', email='chenjingfei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100370; -- 马雅嘉 → 陈静菲
UPDATE sys_user SET user_name='chenjingfei', real_name='陈静菲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100370; -- 马雅嘉 → 陈静菲 / chenjingfei
UPDATE sys_employee SET emp_name='何兰玲', email='helanling@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100371; -- 马月清 → 何兰玲
UPDATE sys_user SET user_name='helanling', real_name='何兰玲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100371; -- 马月清 → 何兰玲 / helanling
UPDATE sys_employee SET emp_name='郁琴兰', email='yuqinlan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100372; -- 马丽芳 → 郁琴兰
UPDATE sys_user SET user_name='yuqinlan', real_name='郁琴兰', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100372; -- 马丽芳 → 郁琴兰 / yuqinlan
UPDATE sys_employee SET emp_name='冶妍思', email='yeyansi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100373; -- 马霞雪 → 冶妍思
UPDATE sys_user SET user_name='yeyansi', real_name='冶妍思', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100373; -- 马霞雪 → 冶妍思 / yeyansi
UPDATE sys_employee SET emp_name='张岑瑶', email='zhangcenyao@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100374; -- 马雪怡 → 张岑瑶
UPDATE sys_user SET user_name='zhangcenyao', real_name='张岑瑶', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100374; -- 马雪怡 → 张岑瑶 / zhangcenyao
UPDATE sys_employee SET emp_name='张丹曼', email='zhangdanman@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100375; -- 马洁琳 → 张丹曼
UPDATE sys_user SET user_name='zhangdanman', real_name='张丹曼', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100375; -- 马洁琳 → 张丹曼 / zhangdanman
UPDATE sys_employee SET emp_name='岳蕾宁', email='yueleining@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100376; -- 马妍静 → 岳蕾宁
UPDATE sys_user SET user_name='yueleining', real_name='岳蕾宁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100376; -- 马妍静 → 岳蕾宁 / yueleining
UPDATE sys_employee SET emp_name='邵娟薇', email='shaojuanwei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100377; -- 马琪琴 → 邵娟薇
UPDATE sys_user SET user_name='shaojuanwei', real_name='邵娟薇', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100377; -- 马琪琴 → 邵娟薇 / shaojuanwei
UPDATE sys_employee SET emp_name='王蕊静', email='wangruijing@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100378; -- 马春洁 → 王蕊静
UPDATE sys_user SET user_name='wangruijing', real_name='王蕊静', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100378; -- 马春洁 → 王蕊静 / wangruijing
UPDATE sys_employee SET emp_name='刘芳兰', email='liufanglan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100379; -- 马娟语 → 刘芳兰
UPDATE sys_user SET user_name='liufanglan', real_name='刘芳兰', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100379; -- 马娟语 → 刘芳兰 / liufanglan
UPDATE sys_employee SET emp_name='茹琴婷', email='ruqinting@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100380; -- 朱红秀 → 茹琴婷
UPDATE sys_user SET user_name='ruqinting', real_name='茹琴婷', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100380; -- 朱红秀 → 茹琴婷 / ruqinting
UPDATE sys_employee SET emp_name='黄春雅', email='huangchunya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100381; -- 朱丹燕 → 黄春雅
UPDATE sys_user SET user_name='huangchunya', real_name='黄春雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100381; -- 朱丹燕 → 黄春雅 / huangchunya
UPDATE sys_employee SET emp_name='张汐舒', email='zhangxishu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100382; -- 朱莉兰 → 张汐舒
UPDATE sys_user SET user_name='zhangxishu', real_name='张汐舒', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100382; -- 朱莉兰 → 张汐舒 / zhangxishu
UPDATE sys_employee SET emp_name='谢涵思', email='xiehansi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100383; -- 朱嘉妍 → 谢涵思
UPDATE sys_user SET user_name='xiehansi', real_name='谢涵思', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100383; -- 朱嘉妍 → 谢涵思 / xiehansi
UPDATE sys_employee SET emp_name='徐萍春', email='xupingchun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100384; -- 朱琳洁 → 徐萍春
UPDATE sys_user SET user_name='xupingchun', real_name='徐萍春', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100384; -- 朱琳洁 → 徐萍春 / xupingchun
UPDATE sys_employee SET emp_name='曹思语', email='caosiyu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100385; -- 朱秀艳 → 曹思语
UPDATE sys_user SET user_name='caosiyu', real_name='曹思语', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100385; -- 朱秀艳 → 曹思语 / caosiyu
UPDATE sys_employee SET emp_name='邱桐菲', email='qiutongfei@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100386; -- 朱艳婷 → 邱桐菲
UPDATE sys_user SET user_name='qiutongfei', real_name='邱桐菲', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100386; -- 朱艳婷 → 邱桐菲 / qiutongfei
UPDATE sys_employee SET emp_name='赵月娴', email='zhaoyuexian@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100387; -- 朱梅媛 → 赵月娴
UPDATE sys_user SET user_name='zhaoyuexian', real_name='赵月娴', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100387; -- 朱梅媛 → 赵月娴 / zhaoyuexian
UPDATE sys_employee SET emp_name='吴瑾宁', email='wujinning@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100388; -- 朱青琪 → 吴瑾宁
UPDATE sys_user SET user_name='wujinning', real_name='吴瑾宁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100388; -- 朱青琪 → 吴瑾宁 / wujinning
UPDATE sys_employee SET emp_name='周玥然', email='zhouyueran@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100389; -- 胡颖敏 → 周玥然
UPDATE sys_user SET user_name='zhouyueran', real_name='周玥然', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100389; -- 胡颖敏 → 周玥然 / zhouyueran
UPDATE sys_employee SET emp_name='陈沁涵', email='chenqinhan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100390; -- 胡宁梅 → 陈沁涵
UPDATE sys_user SET user_name='chenqinhan', real_name='陈沁涵', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100390; -- 胡宁梅 → 陈沁涵 / chenqinhan
UPDATE sys_employee SET emp_name='冉舒华', email='ranshuhua@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100391; -- 胡佳蓉 → 冉舒华
UPDATE sys_user SET user_name='ranshuhua', real_name='冉舒华', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100391; -- 胡佳蓉 → 冉舒华 / ranshuhua
UPDATE sys_employee SET emp_name='阴瑶丽', email='yinyaoli@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100392; -- 胡英思 → 阴瑶丽
UPDATE sys_user SET user_name='yinyaoli', real_name='阴瑶丽', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100392; -- 胡英思 → 阴瑶丽 / yinyaoli
UPDATE sys_employee SET emp_name='刘佳华', email='liujiahua@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100393; -- 胡芳春 → 刘佳华
UPDATE sys_user SET user_name='liujiahua', real_name='刘佳华', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100393; -- 胡芳春 → 刘佳华 / liujiahua
UPDATE sys_employee SET emp_name='吴艺秀', email='wuyixiu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100394; -- 胡琴玲 → 吴艺秀
UPDATE sys_user SET user_name='wuyixiu', real_name='吴艺秀', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100394; -- 胡琴玲 → 吴艺秀 / wuyixiu
UPDATE sys_employee SET emp_name='季汐澜', email='jixilan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100395; -- 胡兰青 → 季汐澜
UPDATE sys_user SET user_name='jixilan', real_name='季汐澜', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100395; -- 胡兰青 → 季汐澜 / jixilan
UPDATE sys_employee SET emp_name='胥敏欣', email='xuminxin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100396; -- 胡媛悦 → 胥敏欣
UPDATE sys_user SET user_name='xuminxin', real_name='胥敏欣', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100396; -- 胡媛悦 → 胥敏欣 / xuminxin
UPDATE sys_employee SET emp_name='朱艳思', email='zhuyansi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100397; -- 郭思鑫 → 朱艳思
UPDATE sys_user SET user_name='zhuyansi', real_name='朱艳思', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100397; -- 郭思鑫 → 朱艳思 / zhuyansi
UPDATE sys_employee SET emp_name='刘敏云', email='liuminyun@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100398; -- 郭鑫娟 → 刘敏云
UPDATE sys_user SET user_name='liuminyun', real_name='刘敏云', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100398; -- 郭鑫娟 → 刘敏云 / liuminyun
UPDATE sys_employee SET emp_name='罗梅怡', email='luomeiyi@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100399; -- 郭华倩 → 罗梅怡
UPDATE sys_user SET user_name='luomeiyi', real_name='罗梅怡', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100399; -- 郭华倩 → 罗梅怡 / luomeiyi
UPDATE sys_employee SET emp_name='王瑾蓉', email='wangjinrong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100400; -- 郭萍颖 → 王瑾蓉
UPDATE sys_user SET user_name='wangjinrong', real_name='王瑾蓉', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100400; -- 郭萍颖 → 王瑾蓉 / wangjinrong
UPDATE sys_employee SET emp_name='冯婉舒', email='fengwanshu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100401; -- 郭慧雅 → 冯婉舒
UPDATE sys_user SET user_name='fengwanshu', real_name='冯婉舒', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100401; -- 郭慧雅 → 冯婉舒 / fengwanshu
UPDATE sys_employee SET emp_name='蒋思萍', email='jiangsiping@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100402; -- 郭珍华 → 蒋思萍
UPDATE sys_user SET user_name='jiangsiping', real_name='蒋思萍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100402; -- 郭珍华 → 蒋思萍 / jiangsiping
UPDATE sys_employee SET emp_name='高琪语', email='gaoqiyu@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100403; -- 郭怡红 → 高琪语
UPDATE sys_user SET user_name='gaoqiyu', real_name='高琪语', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100403; -- 郭怡红 → 高琪语 / gaoqiyu
UPDATE sys_employee SET emp_name='陈娟雪', email='chenjuanxue@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100404; -- 何语云 → 陈娟雪
UPDATE sys_user SET user_name='chenjuanxue', real_name='陈娟雪', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100404; -- 何语云 → 陈娟雪 / chenjuanxue
UPDATE sys_employee SET emp_name='张语岑', email='zhangyucen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100405; -- 何洁宁 → 张语岑
UPDATE sys_user SET user_name='zhangyucen', real_name='张语岑', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100405; -- 何洁宁 → 张语岑 / zhangyucen
UPDATE sys_employee SET emp_name='石语琳', email='shiyulin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100406; -- 何敏月 → 石语琳
UPDATE sys_user SET user_name='shiyulin', real_name='石语琳', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100406; -- 何敏月 → 石语琳 / shiyulin
UPDATE sys_employee SET emp_name='刘璇沁', email='liuxuanqin@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100407; -- 高玲萍 → 刘璇沁
UPDATE sys_user SET user_name='liuxuanqin', real_name='刘璇沁', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100407; -- 高玲萍 → 刘璇沁 / liuxuanqin
UPDATE sys_employee SET emp_name='皇甫沁雅', email='huangfuqinya@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100408; -- 高倩丹 → 皇甫沁雅
UPDATE sys_user SET user_name='huangfuqinya', real_name='皇甫沁雅', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100408; -- 高倩丹 → 皇甫沁雅 / huangfuqinya
UPDATE sys_employee SET emp_name='熊蕊娟', email='xiongruijuan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100409; -- 高云欣 → 熊蕊娟
UPDATE sys_user SET user_name='xiongruijuan', real_name='熊蕊娟', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100409; -- 高云欣 → 熊蕊娟 / xiongruijuan
UPDATE sys_employee SET emp_name='蒲玲妍', email='pulingyan@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100410; -- 高欣佳 → 蒲玲妍
UPDATE sys_user SET user_name='pulingyan', real_name='蒲玲妍', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100410; -- 高欣佳 → 蒲玲妍 / pulingyan
UPDATE sys_employee SET emp_name='吕沁雯', email='lvqinwen@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100411; -- 高舒丽 → 吕沁雯
UPDATE sys_user SET user_name='lvqinwen', real_name='吕沁雯', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100411; -- 高舒丽 → 吕沁雯 / lvqinwen
UPDATE sys_employee SET emp_name='龚英红', email='gongyinghong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100412; -- 高清慧 → 龚英红
UPDATE sys_user SET user_name='gongyinghong', real_name='龚英红', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100412; -- 高清慧 → 龚英红 / gongyinghong
UPDATE sys_employee SET emp_name='浦蕾桐', email='puleitong@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100413; -- 林静莉 → 浦蕾桐
UPDATE sys_user SET user_name='puleitong', real_name='浦蕾桐', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100413; -- 林静莉 → 浦蕾桐 / puleitong
UPDATE sys_employee SET emp_name='梁薇曼', email='liangweiman@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100414; -- 林燕舒 → 梁薇曼
UPDATE sys_user SET user_name='liangweiman', real_name='梁薇曼', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100414; -- 林燕舒 → 梁薇曼 / liangweiman
UPDATE sys_employee SET emp_name='刘媛华', email='liuyuanhua@cslk-his.local', update_by='sql587', update_time=NOW() WHERE id=8999000000000100415; -- 林婷英 → 刘媛华
UPDATE sys_user SET user_name='liuyuanhua', real_name='刘媛华', update_by='sql587', update_time=NOW() WHERE emp_id=8999000000000100415; -- 林婷英 → 刘媛华 / liuyuanhua
