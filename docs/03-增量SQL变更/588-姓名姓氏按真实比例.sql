-- 588 姓名姓氏按真实比例（长沙麓康医院仿真库 hn_biz_his）
-- 背景：587 把 415 人摊到 195 个姓，大姓被摊薄（王 27），与真实人口分布不符；复姓给了 5 个也偏多。
-- 口径：前 20 姓按中国人口占比（王 7.25%、李 7.05%、张 6.83%…）加权随机抽样；
--       79 个常见姓按递减权重随机落 1-4 人；45 个冷门姓各保 1 人（优先全院未出现过的）；复姓 2 人。
-- 结果：135 种姓氏，其中 69 个姓仅 1 人。
-- 影响：员工姓名/邮箱 415 条、账号登录名/实名 415 条；工号、岗位、权限不变。
-- 执行：mysql -h192.168.88.132 -uxz_feng -p hn_biz_his < 588-姓名姓氏按真实比例.sql

UPDATE sys_employee SET emp_name='黄立澈', email='huangliche@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100001; -- 杭斌哲 → 黄立澈
UPDATE sys_user SET user_name='huangliche', real_name='黄立澈', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100001; -- 杭斌哲 → 黄立澈 / huangliche
UPDATE sys_employee SET emp_name='陈清蕾', email='chenqinglei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100002; -- 高曼瑾 → 陈清蕾
UPDATE sys_user SET user_name='chenqinglei', real_name='陈清蕾', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100002; -- 高曼瑾 → 陈清蕾 / chenqinglei
UPDATE sys_employee SET emp_name='姚月桐', email='yaoyuetong@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100003; -- 赵燕涵 → 姚月桐
UPDATE sys_user SET user_name='yaoyuetong', real_name='姚月桐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100003; -- 赵燕涵 → 姚月桐 / yaoyuetong
UPDATE sys_employee SET emp_name='付琳宁', email='fulinning@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100004; -- 杨慧华 → 付琳宁
UPDATE sys_user SET user_name='fulinning', real_name='付琳宁', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100004; -- 杨慧华 → 付琳宁 / fulinning
UPDATE sys_employee SET emp_name='谢思芳', email='xiesifang@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100005; -- 巴瑶妍 → 谢思芳
UPDATE sys_user SET user_name='xiesifang', real_name='谢思芳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100005; -- 巴瑶妍 → 谢思芳 / xiesifang
UPDATE sys_employee SET emp_name='蒙月馨', email='mengyuexin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100006; -- 王雯玥 → 蒙月馨
UPDATE sys_user SET user_name='mengyuexin', real_name='蒙月馨', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100006; -- 王雯玥 → 蒙月馨 / mengyuexin
UPDATE sys_employee SET emp_name='李瑶燕', email='liyaoyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100007; -- 王怡敏 → 李瑶燕
UPDATE sys_user SET user_name='liyaoyan', real_name='李瑶燕', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100007; -- 王怡敏 → 李瑶燕 / liyaoyan
UPDATE sys_employee SET emp_name='邓琴芳', email='dengqinfang@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100008; -- 李珂妍 → 邓琴芳
UPDATE sys_user SET user_name='dengqinfang', real_name='邓琴芳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100008; -- 李珂妍 → 邓琴芳 / dengqinfang
UPDATE sys_employee SET emp_name='张珂瑾', email='zhangkejin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100009; -- 范莉艺 → 张珂瑾
UPDATE sys_user SET user_name='zhangkejin', real_name='张珂瑾', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100009; -- 范莉艺 → 张珂瑾 / zhangkejin
UPDATE sys_employee SET emp_name='党璇珂', email='dangxuanke@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100010; -- 战桐青 → 党璇珂
UPDATE sys_user SET user_name='dangxuanke', real_name='党璇珂', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100010; -- 战桐青 → 党璇珂 / dangxuanke
UPDATE sys_employee SET emp_name='郭菲月', email='guofeiyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100011; -- 魏澜晴 → 郭菲月
UPDATE sys_user SET user_name='guofeiyue', real_name='郭菲月', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100011; -- 魏澜晴 → 郭菲月 / guofeiyue
UPDATE sys_employee SET emp_name='吕艳丹', email='lvyandan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100012; -- 江馨珂 → 吕艳丹
UPDATE sys_user SET user_name='lvyandan', real_name='吕艳丹', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100012; -- 江馨珂 → 吕艳丹 / lvyandan
UPDATE sys_employee SET emp_name='许菲华', email='xufeihua@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100013; -- 那璇春 → 许菲华
UPDATE sys_user SET user_name='xufeihua', real_name='许菲华', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100013; -- 那璇春 → 许菲华 / xufeihua
UPDATE sys_employee SET emp_name='王瑶艳', email='wangyaoyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100014; -- 徐珂璐 → 王瑶艳
UPDATE sys_user SET user_name='wangyaoyan', real_name='王瑶艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100014; -- 徐珂璐 → 王瑶艳 / wangyaoyan
UPDATE sys_employee SET emp_name='王华颖', email='wanghuaying@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100015; -- 陈桐沁 → 王华颖
UPDATE sys_user SET user_name='wanghuaying', real_name='王华颖', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100015; -- 陈桐沁 → 王华颖 / wanghuaying
UPDATE sys_employee SET emp_name='陈艺云', email='chenyiyun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100016; -- 罗菲雅 → 陈艺云
UPDATE sys_user SET user_name='chenyiyun', real_name='陈艺云', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100016; -- 罗菲雅 → 陈艺云 / chenyiyun
UPDATE sys_employee SET emp_name='吴婉艺', email='wuwanyi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100017; -- 黄秀馨 → 吴婉艺
UPDATE sys_user SET user_name='wuwanyi', real_name='吴婉艺', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100017; -- 黄秀馨 → 吴婉艺 / wuwanyi
UPDATE sys_employee SET emp_name='王珂嘉', email='wangkejia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100018; -- 胡娴蕾 → 王珂嘉
UPDATE sys_user SET user_name='wangkejia', real_name='王珂嘉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100018; -- 胡娴蕾 → 王珂嘉 / wangkejia
UPDATE sys_employee SET emp_name='孙雅璇', email='sunyaxuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100019; -- 门晴青 → 孙雅璇
UPDATE sys_user SET user_name='sunyaxuan', real_name='孙雅璇', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100019; -- 门晴青 → 孙雅璇 / sunyaxuan
UPDATE sys_employee SET emp_name='叶宁璐', email='yeninglu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100020; -- 盛慧华 → 叶宁璐
UPDATE sys_user SET user_name='yeninglu', real_name='叶宁璐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100020; -- 盛慧华 → 叶宁璐 / yeninglu
UPDATE sys_employee SET emp_name='任嘉兰', email='renjialan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100021; -- 辜霞兰 → 任嘉兰
UPDATE sys_user SET user_name='renjialan', real_name='任嘉兰', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100021; -- 辜霞兰 → 任嘉兰 / renjialan
UPDATE sys_employee SET emp_name='侯娟琴', email='houjuanqin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100022; -- 宋雅云 → 侯娟琴
UPDATE sys_user SET user_name='houjuanqin', real_name='侯娟琴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100022; -- 宋雅云 → 侯娟琴 / houjuanqin
UPDATE sys_employee SET emp_name='杨欣嘉', email='yangxinjia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100023; -- 米丹菲 → 杨欣嘉
UPDATE sys_user SET user_name='yangxinjia', real_name='杨欣嘉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100023; -- 米丹菲 → 杨欣嘉 / yangxinjia
UPDATE sys_employee SET emp_name='李语桐', email='liyutong@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100024; -- 厉青馨 → 李语桐
UPDATE sys_user SET user_name='liyutong', real_name='李语桐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100024; -- 厉青馨 → 李语桐 / liyutong
UPDATE sys_employee SET emp_name='桂婉月', email='guiwanyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100025; -- 王梅莉 → 桂婉月
UPDATE sys_user SET user_name='guiwanyue', real_name='桂婉月', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100025; -- 王梅莉 → 桂婉月 / guiwanyue
UPDATE sys_employee SET emp_name='李艺舒', email='liyishu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100026; -- 杨蓉婷 → 李艺舒
UPDATE sys_user SET user_name='liyishu', real_name='李艺舒', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100026; -- 杨蓉婷 → 李艺舒 / liyishu
UPDATE sys_employee SET emp_name='陈琳芳', email='chenlinfang@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100027; -- 王媛澜 → 陈琳芳
UPDATE sys_user SET user_name='chenlinfang', real_name='陈琳芳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100027; -- 王媛澜 → 陈琳芳 / chenlinfang
UPDATE sys_employee SET emp_name='张倩琪', email='zhangqianqi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100028; -- 朱桐梅 → 张倩琪
UPDATE sys_user SET user_name='zhangqianqi', real_name='张倩琪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100028; -- 朱桐梅 → 张倩琪 / zhangqianqi
UPDATE sys_employee SET emp_name='陈雪曼', email='chenxueman@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100029; -- 黄璇蕾 → 陈雪曼
UPDATE sys_user SET user_name='chenxueman', real_name='陈雪曼', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100029; -- 黄璇蕾 → 陈雪曼 / chenxueman
UPDATE sys_employee SET emp_name='刘璐蕊', email='liulurui@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100030; -- 邹雅洁 → 刘璐蕊
UPDATE sys_user SET user_name='liulurui', real_name='刘璐蕊', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100030; -- 邹雅洁 → 刘璐蕊 / liulurui
UPDATE sys_employee SET emp_name='张娴瑾', email='zhangxianjin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100031; -- 周妍云 → 张娴瑾
UPDATE sys_user SET user_name='zhangxianjin', real_name='张娴瑾', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100031; -- 周妍云 → 张娴瑾 / zhangxianjin
UPDATE sys_employee SET emp_name='刘颖娟', email='liuyingjuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100032; -- 张玥涵 → 刘颖娟
UPDATE sys_user SET user_name='liuyingjuan', real_name='刘颖娟', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100032; -- 张玥涵 → 刘颖娟 / liuyingjuan
UPDATE sys_employee SET emp_name='郑丽霞', email='zhenglixia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100033; -- 但雪蕊 → 郑丽霞
UPDATE sys_user SET user_name='zhenglixia', real_name='郑丽霞', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100033; -- 但雪蕊 → 郑丽霞 / zhenglixia
UPDATE sys_employee SET emp_name='王语珍', email='wangyuzhen@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100034; -- 亢艳珍 → 王语珍
UPDATE sys_user SET user_name='wangyuzhen', real_name='王语珍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100034; -- 亢艳珍 → 王语珍 / wangyuzhen
UPDATE sys_employee SET emp_name='王春媛', email='wangchunyuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100035; -- 顾怡璇 → 王春媛
UPDATE sys_user SET user_name='wangchunyuan', real_name='王春媛', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100035; -- 顾怡璇 → 王春媛 / wangchunyuan
UPDATE sys_employee SET emp_name='陈媛静', email='chenyuanjing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100036; -- 雷青雅 → 陈媛静
UPDATE sys_user SET user_name='chenyuanjing', real_name='陈媛静', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100036; -- 雷青雅 → 陈媛静 / chenyuanjing
UPDATE sys_employee SET emp_name='王蓉涵', email='wangronghan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100037; -- 明妍丽 → 王蓉涵
UPDATE sys_user SET user_name='wangronghan', real_name='王蓉涵', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100037; -- 明妍丽 → 王蓉涵 / wangronghan
UPDATE sys_employee SET emp_name='罗汐璇', email='luoxixuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100038; -- 尹红娴 → 罗汐璇
UPDATE sys_user SET user_name='luoxixuan', real_name='罗汐璇', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100038; -- 尹红娴 → 罗汐璇 / luoxixuan
UPDATE sys_employee SET emp_name='张秀艳', email='zhangxiuyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100039; -- 田汐舒 → 张秀艳
UPDATE sys_user SET user_name='zhangxiuyan', real_name='张秀艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100039; -- 田汐舒 → 张秀艳 / zhangxiuyan
UPDATE sys_employee SET emp_name='李丹艳', email='lidanyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100040; -- 周婷琳 → 李丹艳
UPDATE sys_user SET user_name='lidanyan', real_name='李丹艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100040; -- 周婷琳 → 李丹艳 / lidanyan
UPDATE sys_employee SET emp_name='陈芳珊', email='chenfangshan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100041; -- 陈涵倩 → 陈芳珊
UPDATE sys_user SET user_name='chenfangshan', real_name='陈芳珊', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100041; -- 陈涵倩 → 陈芳珊 / chenfangshan
UPDATE sys_employee SET emp_name='邓琪婷', email='dengqiting@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100042; -- 何宁蕊 → 邓琪婷
UPDATE sys_user SET user_name='dengqiting', real_name='邓琪婷', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100042; -- 何宁蕊 → 邓琪婷 / dengqiting
UPDATE sys_employee SET emp_name='龚菲琳', email='gongfeilin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100043; -- 徐琪婉 → 龚菲琳
UPDATE sys_user SET user_name='gongfeilin', real_name='龚菲琳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100043; -- 徐琪婉 → 龚菲琳 / gongfeilin
UPDATE sys_employee SET emp_name='叶静月', email='yejingyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100044; -- 吴玥蓉 → 叶静月
UPDATE sys_user SET user_name='yejingyue', real_name='叶静月', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100044; -- 吴玥蓉 → 叶静月 / yejingyue
UPDATE sys_employee SET emp_name='黎宁敏', email='liningmin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100045; -- 杨璐丹 → 黎宁敏
UPDATE sys_user SET user_name='liningmin', real_name='黎宁敏', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100045; -- 杨璐丹 → 黎宁敏 / liningmin
UPDATE sys_employee SET emp_name='崔薇清', email='cuiweiqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100046; -- 黄宁嘉 → 崔薇清
UPDATE sys_user SET user_name='cuiweiqing', real_name='崔薇清', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100046; -- 黄宁嘉 → 崔薇清 / cuiweiqing
UPDATE sys_employee SET emp_name='邹艺悦', email='zouyiyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100047; -- 陈璇玲 → 邹艺悦
UPDATE sys_user SET user_name='zouyiyue', real_name='邹艺悦', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100047; -- 陈璇玲 → 邹艺悦 / zouyiyue
UPDATE sys_employee SET emp_name='姜云菲', email='jiangyunfei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100048; -- 胡雪珂 → 姜云菲
UPDATE sys_user SET user_name='jiangyunfei', real_name='姜云菲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100048; -- 胡雪珂 → 姜云菲 / jiangyunfei
UPDATE sys_employee SET emp_name='孙慧燕', email='sunhuiyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100049; -- 罗艺敏 → 孙慧燕
UPDATE sys_user SET user_name='sunhuiyan', real_name='孙慧燕', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100049; -- 罗艺敏 → 孙慧燕 / sunhuiyan
UPDATE sys_employee SET emp_name='许曼婉', email='xumanwan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100050; -- 刘莉萍 → 许曼婉
UPDATE sys_user SET user_name='xumanwan', real_name='许曼婉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100050; -- 刘莉萍 → 许曼婉 / xumanwan
UPDATE sys_employee SET emp_name='刘雪艳', email='liuxueyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100051; -- 王婉怡 → 刘雪艳
UPDATE sys_user SET user_name='liuxueyan', real_name='刘雪艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100051; -- 王婉怡 → 刘雪艳 / liuxueyan
UPDATE sys_employee SET emp_name='张沁蕊', email='zhangqinrui@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100052; -- 许晴怡 → 张沁蕊
UPDATE sys_user SET user_name='zhangqinrui', real_name='张沁蕊', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100052; -- 许晴怡 → 张沁蕊 / zhangqinrui
UPDATE sys_employee SET emp_name='张敏颖', email='zhangminying@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100053; -- 王霞珂 → 张敏颖
UPDATE sys_user SET user_name='zhangminying', real_name='张敏颖', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100053; -- 王霞珂 → 张敏颖 / zhangminying
UPDATE sys_employee SET emp_name='黄馨云', email='huangxinyun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100054; -- 邓媛菲 → 黄馨云
UPDATE sys_user SET user_name='huangxinyun', real_name='黄馨云', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100054; -- 邓媛菲 → 黄馨云 / huangxinyun
UPDATE sys_employee SET emp_name='张娟玥', email='zhangjuanyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100055; -- 朱雯莉 → 张娟玥
UPDATE sys_user SET user_name='zhangjuanyue', real_name='张娟玥', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100055; -- 朱雯莉 → 张娟玥 / zhangjuanyue
UPDATE sys_employee SET emp_name='夏欣芳', email='xiaxinfang@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100056; -- 杨佳珍 → 夏欣芳
UPDATE sys_user SET user_name='xiaxinfang', real_name='夏欣芳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100056; -- 杨佳珍 → 夏欣芳 / xiaxinfang
UPDATE sys_employee SET emp_name='邓萍嘉', email='dengpingjia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100057; -- 郭雪宁 → 邓萍嘉
UPDATE sys_user SET user_name='dengpingjia', real_name='邓萍嘉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100057; -- 郭雪宁 → 邓萍嘉 / dengpingjia
UPDATE sys_employee SET emp_name='赵雯佳', email='zhaowenjia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100058; -- 王璇舒 → 赵雯佳
UPDATE sys_user SET user_name='zhaowenjia', real_name='赵雯佳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100058; -- 王璇舒 → 赵雯佳 / zhaowenjia
UPDATE sys_employee SET emp_name='邓月艳', email='dengyueyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100059; -- 陆汐莉 → 邓月艳
UPDATE sys_user SET user_name='dengyueyan', real_name='邓月艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100059; -- 陆汐莉 → 邓月艳 / dengyueyan
UPDATE sys_employee SET emp_name='王芳瑾', email='wangfangjin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100060; -- 简慧语 → 王芳瑾
UPDATE sys_user SET user_name='wangfangjin', real_name='王芳瑾', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100060; -- 简慧语 → 王芳瑾 / wangfangjin
UPDATE sys_employee SET emp_name='封琴雯', email='fengqinwen@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100061; -- 姬佳红 → 封琴雯
UPDATE sys_user SET user_name='fengqinwen', real_name='封琴雯', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100061; -- 姬佳红 → 封琴雯 / fengqinwen
UPDATE sys_employee SET emp_name='王华萍', email='wanghuaping@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100062; -- 陈沁欣 → 王华萍
UPDATE sys_user SET user_name='wanghuaping', real_name='王华萍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100062; -- 陈沁欣 → 王华萍 / wanghuaping
UPDATE sys_employee SET emp_name='周馨玲', email='zhouxinling@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100063; -- 金晴莉 → 周馨玲
UPDATE sys_user SET user_name='zhouxinling', real_name='周馨玲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100063; -- 金晴莉 → 周馨玲 / zhouxinling
UPDATE sys_employee SET emp_name='黄蕊汐', email='huangruixi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100064; -- 吴媛珍 → 黄蕊汐
UPDATE sys_user SET user_name='huangruixi', real_name='黄蕊汐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100064; -- 吴媛珍 → 黄蕊汐 / huangruixi
UPDATE sys_employee SET emp_name='张清汐', email='zhangqingxi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100065; -- 周琪汐 → 张清汐
UPDATE sys_user SET user_name='zhangqingxi', real_name='张清汐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100065; -- 周琪汐 → 张清汐 / zhangqingxi
UPDATE sys_employee SET emp_name='魏婷瑾', email='weitingjin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100066; -- 漆芳悦 → 魏婷瑾
UPDATE sys_user SET user_name='weitingjin', real_name='魏婷瑾', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100066; -- 漆芳悦 → 魏婷瑾 / weitingjin
UPDATE sys_employee SET emp_name='梁璇舒', email='liangxuanshu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100067; -- 孙华琪 → 梁璇舒
UPDATE sys_user SET user_name='liangxuanshu', real_name='梁璇舒', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100067; -- 孙华琪 → 梁璇舒 / liangxuanshu
UPDATE sys_employee SET emp_name='朱清琪', email='zhuqingqi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100068; -- 薛丽婷 → 朱清琪
UPDATE sys_user SET user_name='zhuqingqi', real_name='朱清琪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100068; -- 薛丽婷 → 朱清琪 / zhuqingqi
UPDATE sys_employee SET emp_name='王蕾兰', email='wangleilan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100069; -- 付悦舒 → 王蕾兰
UPDATE sys_user SET user_name='wangleilan', real_name='王蕾兰', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100069; -- 付悦舒 → 王蕾兰 / wangleilan
UPDATE sys_employee SET emp_name='赵英菲', email='zhaoyingfei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100070; -- 马璇春 → 赵英菲
UPDATE sys_user SET user_name='zhaoyingfei', real_name='赵英菲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100070; -- 马璇春 → 赵英菲 / zhaoyingfei
UPDATE sys_employee SET emp_name='王兰洁', email='wanglanjie@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100071; -- 普嘉芳 → 王兰洁
UPDATE sys_user SET user_name='wanglanjie', real_name='王兰洁', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100071; -- 普嘉芳 → 王兰洁 / wanglanjie
UPDATE sys_employee SET emp_name='陈梅瑶', email='chenmeiyao@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100072; -- 尧薇梅 → 陈梅瑶
UPDATE sys_user SET user_name='chenmeiyao', real_name='陈梅瑶', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100072; -- 尧薇梅 → 陈梅瑶 / chenmeiyao
UPDATE sys_employee SET emp_name='许舒倩', email='xushuqian@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100073; -- 凌慧清 → 许舒倩
UPDATE sys_user SET user_name='xushuqian', real_name='许舒倩', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100073; -- 凌慧清 → 许舒倩 / xushuqian
UPDATE sys_employee SET emp_name='于蓉雪', email='yurongxue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100074; -- 陈蕊雅 → 于蓉雪
UPDATE sys_user SET user_name='yurongxue', real_name='于蓉雪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100074; -- 陈蕊雅 → 于蓉雪 / yurongxue
UPDATE sys_employee SET emp_name='陈慧静', email='chenhuijing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100075; -- 钟雯菲 → 陈慧静
UPDATE sys_user SET user_name='chenhuijing', real_name='陈慧静', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100075; -- 钟雯菲 → 陈慧静 / chenhuijing
UPDATE sys_employee SET emp_name='马艺媛', email='mayiyuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100076; -- 张妍艳 → 马艺媛
UPDATE sys_user SET user_name='mayiyuan', real_name='马艺媛', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100076; -- 张妍艳 → 马艺媛 / mayiyuan
UPDATE sys_employee SET emp_name='吴华瑾', email='wuhuajin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100077; -- 王慧静 → 吴华瑾
UPDATE sys_user SET user_name='wuhuajin', real_name='吴华瑾', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100077; -- 王慧静 → 吴华瑾 / wuhuajin
UPDATE sys_employee SET emp_name='陈菲宁', email='chenfeining@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100078; -- 覃琪蕊 → 陈菲宁
UPDATE sys_user SET user_name='chenfeining', real_name='陈菲宁', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100078; -- 覃琪蕊 → 陈菲宁 / chenfeining
UPDATE sys_employee SET emp_name='黄珍宁', email='huangzhenning@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100079; -- 钱霞慧 → 黄珍宁
UPDATE sys_user SET user_name='huangzhenning', real_name='黄珍宁', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100079; -- 钱霞慧 → 黄珍宁 / huangzhenning
UPDATE sys_employee SET emp_name='李瑾舒', email='lijinshu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100080; -- 王薇艺 → 李瑾舒
UPDATE sys_user SET user_name='lijinshu', real_name='李瑾舒', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100080; -- 王薇艺 → 李瑾舒 / lijinshu
UPDATE sys_employee SET emp_name='吴琴玲', email='wuqinling@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100081; -- 来欣桐 → 吴琴玲
UPDATE sys_user SET user_name='wuqinling', real_name='吴琴玲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100081; -- 来欣桐 → 吴琴玲 / wuqinling
UPDATE sys_employee SET emp_name='程然怡', email='chengranyi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100082; -- 刘琪丹 → 程然怡
UPDATE sys_user SET user_name='chengranyi', real_name='程然怡', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100082; -- 刘琪丹 → 程然怡 / chengranyi
UPDATE sys_employee SET emp_name='刘青雯', email='liuqingwen@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100083; -- 曾舒青 → 刘青雯
UPDATE sys_user SET user_name='liuqingwen', real_name='刘青雯', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100083; -- 曾舒青 → 刘青雯 / liuqingwen
UPDATE sys_employee SET emp_name='孙红蓉', email='sunhongrong@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100084; -- 赵婉洁 → 孙红蓉
UPDATE sys_user SET user_name='sunhongrong', real_name='孙红蓉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100084; -- 赵婉洁 → 孙红蓉 / sunhongrong
UPDATE sys_employee SET emp_name='华春敏', email='huachunmin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100085; -- 朱然霞 → 华春敏
UPDATE sys_user SET user_name='huachunmin', real_name='华春敏', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100085; -- 朱然霞 → 华春敏 / huachunmin
UPDATE sys_employee SET emp_name='黄思璇', email='huangsixuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100086; -- 居兰清 → 黄思璇
UPDATE sys_user SET user_name='huangsixuan', real_name='黄思璇', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100086; -- 居兰清 → 黄思璇 / huangsixuan
UPDATE sys_employee SET emp_name='孙佳媛', email='sunjiayuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100087; -- 王桐馨 → 孙佳媛
UPDATE sys_user SET user_name='sunjiayuan', real_name='孙佳媛', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100087; -- 王桐馨 → 孙佳媛 / sunjiayuan
UPDATE sys_employee SET emp_name='陶璇璐', email='taoxuanlu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100088; -- 杨瑶丹 → 陶璇璐
UPDATE sys_user SET user_name='taoxuanlu', real_name='陶璇璐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100088; -- 杨瑶丹 → 陶璇璐 / taoxuanlu
UPDATE sys_employee SET emp_name='张媛月', email='zhangyuanyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100089; -- 杨妍娟 → 张媛月
UPDATE sys_user SET user_name='zhangyuanyue', real_name='张媛月', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100089; -- 杨妍娟 → 张媛月 / zhangyuanyue
UPDATE sys_employee SET emp_name='周艳梅', email='zhouyanmei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100090; -- 冼语雅 → 周艳梅
UPDATE sys_user SET user_name='zhouyanmei', real_name='周艳梅', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100090; -- 冼语雅 → 周艳梅 / zhouyanmei
UPDATE sys_employee SET emp_name='祖蓉雯', email='zurongwen@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100091; -- 陶璇晴 → 祖蓉雯
UPDATE sys_user SET user_name='zurongwen', real_name='祖蓉雯', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100091; -- 陶璇晴 → 祖蓉雯 / zurongwen
UPDATE sys_employee SET emp_name='胡娴青', email='huxianqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100092; -- 夏璇语 → 胡娴青
UPDATE sys_user SET user_name='huxianqing', real_name='胡娴青', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100092; -- 夏璇语 → 胡娴青 / huxianqing
UPDATE sys_employee SET emp_name='高思菲', email='gaosifei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100093; -- 向洁汐 → 高思菲
UPDATE sys_user SET user_name='gaosifei', real_name='高思菲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100093; -- 向洁汐 → 高思菲 / gaosifei
UPDATE sys_employee SET emp_name='郭洁月', email='guojieyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100094; -- 杨清雅 → 郭洁月
UPDATE sys_user SET user_name='guojieyue', real_name='郭洁月', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100094; -- 杨清雅 → 郭洁月 / guojieyue
UPDATE sys_employee SET emp_name='王艳倩', email='wangyanqian@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100095; -- 李娟秀 → 王艳倩
UPDATE sys_user SET user_name='wangyanqian', real_name='王艳倩', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100095; -- 李娟秀 → 王艳倩 / wangyanqian
UPDATE sys_employee SET emp_name='苟霞沁', email='gouxiaqin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100096; -- 高雪珍 → 苟霞沁
UPDATE sys_user SET user_name='gouxiaqin', real_name='苟霞沁', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100096; -- 高雪珍 → 苟霞沁 / gouxiaqin
UPDATE sys_employee SET emp_name='卞艳芳', email='bianyanfang@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100097; -- 唐婷清 → 卞艳芳
UPDATE sys_user SET user_name='bianyanfang', real_name='卞艳芳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100097; -- 唐婷清 → 卞艳芳 / bianyanfang
UPDATE sys_employee SET emp_name='高晴馨', email='gaoqingxin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100098; -- 刘梅佳 → 高晴馨
UPDATE sys_user SET user_name='gaoqingxin', real_name='高晴馨', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100098; -- 刘梅佳 → 高晴馨 / gaoqingxin
UPDATE sys_employee SET emp_name='严雯芳', email='yanwenfang@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100099; -- 汤曼春 → 严雯芳
UPDATE sys_user SET user_name='yanwenfang', real_name='严雯芳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100099; -- 汤曼春 → 严雯芳 / yanwenfang
UPDATE sys_employee SET emp_name='王玥悦', email='wangyueyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100100; -- 闫莉怡 → 王玥悦
UPDATE sys_user SET user_name='wangyueyue', real_name='王玥悦', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100100; -- 闫莉怡 → 王玥悦 / wangyueyue
UPDATE sys_employee SET emp_name='张华萍', email='zhanghuaping@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100101; -- 张玥怡 → 张华萍
UPDATE sys_user SET user_name='zhanghuaping', real_name='张华萍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100101; -- 张玥怡 → 张华萍 / zhanghuaping
UPDATE sys_employee SET emp_name='宁梅婉', email='ningmeiwan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100102; -- 公孙雪雯 → 宁梅婉
UPDATE sys_user SET user_name='ningmeiwan', real_name='宁梅婉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100102; -- 公孙雪雯 → 宁梅婉 / ningmeiwan
UPDATE sys_employee SET emp_name='魏颖雅', email='weiyingya@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100103; -- 劳雪蕾 → 魏颖雅
UPDATE sys_user SET user_name='weiyingya', real_name='魏颖雅', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100103; -- 劳雪蕾 → 魏颖雅 / weiyingya
UPDATE sys_employee SET emp_name='卢菲婷', email='lufeiting@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100104; -- 孔瑾琳 → 卢菲婷
UPDATE sys_user SET user_name='lufeiting', real_name='卢菲婷', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100104; -- 孔瑾琳 → 卢菲婷 / lufeiting
UPDATE sys_employee SET emp_name='杨英珂', email='yangyingke@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100105; -- 梁佳敏 → 杨英珂
UPDATE sys_user SET user_name='yangyingke', real_name='杨英珂', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100105; -- 梁佳敏 → 杨英珂 / yangyingke
UPDATE sys_employee SET emp_name='邓华婷', email='denghuating@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100106; -- 胡曼珍 → 邓华婷
UPDATE sys_user SET user_name='denghuating', real_name='邓华婷', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100106; -- 胡曼珍 → 邓华婷 / denghuating
UPDATE sys_employee SET emp_name='刘婉悦', email='liuwanyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100107; -- 沈静雅 → 刘婉悦
UPDATE sys_user SET user_name='liuwanyue', real_name='刘婉悦', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100107; -- 沈静雅 → 刘婉悦 / liuwanyue
UPDATE sys_employee SET emp_name='王红曼', email='wanghongman@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100108; -- 林丹媛 → 王红曼
UPDATE sys_user SET user_name='wanghongman', real_name='王红曼', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100108; -- 林丹媛 → 王红曼 / wanghongman
UPDATE sys_employee SET emp_name='谢蕾琴', email='xieleiqin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100109; -- 童然丹 → 谢蕾琴
UPDATE sys_user SET user_name='xieleiqin', real_name='谢蕾琴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100109; -- 童然丹 → 谢蕾琴 / xieleiqin
UPDATE sys_employee SET emp_name='韩娴琴', email='hanxianqin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100110; -- 龙芳瑶 → 韩娴琴
UPDATE sys_user SET user_name='hanxianqin', real_name='韩娴琴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100110; -- 龙芳瑶 → 韩娴琴 / hanxianqin
UPDATE sys_employee SET emp_name='曹雅丽', email='caoyali@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100111; -- 黄琳馨 → 曹雅丽
UPDATE sys_user SET user_name='caoyali', real_name='曹雅丽', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100111; -- 黄琳馨 → 曹雅丽 / caoyali
UPDATE sys_employee SET emp_name='丁东川', email='dingdongchuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100112; -- 哈云海 → 丁东川
UPDATE sys_user SET user_name='dingdongchuan', real_name='丁东川', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100112; -- 哈云海 → 丁东川 / dingdongchuan
UPDATE sys_employee SET emp_name='鲍涛中', email='baotaozhong@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100113; -- 祁奕涛 → 鲍涛中
UPDATE sys_user SET user_name='baotaozhong', real_name='鲍涛中', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100113; -- 祁奕涛 → 鲍涛中 / baotaozhong
UPDATE sys_employee SET emp_name='陈松平', email='chensongping@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100114; -- 邵杰国 → 陈松平
UPDATE sys_user SET user_name='chensongping', real_name='陈松平', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100114; -- 邵杰国 → 陈松平 / chensongping
UPDATE sys_employee SET emp_name='吕娴萍', email='lvxianping@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100115; -- 熊春霞 → 吕娴萍
UPDATE sys_user SET user_name='lvxianping', real_name='吕娴萍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100115; -- 熊春霞 → 吕娴萍 / lvxianping
UPDATE sys_employee SET emp_name='晏澜娴', email='yanlanxian@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100116; -- 孟丽玥 → 晏澜娴
UPDATE sys_user SET user_name='yanlanxian', real_name='晏澜娴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100116; -- 孟丽玥 → 晏澜娴 / yanlanxian
UPDATE sys_employee SET emp_name='肖静珍', email='xiaojingzhen@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100117; -- 王珊婷 → 肖静珍
UPDATE sys_user SET user_name='xiaojingzhen', real_name='肖静珍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100117; -- 王珊婷 → 肖静珍 / xiaojingzhen
UPDATE sys_employee SET emp_name='骆琳青', email='luolinqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100118; -- 薛兰娴 → 骆琳青
UPDATE sys_user SET user_name='luolinqing', real_name='骆琳青', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100118; -- 薛兰娴 → 骆琳青 / luolinqing
UPDATE sys_employee SET emp_name='贾曼敏', email='jiamanmin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100119; -- 周晴春 → 贾曼敏
UPDATE sys_user SET user_name='jiamanmin', real_name='贾曼敏', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100119; -- 周晴春 → 贾曼敏 / jiamanmin
UPDATE sys_employee SET emp_name='朱瑾沁', email='zhujinqin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100120; -- 谭兰红 → 朱瑾沁
UPDATE sys_user SET user_name='zhujinqin', real_name='朱瑾沁', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100120; -- 谭兰红 → 朱瑾沁 / zhujinqin
UPDATE sys_employee SET emp_name='谭娴曼', email='tanxianman@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100121; -- 郭琪思 → 谭娴曼
UPDATE sys_user SET user_name='tanxianman', real_name='谭娴曼', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100121; -- 郭琪思 → 谭娴曼 / tanxianman
UPDATE sys_employee SET emp_name='李英青', email='liyingqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100122; -- 李婉媛 → 李英青
UPDATE sys_user SET user_name='liyingqing', real_name='李英青', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100122; -- 李婉媛 → 李英青 / liyingqing
UPDATE sys_employee SET emp_name='陶娟艳', email='taojuanyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100123; -- 杨敏澜 → 陶娟艳
UPDATE sys_user SET user_name='taojuanyan', real_name='陶娟艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100123; -- 杨敏澜 → 陶娟艳 / taojuanyan
UPDATE sys_employee SET emp_name='李奕德', email='liyide@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100124; -- 黎建澈 → 李奕德
UPDATE sys_user SET user_name='liyide', real_name='李奕德', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100124; -- 黎建澈 → 李奕德 / liyide
UPDATE sys_employee SET emp_name='蔡凯武', email='caikaiwu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100125; -- 李凯泽 → 蔡凯武
UPDATE sys_user SET user_name='caikaiwu', real_name='蔡凯武', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100125; -- 李凯泽 → 蔡凯武 / caikaiwu
UPDATE sys_employee SET emp_name='张军刚', email='zhangjungang@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100126; -- 马鹏志 → 张军刚
UPDATE sys_user SET user_name='zhangjungang', real_name='张军刚', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100126; -- 马鹏志 → 张军刚 / zhangjungang
UPDATE sys_employee SET emp_name='魏然宁', email='weiranning@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100127; -- 虞云琴 → 魏然宁
UPDATE sys_user SET user_name='weiranning', real_name='魏然宁', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100127; -- 虞云琴 → 魏然宁 / weiranning
UPDATE sys_employee SET emp_name='秦娟兰', email='qinjuanlan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100128; -- 李颖华 → 秦娟兰
UPDATE sys_user SET user_name='qinjuanlan', real_name='秦娟兰', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100128; -- 李颖华 → 秦娟兰 / qinjuanlan
UPDATE sys_employee SET emp_name='王欣媛', email='wangxinyuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100129; -- 李艳玥 → 王欣媛
UPDATE sys_user SET user_name='wangxinyuan', real_name='王欣媛', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100129; -- 李艳玥 → 王欣媛 / wangxinyuan
UPDATE sys_employee SET emp_name='龚艺珍', email='gongyizhen@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100130; -- 王曼蕊 → 龚艺珍
UPDATE sys_user SET user_name='gongyizhen', real_name='龚艺珍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100130; -- 王曼蕊 → 龚艺珍 / gongyizhen
UPDATE sys_employee SET emp_name='谢雯艳', email='xiewenyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100131; -- 李蓉云 → 谢雯艳
UPDATE sys_user SET user_name='xiewenyan', real_name='谢雯艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100131; -- 李蓉云 → 谢雯艳 / xiewenyan
UPDATE sys_employee SET emp_name='李华馨', email='lihuaxin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100132; -- 麻梅然 → 李华馨
UPDATE sys_user SET user_name='lihuaxin', real_name='李华馨', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100132; -- 麻梅然 → 李华馨 / lihuaxin
UPDATE sys_employee SET emp_name='李颖玲', email='liyingling@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100133; -- 吴薇秀 → 李颖玲
UPDATE sys_user SET user_name='liyingling', real_name='李颖玲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100133; -- 吴薇秀 → 李颖玲 / liyingling
UPDATE sys_employee SET emp_name='聂婷红', email='nietinghong@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100134; -- 何秀梅 → 聂婷红
UPDATE sys_user SET user_name='nietinghong', real_name='聂婷红', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100134; -- 何秀梅 → 聂婷红 / nietinghong
UPDATE sys_employee SET emp_name='顾燕莉', email='guyanli@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100135; -- 白丹汐 → 顾燕莉
UPDATE sys_user SET user_name='guyanli', real_name='顾燕莉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100135; -- 白丹汐 → 顾燕莉 / guyanli
UPDATE sys_employee SET emp_name='闫云萍', email='yanyunping@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100136; -- 湛梅雅 → 闫云萍
UPDATE sys_user SET user_name='yanyunping', real_name='闫云萍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100136; -- 湛梅雅 → 闫云萍 / yanyunping
UPDATE sys_employee SET emp_name='刘敏蕾', email='liuminlei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100137; -- 张珍馨 → 刘敏蕾
UPDATE sys_user SET user_name='liuminlei', real_name='刘敏蕾', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100137; -- 张珍馨 → 刘敏蕾 / liuminlei
UPDATE sys_employee SET emp_name='王川海', email='wangchuanhai@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100138; -- 胡睿松 → 王川海
UPDATE sys_user SET user_name='wangchuanhai', real_name='王川海', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100138; -- 胡睿松 → 王川海 / wangchuanhai
UPDATE sys_employee SET emp_name='李兰珂', email='lilanke@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100139; -- 李汐清 → 李兰珂
UPDATE sys_user SET user_name='lilanke', real_name='李兰珂', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100139; -- 李汐清 → 李兰珂 / lilanke
UPDATE sys_employee SET emp_name='徐琳语', email='xulinyu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100140; -- 刘艺璇 → 徐琳语
UPDATE sys_user SET user_name='xulinyu', real_name='徐琳语', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100140; -- 刘艺璇 → 徐琳语 / xulinyu
UPDATE sys_employee SET emp_name='吕雅婷', email='lvyating@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100141; -- 刘汐璐 → 吕雅婷
UPDATE sys_user SET user_name='lvyating', real_name='吕雅婷', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100141; -- 刘汐璐 → 吕雅婷 / lvyating
UPDATE sys_employee SET emp_name='李秀青', email='lixiuqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100142; -- 林丽雅 → 李秀青
UPDATE sys_user SET user_name='lixiuqing', real_name='李秀青', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100142; -- 林丽雅 → 李秀青 / lixiuqing
UPDATE sys_employee SET emp_name='冯梅洁', email='fengmeijie@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100143; -- 刘雅瑶 → 冯梅洁
UPDATE sys_user SET user_name='fengmeijie', real_name='冯梅洁', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100143; -- 刘雅瑶 → 冯梅洁 / fengmeijie
UPDATE sys_employee SET emp_name='刘琳丹', email='liulindan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100144; -- 池瑾菲 → 刘琳丹
UPDATE sys_user SET user_name='liulindan', real_name='刘琳丹', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100144; -- 池瑾菲 → 刘琳丹 / liulindan
UPDATE sys_employee SET emp_name='陈汐青', email='chenxiqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100145; -- 韦婷艳 → 陈汐青
UPDATE sys_user SET user_name='chenxiqing', real_name='陈汐青', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100145; -- 韦婷艳 → 陈汐青 / chenxiqing
UPDATE sys_employee SET emp_name='张玥璇', email='zhangyuexuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100146; -- 马珊玲 → 张玥璇
UPDATE sys_user SET user_name='zhangyuexuan', real_name='张玥璇', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100146; -- 马珊玲 → 张玥璇 / zhangyuexuan
UPDATE sys_employee SET emp_name='王瑶萍', email='wangyaoping@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100147; -- 陈琴琳 → 王瑶萍
UPDATE sys_user SET user_name='wangyaoping', real_name='王瑶萍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100147; -- 陈琴琳 → 王瑶萍 / wangyaoping
UPDATE sys_employee SET emp_name='贾秀妍', email='jiaxiuyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100148; -- 乔月梅 → 贾秀妍
UPDATE sys_user SET user_name='jiaxiuyan', real_name='贾秀妍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100148; -- 乔月梅 → 贾秀妍 / jiaxiuyan
UPDATE sys_employee SET emp_name='张璇琴', email='zhangxuanqin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100149; -- 郑媛清 → 张璇琴
UPDATE sys_user SET user_name='zhangxuanqin', real_name='张璇琴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100149; -- 郑媛清 → 张璇琴 / zhangxuanqin
UPDATE sys_employee SET emp_name='叶丹悦', email='yedanyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100150; -- 陈雅岑 → 叶丹悦
UPDATE sys_user SET user_name='yedanyue', real_name='叶丹悦', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100150; -- 陈雅岑 → 叶丹悦 / yedanyue
UPDATE sys_employee SET emp_name='李嘉春', email='lijiachun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100151; -- 娄娴桐 → 李嘉春
UPDATE sys_user SET user_name='lijiachun', real_name='李嘉春', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100151; -- 娄娴桐 → 李嘉春 / lijiachun
UPDATE sys_employee SET emp_name='李霞雪', email='lixiaxue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100152; -- 王菲雪 → 李霞雪
UPDATE sys_user SET user_name='lixiaxue', real_name='李霞雪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100152; -- 王菲雪 → 李霞雪 / lixiaxue
UPDATE sys_employee SET emp_name='刘舒琪', email='liushuqi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100153; -- 王语宁 → 刘舒琪
UPDATE sys_user SET user_name='liushuqi', real_name='刘舒琪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100153; -- 王语宁 → 刘舒琪 / liushuqi
UPDATE sys_employee SET emp_name='马丽馨', email='malixin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100154; -- 都沁蕊 → 马丽馨
UPDATE sys_user SET user_name='malixin', real_name='马丽馨', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100154; -- 都沁蕊 → 马丽馨 / malixin
UPDATE sys_employee SET emp_name='陈蓉菲', email='chenrongfei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100155; -- 陈婷梅 → 陈蓉菲
UPDATE sys_user SET user_name='chenrongfei', real_name='陈蓉菲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100155; -- 陈婷梅 → 陈蓉菲 / chenrongfei
UPDATE sys_employee SET emp_name='张燕梅', email='zhangyanmei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100156; -- 李晴芳 → 张燕梅
UPDATE sys_user SET user_name='zhangyanmei', real_name='张燕梅', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100156; -- 李晴芳 → 张燕梅 / zhangyanmei
UPDATE sys_employee SET emp_name='邵琪怡', email='shaoqiyi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100157; -- 莫悦蓉 → 邵琪怡
UPDATE sys_user SET user_name='shaoqiyi', real_name='邵琪怡', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100157; -- 莫悦蓉 → 邵琪怡 / shaoqiyi
UPDATE sys_employee SET emp_name='何月晴', email='heyueqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100158; -- 叶霞璐 → 何月晴
UPDATE sys_user SET user_name='heyueqing', real_name='何月晴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100158; -- 叶霞璐 → 何月晴 / heyueqing
UPDATE sys_employee SET emp_name='徐青燕', email='xuqingyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100159; -- 许娟蓉 → 徐青燕
UPDATE sys_user SET user_name='xuqingyan', real_name='徐青燕', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100159; -- 许娟蓉 → 徐青燕 / xuqingyan
UPDATE sys_employee SET emp_name='钱蕾丽', email='qianleili@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100160; -- 杜薇红 → 钱蕾丽
UPDATE sys_user SET user_name='qianleili', real_name='钱蕾丽', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100160; -- 杜薇红 → 钱蕾丽 / qianleili
UPDATE sys_employee SET emp_name='尹红艺', email='yinhongyi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100161; -- 惠桐悦 → 尹红艺
UPDATE sys_user SET user_name='yinhongyi', real_name='尹红艺', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100161; -- 惠桐悦 → 尹红艺 / yinhongyi
UPDATE sys_employee SET emp_name='刘妍燕', email='liuyanyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100162; -- 雍芳媛 → 刘妍燕
UPDATE sys_user SET user_name='liuyanyan', real_name='刘妍燕', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100162; -- 雍芳媛 → 刘妍燕 / liuyanyan
UPDATE sys_employee SET emp_name='韦慧燕', email='weihuiyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100163; -- 黄璇桐 → 韦慧燕
UPDATE sys_user SET user_name='weihuiyan', real_name='韦慧燕', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100163; -- 黄璇桐 → 韦慧燕 / weihuiyan
UPDATE sys_employee SET emp_name='许春妍', email='xuchunyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100164; -- 缪涵怡 → 许春妍
UPDATE sys_user SET user_name='xuchunyan', real_name='许春妍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100164; -- 缪涵怡 → 许春妍 / xuchunyan
UPDATE sys_employee SET emp_name='黄娟敏', email='huangjuanmin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100165; -- 孙兰燕 → 黄娟敏
UPDATE sys_user SET user_name='huangjuanmin', real_name='黄娟敏', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100165; -- 孙兰燕 → 黄娟敏 / huangjuanmin
UPDATE sys_employee SET emp_name='江珂娴', email='jiangkexian@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100166; -- 李珍琴 → 江珂娴
UPDATE sys_user SET user_name='jiangkexian', real_name='江珂娴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100166; -- 李珍琴 → 江珂娴 / jiangkexian
UPDATE sys_employee SET emp_name='白桐莉', email='baitongli@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100167; -- 黄芳珂 → 白桐莉
UPDATE sys_user SET user_name='baitongli', real_name='白桐莉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100167; -- 黄芳珂 → 白桐莉 / baitongli
UPDATE sys_employee SET emp_name='黄薇思', email='huangweisi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100168; -- 陈璇雅 → 黄薇思
UPDATE sys_user SET user_name='huangweisi', real_name='黄薇思', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100168; -- 陈璇雅 → 黄薇思 / huangweisi
UPDATE sys_employee SET emp_name='李雯语', email='liwenyu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100169; -- 覃莉梅 → 李雯语
UPDATE sys_user SET user_name='liwenyu', real_name='李雯语', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100169; -- 覃莉梅 → 李雯语 / liwenyu
UPDATE sys_employee SET emp_name='彭华秀', email='penghuaxiu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100170; -- 王曼秀 → 彭华秀
UPDATE sys_user SET user_name='penghuaxiu', real_name='彭华秀', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100170; -- 王曼秀 → 彭华秀 / penghuaxiu
UPDATE sys_employee SET emp_name='李媛婷', email='liyuanting@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100171; -- 阚秀舒 → 李媛婷
UPDATE sys_user SET user_name='liyuanting', real_name='李媛婷', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100171; -- 阚秀舒 → 李媛婷 / liyuanting
UPDATE sys_employee SET emp_name='刘青慧', email='liuqinghui@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100172; -- 陈悦曼 → 刘青慧
UPDATE sys_user SET user_name='liuqinghui', real_name='刘青慧', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100172; -- 陈悦曼 → 刘青慧 / liuqinghui
UPDATE sys_employee SET emp_name='诸葛桐慧', email='zhugetonghui@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100173; -- 崔岑琴 → 诸葛桐慧
UPDATE sys_user SET user_name='zhugetonghui', real_name='诸葛桐慧', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100173; -- 崔岑琴 → 诸葛桐慧 / zhugetonghui
UPDATE sys_employee SET emp_name='吕琳琴', email='lvlinqin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100174; -- 谢娟悦 → 吕琳琴
UPDATE sys_user SET user_name='lvlinqin', real_name='吕琳琴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100174; -- 谢娟悦 → 吕琳琴 / lvlinqin
UPDATE sys_employee SET emp_name='李雪嘉', email='lixuejia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100175; -- 迟瑾云 → 李雪嘉
UPDATE sys_user SET user_name='lixuejia', real_name='李雪嘉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100175; -- 迟瑾云 → 李雪嘉 / lixuejia
UPDATE sys_employee SET emp_name='黄月英', email='huangyueying@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100176; -- 高娴雅 → 黄月英
UPDATE sys_user SET user_name='huangyueying', real_name='黄月英', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100176; -- 高娴雅 → 黄月英 / huangyueying
UPDATE sys_employee SET emp_name='梅涵兰', email='meihanlan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100177; -- 周晴澜 → 梅涵兰
UPDATE sys_user SET user_name='meihanlan', real_name='梅涵兰', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100177; -- 周晴澜 → 梅涵兰 / meihanlan
UPDATE sys_employee SET emp_name='卜娟洁', email='bujuanjie@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100178; -- 李蓉沁 → 卜娟洁
UPDATE sys_user SET user_name='bujuanjie', real_name='卜娟洁', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100178; -- 李蓉沁 → 卜娟洁 / bujuanjie
UPDATE sys_employee SET emp_name='刘澜倩', email='liulanqian@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100179; -- 吴涵菲 → 刘澜倩
UPDATE sys_user SET user_name='liulanqian', real_name='刘澜倩', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100179; -- 吴涵菲 → 刘澜倩 / liulanqian
UPDATE sys_employee SET emp_name='汤琳艳', email='tanglinyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100180; -- 马怡燕 → 汤琳艳
UPDATE sys_user SET user_name='tanglinyan', real_name='汤琳艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100180; -- 马怡燕 → 汤琳艳 / tanglinyan
UPDATE sys_employee SET emp_name='吕沁芳', email='lvqinfang@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100181; -- 侯艺婷 → 吕沁芳
UPDATE sys_user SET user_name='lvqinfang', real_name='吕沁芳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100181; -- 侯艺婷 → 吕沁芳 / lvqinfang
UPDATE sys_employee SET emp_name='高倩蕊', email='gaoqianrui@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100182; -- 马兰澜 → 高倩蕊
UPDATE sys_user SET user_name='gaoqianrui', real_name='高倩蕊', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100182; -- 马兰澜 → 高倩蕊 / gaoqianrui
UPDATE sys_employee SET emp_name='邓秀兰', email='dengxiulan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100183; -- 李清桐 → 邓秀兰
UPDATE sys_user SET user_name='dengxiulan', real_name='邓秀兰', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100183; -- 李清桐 → 邓秀兰 / dengxiulan
UPDATE sys_employee SET emp_name='李舒曼', email='lishuman@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100184; -- 万婉汐 → 李舒曼
UPDATE sys_user SET user_name='lishuman', real_name='李舒曼', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100184; -- 万婉汐 → 李舒曼 / lishuman
UPDATE sys_employee SET emp_name='孔丽璇', email='konglixuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100185; -- 王岑华 → 孔丽璇
UPDATE sys_user SET user_name='konglixuan', real_name='孔丽璇', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100185; -- 王岑华 → 孔丽璇 / konglixuan
UPDATE sys_employee SET emp_name='杨沁洁', email='yangqinjie@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100186; -- 晁佳嘉 → 杨沁洁
UPDATE sys_user SET user_name='yangqinjie', real_name='杨沁洁', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100186; -- 晁佳嘉 → 杨沁洁 / yangqinjie
UPDATE sys_employee SET emp_name='武雯曼', email='wuwenman@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100187; -- 张瑶瑾 → 武雯曼
UPDATE sys_user SET user_name='wuwenman', real_name='武雯曼', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100187; -- 张瑶瑾 → 武雯曼 / wuwenman
UPDATE sys_employee SET emp_name='杨梅月', email='yangmeiyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100188; -- 王英雅 → 杨梅月
UPDATE sys_user SET user_name='yangmeiyue', real_name='杨梅月', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100188; -- 王英雅 → 杨梅月 / yangmeiyue
UPDATE sys_employee SET emp_name='隋涵珊', email='suihanshan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100189; -- 刘红玥 → 隋涵珊
UPDATE sys_user SET user_name='suihanshan', real_name='隋涵珊', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100189; -- 刘红玥 → 隋涵珊 / suihanshan
UPDATE sys_employee SET emp_name='吴敏蕾', email='wuminlei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100190; -- 焦玲菲 → 吴敏蕾
UPDATE sys_user SET user_name='wuminlei', real_name='吴敏蕾', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100190; -- 焦玲菲 → 吴敏蕾 / wuminlei
UPDATE sys_employee SET emp_name='邵青艳', email='shaoqingyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100191; -- 赵蓉岑 → 邵青艳
UPDATE sys_user SET user_name='shaoqingyan', real_name='邵青艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100191; -- 赵蓉岑 → 邵青艳 / shaoqingyan
UPDATE sys_employee SET emp_name='侯然玥', email='houranyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100192; -- 马英玲 → 侯然玥
UPDATE sys_user SET user_name='houranyue', real_name='侯然玥', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100192; -- 马英玲 → 侯然玥 / houranyue
UPDATE sys_employee SET emp_name='董静婷', email='dongjingting@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100193; -- 蒋语华 → 董静婷
UPDATE sys_user SET user_name='dongjingting', real_name='董静婷', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100193; -- 蒋语华 → 董静婷 / dongjingting
UPDATE sys_employee SET emp_name='钟语涵', email='zhongyuhan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100194; -- 杨芳宁 → 钟语涵
UPDATE sys_user SET user_name='zhongyuhan', real_name='钟语涵', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100194; -- 杨芳宁 → 钟语涵 / zhongyuhan
UPDATE sys_employee SET emp_name='李媛艳', email='liyuanyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100195; -- 寇思娟 → 李媛艳
UPDATE sys_user SET user_name='liyuanyan', real_name='李媛艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100195; -- 寇思娟 → 李媛艳 / liyuanyan
UPDATE sys_employee SET emp_name='万悦舒', email='wanyueshu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100196; -- 吴秀雯 → 万悦舒
UPDATE sys_user SET user_name='wanyueshu', real_name='万悦舒', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100196; -- 吴秀雯 → 万悦舒 / wanyueshu
UPDATE sys_employee SET emp_name='梁琴然', email='liangqinran@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100197; -- 张娟曼 → 梁琴然
UPDATE sys_user SET user_name='liangqinran', real_name='梁琴然', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100197; -- 张娟曼 → 梁琴然 / liangqinran
UPDATE sys_employee SET emp_name='董英霞', email='dongyingxia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100198; -- 张丹婉 → 董英霞
UPDATE sys_user SET user_name='dongyingxia', real_name='董英霞', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100198; -- 张丹婉 → 董英霞 / dongyingxia
UPDATE sys_employee SET emp_name='李艺璐', email='liyilu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100199; -- 富颖娟 → 李艺璐
UPDATE sys_user SET user_name='liyilu', real_name='李艺璐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100199; -- 富颖娟 → 李艺璐 / liyilu
UPDATE sys_employee SET emp_name='韩琪艳', email='hanqiyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100200; -- 丛慧婉 → 韩琪艳
UPDATE sys_user SET user_name='hanqiyan', real_name='韩琪艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100200; -- 丛慧婉 → 韩琪艳 / hanqiyan
UPDATE sys_employee SET emp_name='冯珍芳', email='fengzhenfang@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100201; -- 朱岑舒 → 冯珍芳
UPDATE sys_user SET user_name='fengzhenfang', real_name='冯珍芳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100201; -- 朱岑舒 → 冯珍芳 / fengzhenfang
UPDATE sys_employee SET emp_name='管琳艳', email='guanlinyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100202; -- 王雅涵 → 管琳艳
UPDATE sys_user SET user_name='guanlinyan', real_name='管琳艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100202; -- 王雅涵 → 管琳艳 / guanlinyan
UPDATE sys_employee SET emp_name='江菲萍', email='jiangfeiping@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100203; -- 佟娴璐 → 江菲萍
UPDATE sys_user SET user_name='jiangfeiping', real_name='江菲萍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100203; -- 佟娴璐 → 江菲萍 / jiangfeiping
UPDATE sys_employee SET emp_name='段佳慧', email='duanjiahui@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100204; -- 余语桐 → 段佳慧
UPDATE sys_user SET user_name='duanjiahui', real_name='段佳慧', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100204; -- 余语桐 → 段佳慧 / duanjiahui
UPDATE sys_employee SET emp_name='周珊云', email='zhoushanyun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100205; -- 李蕾瑾 → 周珊云
UPDATE sys_user SET user_name='zhoushanyun', real_name='周珊云', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100205; -- 李蕾瑾 → 周珊云 / zhoushanyun
UPDATE sys_employee SET emp_name='高怡红', email='gaoyihong@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100206; -- 李红玥 → 高怡红
UPDATE sys_user SET user_name='gaoyihong', real_name='高怡红', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100206; -- 李红玥 → 高怡红 / gaoyihong
UPDATE sys_employee SET emp_name='杨洁璇', email='yangjiexuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100207; -- 毛薇燕 → 杨洁璇
UPDATE sys_user SET user_name='yangjiexuan', real_name='杨洁璇', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100207; -- 毛薇燕 → 杨洁璇 / yangjiexuan
UPDATE sys_employee SET emp_name='韩馨兰', email='hanxinlan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100208; -- 李云蕊 → 韩馨兰
UPDATE sys_user SET user_name='hanxinlan', real_name='韩馨兰', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100208; -- 李云蕊 → 韩馨兰 / hanxinlan
UPDATE sys_employee SET emp_name='陈月婷', email='chenyueting@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100209; -- 段嘉玥 → 陈月婷
UPDATE sys_user SET user_name='chenyueting', real_name='陈月婷', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100209; -- 段嘉玥 → 陈月婷 / chenyueting
UPDATE sys_employee SET emp_name='刘汐娴', email='liuxixian@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100210; -- 林艳菲 → 刘汐娴
UPDATE sys_user SET user_name='liuxixian', real_name='刘汐娴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100210; -- 林艳菲 → 刘汐娴 / liuxixian
UPDATE sys_employee SET emp_name='蒋舒然', email='jiangshuran@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100211; -- 秦晴梅 → 蒋舒然
UPDATE sys_user SET user_name='jiangshuran', real_name='蒋舒然', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100211; -- 秦晴梅 → 蒋舒然 / jiangshuran
UPDATE sys_employee SET emp_name='尤清娴', email='youqingxian@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100212; -- 袁静妍 → 尤清娴
UPDATE sys_user SET user_name='youqingxian', real_name='尤清娴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100212; -- 袁静妍 → 尤清娴 / youqingxian
UPDATE sys_employee SET emp_name='邓珂瑶', email='dengkeyao@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100213; -- 吴妍琴 → 邓珂瑶
UPDATE sys_user SET user_name='dengkeyao', real_name='邓珂瑶', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100213; -- 吴妍琴 → 邓珂瑶 / dengkeyao
UPDATE sys_employee SET emp_name='赵婉思', email='zhaowansi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100214; -- 李晴曼 → 赵婉思
UPDATE sys_user SET user_name='zhaowansi', real_name='赵婉思', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100214; -- 李晴曼 → 赵婉思 / zhaowansi
UPDATE sys_employee SET emp_name='赵曼梅', email='zhaomanmei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100215; -- 张梅涵 → 赵曼梅
UPDATE sys_user SET user_name='zhaomanmei', real_name='赵曼梅', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100215; -- 张梅涵 → 赵曼梅 / zhaomanmei
UPDATE sys_employee SET emp_name='全丽兰', email='quanlilan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100216; -- 兰玥洁 → 全丽兰
UPDATE sys_user SET user_name='quanlilan', real_name='全丽兰', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100216; -- 兰玥洁 → 全丽兰 / quanlilan
UPDATE sys_employee SET emp_name='何琴燕', email='heqinyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100217; -- 燕敏欣 → 何琴燕
UPDATE sys_user SET user_name='heqinyan', real_name='何琴燕', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100217; -- 燕敏欣 → 何琴燕 / heqinyan
UPDATE sys_employee SET emp_name='张宁春', email='zhangningchun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100218; -- 姜艳萍 → 张宁春
UPDATE sys_user SET user_name='zhangningchun', real_name='张宁春', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100218; -- 姜艳萍 → 张宁春 / zhangningchun
UPDATE sys_employee SET emp_name='夏欣丽', email='xiaxinli@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100219; -- 李蕾华 → 夏欣丽
UPDATE sys_user SET user_name='xiaxinli', real_name='夏欣丽', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100219; -- 李蕾华 → 夏欣丽 / xiaxinli
UPDATE sys_employee SET emp_name='张佳云', email='zhangjiayun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100220; -- 张婷怡 → 张佳云
UPDATE sys_user SET user_name='zhangjiayun', real_name='张佳云', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100220; -- 张婷怡 → 张佳云 / zhangjiayun
UPDATE sys_employee SET emp_name='程雯蓉', email='chengwenrong@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100221; -- 吕雪语 → 程雯蓉
UPDATE sys_user SET user_name='chengwenrong', real_name='程雯蓉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100221; -- 吕雪语 → 程雯蓉 / chengwenrong
UPDATE sys_employee SET emp_name='蒋璇霞', email='jiangxuanxia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100222; -- 李玥然 → 蒋璇霞
UPDATE sys_user SET user_name='jiangxuanxia', real_name='蒋璇霞', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100222; -- 李玥然 → 蒋璇霞 / jiangxuanxia
UPDATE sys_employee SET emp_name='蔡兰婷', email='cailanting@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100223; -- 张英雅 → 蔡兰婷
UPDATE sys_user SET user_name='cailanting', real_name='蔡兰婷', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100223; -- 张英雅 → 蔡兰婷 / cailanting
UPDATE sys_employee SET emp_name='石玥华', email='shiyuehua@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100224; -- 孙雯澜 → 石玥华
UPDATE sys_user SET user_name='shiyuehua', real_name='石玥华', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100224; -- 孙雯澜 → 石玥华 / shiyuehua
UPDATE sys_employee SET emp_name='冯莉思', email='fenglisi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100225; -- 鲁曼怡 → 冯莉思
UPDATE sys_user SET user_name='fenglisi', real_name='冯莉思', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100225; -- 鲁曼怡 → 冯莉思 / fenglisi
UPDATE sys_employee SET emp_name='赵沁璇', email='zhaoqinxuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100226; -- 支萍英 → 赵沁璇
UPDATE sys_user SET user_name='zhaoqinxuan', real_name='赵沁璇', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100226; -- 支萍英 → 赵沁璇 / zhaoqinxuan
UPDATE sys_employee SET emp_name='马珊涵', email='mashanhan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100227; -- 郝蕊思 → 马珊涵
UPDATE sys_user SET user_name='mashanhan', real_name='马珊涵', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100227; -- 郝蕊思 → 马珊涵 / mashanhan
UPDATE sys_employee SET emp_name='谌思青', email='chensiqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100228; -- 黄媛珂 → 谌思青
UPDATE sys_user SET user_name='chensiqing', real_name='谌思青', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100228; -- 黄媛珂 → 谌思青 / chensiqing
UPDATE sys_employee SET emp_name='王瑶雪', email='wangyaoxue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100229; -- 王娴兰 → 王瑶雪
UPDATE sys_user SET user_name='wangyaoxue', real_name='王瑶雪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100229; -- 王娴兰 → 王瑶雪 / wangyaoxue
UPDATE sys_employee SET emp_name='王澜语', email='wanglanyu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100230; -- 徐岑雅 → 王澜语
UPDATE sys_user SET user_name='wanglanyu', real_name='王澜语', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100230; -- 徐岑雅 → 王澜语 / wanglanyu
UPDATE sys_employee SET emp_name='李汐春', email='lixichun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100231; -- 刘沁媛 → 李汐春
UPDATE sys_user SET user_name='lixichun', real_name='李汐春', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100231; -- 刘沁媛 → 李汐春 / lixichun
UPDATE sys_employee SET emp_name='周然秀', email='zhouranxiu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100232; -- 刁雯璇 → 周然秀
UPDATE sys_user SET user_name='zhouranxiu', real_name='周然秀', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100232; -- 刁雯璇 → 周然秀 / zhouranxiu
UPDATE sys_employee SET emp_name='涂倩澜', email='tuqianlan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100233; -- 植汐瑶 → 涂倩澜
UPDATE sys_user SET user_name='tuqianlan', real_name='涂倩澜', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100233; -- 植汐瑶 → 涂倩澜 / tuqianlan
UPDATE sys_employee SET emp_name='谭珂怡', email='tankeyi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100234; -- 朱婷璇 → 谭珂怡
UPDATE sys_user SET user_name='tankeyi', real_name='谭珂怡', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100234; -- 朱婷璇 → 谭珂怡 / tankeyi
UPDATE sys_employee SET emp_name='崔静嘉', email='cuijingjia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100235; -- 任芳云 → 崔静嘉
UPDATE sys_user SET user_name='cuijingjia', real_name='崔静嘉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100235; -- 任芳云 → 崔静嘉 / cuijingjia
UPDATE sys_employee SET emp_name='韦颖娴', email='weiyingxian@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100236; -- 王霞璇 → 韦颖娴
UPDATE sys_user SET user_name='weiyingxian', real_name='韦颖娴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100236; -- 王霞璇 → 韦颖娴 / weiyingxian
UPDATE sys_employee SET emp_name='叶蕊怡', email='yeruiyi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100237; -- 李佳桐 → 叶蕊怡
UPDATE sys_user SET user_name='yeruiyi', real_name='叶蕊怡', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100237; -- 李佳桐 → 叶蕊怡 / yeruiyi
UPDATE sys_employee SET emp_name='史春丹', email='shichundan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100238; -- 武岑倩 → 史春丹
UPDATE sys_user SET user_name='shichundan', real_name='史春丹', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100238; -- 武岑倩 → 史春丹 / shichundan
UPDATE sys_employee SET emp_name='赵佳馨', email='zhaojiaxin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100239; -- 卓洁语 → 赵佳馨
UPDATE sys_user SET user_name='zhaojiaxin', real_name='赵佳馨', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100239; -- 卓洁语 → 赵佳馨 / zhaojiaxin
UPDATE sys_employee SET emp_name='邱琳琴', email='qiulinqin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100240; -- 刘瑾珊 → 邱琳琴
UPDATE sys_user SET user_name='qiulinqin', real_name='邱琳琴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100240; -- 刘瑾珊 → 邱琳琴 / qiulinqin
UPDATE sys_employee SET emp_name='吴芳媛', email='wufangyuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100241; -- 李雪倩 → 吴芳媛
UPDATE sys_user SET user_name='wufangyuan', real_name='吴芳媛', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100241; -- 李雪倩 → 吴芳媛 / wufangyuan
UPDATE sys_employee SET emp_name='石涵嘉', email='shihanjia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100242; -- 杨汐蕾 → 石涵嘉
UPDATE sys_user SET user_name='shihanjia', real_name='石涵嘉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100242; -- 杨汐蕾 → 石涵嘉 / shihanjia
UPDATE sys_employee SET emp_name='钟英馨', email='zhongyingxin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100243; -- 解珊燕 → 钟英馨
UPDATE sys_user SET user_name='zhongyingxin', real_name='钟英馨', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100243; -- 解珊燕 → 钟英馨 / zhongyingxin
UPDATE sys_employee SET emp_name='王媛敏', email='wangyuanmin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100244; -- 史珂燕 → 王媛敏
UPDATE sys_user SET user_name='wangyuanmin', real_name='王媛敏', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100244; -- 史珂燕 → 王媛敏 / wangyuanmin
UPDATE sys_employee SET emp_name='李蕾然', email='lileiran@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100245; -- 修蕊兰 → 李蕾然
UPDATE sys_user SET user_name='lileiran', real_name='李蕾然', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100245; -- 修蕊兰 → 李蕾然 / lileiran
UPDATE sys_employee SET emp_name='王洁思', email='wangjiesi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100246; -- 丁琪婉 → 王洁思
UPDATE sys_user SET user_name='wangjiesi', real_name='王洁思', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100246; -- 丁琪婉 → 王洁思 / wangjiesi
UPDATE sys_employee SET emp_name='易娴然', email='yixianran@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100247; -- 陈丽清 → 易娴然
UPDATE sys_user SET user_name='yixianran', real_name='易娴然', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100247; -- 陈丽清 → 易娴然 / yixianran
UPDATE sys_employee SET emp_name='韦嘉静', email='weijiajing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100248; -- 王然馨 → 韦嘉静
UPDATE sys_user SET user_name='weijiajing', real_name='韦嘉静', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100248; -- 王然馨 → 韦嘉静 / weijiajing
UPDATE sys_employee SET emp_name='陶然琴', email='taoranqin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100249; -- 李璐颖 → 陶然琴
UPDATE sys_user SET user_name='taoranqin', real_name='陶然琴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100249; -- 李璐颖 → 陶然琴 / taoranqin
UPDATE sys_employee SET emp_name='王艺怡', email='wangyiyi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100250; -- 石春青 → 王艺怡
UPDATE sys_user SET user_name='wangyiyi', real_name='王艺怡', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100250; -- 石春青 → 王艺怡 / wangyiyi
UPDATE sys_employee SET emp_name='孙蕾晴', email='sunleiqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100251; -- 黄琴玥 → 孙蕾晴
UPDATE sys_user SET user_name='sunleiqing', real_name='孙蕾晴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100251; -- 黄琴玥 → 孙蕾晴 / sunleiqing
UPDATE sys_employee SET emp_name='高春思', email='gaochunsi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100252; -- 李萍莉 → 高春思
UPDATE sys_user SET user_name='gaochunsi', real_name='高春思', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100252; -- 李萍莉 → 高春思 / gaochunsi
UPDATE sys_employee SET emp_name='朱雅然', email='zhuyaran@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100253; -- 韩雪婉 → 朱雅然
UPDATE sys_user SET user_name='zhuyaran', real_name='朱雅然', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100253; -- 韩雪婉 → 朱雅然 / zhuyaran
UPDATE sys_employee SET emp_name='栾清佳', email='luanqingjia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100254; -- 盘婉琴 → 栾清佳
UPDATE sys_user SET user_name='luanqingjia', real_name='栾清佳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100254; -- 盘婉琴 → 栾清佳 / luanqingjia
UPDATE sys_employee SET emp_name='李瑶敏', email='liyaomin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100255; -- 毛雪艺 → 李瑶敏
UPDATE sys_user SET user_name='liyaomin', real_name='李瑶敏', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100255; -- 毛雪艺 → 李瑶敏 / liyaomin
UPDATE sys_employee SET emp_name='张薇敏', email='zhangweimin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100256; -- 宿蕊晴 → 张薇敏
UPDATE sys_user SET user_name='zhangweimin', real_name='张薇敏', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100256; -- 宿蕊晴 → 张薇敏 / zhangweimin
UPDATE sys_employee SET emp_name='闵燕秀', email='minyanxiu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100257; -- 张晴雯 → 闵燕秀
UPDATE sys_user SET user_name='minyanxiu', real_name='闵燕秀', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100257; -- 张晴雯 → 闵燕秀 / minyanxiu
UPDATE sys_employee SET emp_name='程莉雯', email='chengliwen@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100258; -- 王琪倩 → 程莉雯
UPDATE sys_user SET user_name='chengliwen', real_name='程莉雯', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100258; -- 王琪倩 → 程莉雯 / chengliwen
UPDATE sys_employee SET emp_name='卢倩春', email='luqianchun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100259; -- 黄娴雯 → 卢倩春
UPDATE sys_user SET user_name='luqianchun', real_name='卢倩春', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100259; -- 黄娴雯 → 卢倩春 / luqianchun
UPDATE sys_employee SET emp_name='薛佳悦', email='xuejiayue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100260; -- 林语洁 → 薛佳悦
UPDATE sys_user SET user_name='xuejiayue', real_name='薛佳悦', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100260; -- 林语洁 → 薛佳悦 / xuejiayue
UPDATE sys_employee SET emp_name='赵蕊珂', email='zhaoruike@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100261; -- 干澜岑 → 赵蕊珂
UPDATE sys_user SET user_name='zhaoruike', real_name='赵蕊珂', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100261; -- 干澜岑 → 赵蕊珂 / zhaoruike
UPDATE sys_employee SET emp_name='黄静琳', email='huangjinglin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100262; -- 赵汐洁 → 黄静琳
UPDATE sys_user SET user_name='huangjinglin', real_name='黄静琳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100262; -- 赵汐洁 → 黄静琳 / huangjinglin
UPDATE sys_employee SET emp_name='储蕾菲', email='chuleifei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100263; -- 李媛语 → 储蕾菲
UPDATE sys_user SET user_name='chuleifei', real_name='储蕾菲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100263; -- 李媛语 → 储蕾菲 / chuleifei
UPDATE sys_employee SET emp_name='何秀萍', email='hexiuping@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100264; -- 何语嘉 → 何秀萍
UPDATE sys_user SET user_name='hexiuping', real_name='何秀萍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100264; -- 何语嘉 → 何秀萍 / hexiuping
UPDATE sys_employee SET emp_name='梁晴欣', email='liangqingxin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100265; -- 孙清媛 → 梁晴欣
UPDATE sys_user SET user_name='liangqingxin', real_name='梁晴欣', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100265; -- 孙清媛 → 梁晴欣 / liangqingxin
UPDATE sys_employee SET emp_name='马瑾娴', email='majinxian@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100266; -- 宗雅云 → 马瑾娴
UPDATE sys_user SET user_name='majinxian', real_name='马瑾娴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100266; -- 宗雅云 → 马瑾娴 / majinxian
UPDATE sys_employee SET emp_name='王琴琪', email='wangqinqi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100267; -- 胡萍澜 → 王琴琪
UPDATE sys_user SET user_name='wangqinqi', real_name='王琴琪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100267; -- 胡萍澜 → 王琴琪 / wangqinqi
UPDATE sys_employee SET emp_name='钱瑶璐', email='qianyaolu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100268; -- 武娟馨 → 钱瑶璐
UPDATE sys_user SET user_name='qianyaolu', real_name='钱瑶璐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100268; -- 武娟馨 → 钱瑶璐 / qianyaolu
UPDATE sys_employee SET emp_name='姜萍燕', email='jiangpingyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100269; -- 刘秀月 → 姜萍燕
UPDATE sys_user SET user_name='jiangpingyan', real_name='姜萍燕', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100269; -- 刘秀月 → 姜萍燕 / jiangpingyan
UPDATE sys_employee SET emp_name='万雅艺', email='wanyayi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100270; -- 苏颖然 → 万雅艺
UPDATE sys_user SET user_name='wanyayi', real_name='万雅艺', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100270; -- 苏颖然 → 万雅艺 / wanyayi
UPDATE sys_employee SET emp_name='陈蕾欣', email='chenleixin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100271; -- 张萍澜 → 陈蕾欣
UPDATE sys_user SET user_name='chenleixin', real_name='陈蕾欣', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100271; -- 张萍澜 → 陈蕾欣 / chenleixin
UPDATE sys_employee SET emp_name='原丽丹', email='yuanlidan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100272; -- 吉静清 → 原丽丹
UPDATE sys_user SET user_name='yuanlidan', real_name='原丽丹', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100272; -- 吉静清 → 原丽丹 / yuanlidan
UPDATE sys_employee SET emp_name='周桐琪', email='zhoutongqi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100273; -- 仲语珍 → 周桐琪
UPDATE sys_user SET user_name='zhoutongqi', real_name='周桐琪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100273; -- 仲语珍 → 周桐琪 / zhoutongqi
UPDATE sys_employee SET emp_name='陈曼兰', email='chenmanlan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100274; -- 徐嘉云 → 陈曼兰
UPDATE sys_user SET user_name='chenmanlan', real_name='陈曼兰', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100274; -- 徐嘉云 → 陈曼兰 / chenmanlan
UPDATE sys_employee SET emp_name='李珍怡', email='lizhenyi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100275; -- 潘雅汐 → 李珍怡
UPDATE sys_user SET user_name='lizhenyi', real_name='李珍怡', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100275; -- 潘雅汐 → 李珍怡 / lizhenyi
UPDATE sys_employee SET emp_name='廖春婷', email='liaochunting@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100276; -- 裴璐汐 → 廖春婷
UPDATE sys_user SET user_name='liaochunting', real_name='廖春婷', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100276; -- 裴璐汐 → 廖春婷 / liaochunting
UPDATE sys_employee SET emp_name='伍澜秀', email='wulanxiu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100277; -- 张云静 → 伍澜秀
UPDATE sys_user SET user_name='wulanxiu', real_name='伍澜秀', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100277; -- 张云静 → 伍澜秀 / wulanxiu
UPDATE sys_employee SET emp_name='余静汐', email='yujingxi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100278; -- 张蕊菲 → 余静汐
UPDATE sys_user SET user_name='yujingxi', real_name='余静汐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100278; -- 张蕊菲 → 余静汐 / yujingxi
UPDATE sys_employee SET emp_name='冯燕艳', email='fengyanyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100279; -- 周瑶蕊 → 冯燕艳
UPDATE sys_user SET user_name='fengyanyan', real_name='冯燕艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100279; -- 周瑶蕊 → 冯燕艳 / fengyanyan
UPDATE sys_employee SET emp_name='杨沁兰', email='yangqinlan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100280; -- 董涵婉 → 杨沁兰
UPDATE sys_user SET user_name='yangqinlan', real_name='杨沁兰', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100280; -- 董涵婉 → 杨沁兰 / yangqinlan
UPDATE sys_employee SET emp_name='彭青珊', email='pengqingshan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100281; -- 陈澜蕊 → 彭青珊
UPDATE sys_user SET user_name='pengqingshan', real_name='彭青珊', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100281; -- 陈澜蕊 → 彭青珊 / pengqingshan
UPDATE sys_employee SET emp_name='付青馨', email='fuqingxin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100282; -- 古华云 → 付青馨
UPDATE sys_user SET user_name='fuqingxin', real_name='付青馨', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100282; -- 古华云 → 付青馨 / fuqingxin
UPDATE sys_employee SET emp_name='肖娟璐', email='xiaojuanlu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100283; -- 杨玲雯 → 肖娟璐
UPDATE sys_user SET user_name='xiaojuanlu', real_name='肖娟璐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100283; -- 杨玲雯 → 肖娟璐 / xiaojuanlu
UPDATE sys_employee SET emp_name='史琪语', email='shiqiyu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100284; -- 卢莉青 → 史琪语
UPDATE sys_user SET user_name='shiqiyu', real_name='史琪语', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100284; -- 卢莉青 → 史琪语 / shiqiyu
UPDATE sys_employee SET emp_name='庞瑾汐', email='pangjinxi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100285; -- 杜曼兰 → 庞瑾汐
UPDATE sys_user SET user_name='pangjinxi', real_name='庞瑾汐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100285; -- 杜曼兰 → 庞瑾汐 / pangjinxi
UPDATE sys_employee SET emp_name='曹雯艳', email='caowenyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100286; -- 匡玥雅 → 曹雯艳
UPDATE sys_user SET user_name='caowenyan', real_name='曹雯艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100286; -- 匡玥雅 → 曹雯艳 / caowenyan
UPDATE sys_employee SET emp_name='陈颖英', email='chenyingying@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100287; -- 连梅悦 → 陈颖英
UPDATE sys_user SET user_name='chenyingying', real_name='陈颖英', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100287; -- 连梅悦 → 陈颖英 / chenyingying
UPDATE sys_employee SET emp_name='任嘉菲', email='renjiafei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100288; -- 陈琪媛 → 任嘉菲
UPDATE sys_user SET user_name='renjiafei', real_name='任嘉菲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100288; -- 陈琪媛 → 任嘉菲 / renjiafei
UPDATE sys_employee SET emp_name='杜玲佳', email='dulingjia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100289; -- 郭青澜 → 杜玲佳
UPDATE sys_user SET user_name='dulingjia', real_name='杜玲佳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100289; -- 郭青澜 → 杜玲佳 / dulingjia
UPDATE sys_employee SET emp_name='杜红璇', email='duhongxuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100290; -- 徐佳蓉 → 杜红璇
UPDATE sys_user SET user_name='duhongxuan', real_name='杜红璇', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100290; -- 徐佳蓉 → 杜红璇 / duhongxuan
UPDATE sys_employee SET emp_name='姜舒英', email='jiangshuying@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100291; -- 云瑶琳 → 姜舒英
UPDATE sys_user SET user_name='jiangshuying', real_name='姜舒英', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100291; -- 云瑶琳 → 姜舒英 / jiangshuying
UPDATE sys_employee SET emp_name='曹璇清', email='caoxuanqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100292; -- 贾颖琪 → 曹璇清
UPDATE sys_user SET user_name='caoxuanqing', real_name='曹璇清', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100292; -- 贾颖琪 → 曹璇清 / caoxuanqing
UPDATE sys_employee SET emp_name='吴颖璐', email='wuyinglu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100293; -- 曾慧娟 → 吴颖璐
UPDATE sys_user SET user_name='wuyinglu', real_name='吴颖璐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100293; -- 曾慧娟 → 吴颖璐 / wuyinglu
UPDATE sys_employee SET emp_name='朱慧珍', email='zhuhuizhen@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100294; -- 刘琳语 → 朱慧珍
UPDATE sys_user SET user_name='zhuhuizhen', real_name='朱慧珍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100294; -- 刘琳语 → 朱慧珍 / zhuhuizhen
UPDATE sys_employee SET emp_name='查媛珂', email='zhayuanke@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100295; -- 严悦丹 → 查媛珂
UPDATE sys_user SET user_name='zhayuanke', real_name='查媛珂', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100295; -- 严悦丹 → 查媛珂 / zhayuanke
UPDATE sys_employee SET emp_name='曾璇燕', email='zengxuanyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100296; -- 慕悦丽 → 曾璇燕
UPDATE sys_user SET user_name='zengxuanyan', real_name='曾璇燕', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100296; -- 慕悦丽 → 曾璇燕 / zengxuanyan
UPDATE sys_employee SET emp_name='张桐珊', email='zhangtongshan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100297; -- 何馨梅 → 张桐珊
UPDATE sys_user SET user_name='zhangtongshan', real_name='张桐珊', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100297; -- 何馨梅 → 张桐珊 / zhangtongshan
UPDATE sys_employee SET emp_name='孙春娴', email='sunchunxian@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100298; -- 蔡芳汐 → 孙春娴
UPDATE sys_user SET user_name='sunchunxian', real_name='孙春娴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100298; -- 蔡芳汐 → 孙春娴 / sunchunxian
UPDATE sys_employee SET emp_name='许娟珊', email='xujuanshan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100299; -- 周佳清 → 许娟珊
UPDATE sys_user SET user_name='xujuanshan', real_name='许娟珊', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100299; -- 周佳清 → 许娟珊 / xujuanshan
UPDATE sys_employee SET emp_name='李娴莉', email='lixianli@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100300; -- 勾沁倩 → 李娴莉
UPDATE sys_user SET user_name='lixianli', real_name='李娴莉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100300; -- 勾沁倩 → 李娴莉 / lixianli
UPDATE sys_employee SET emp_name='林嘉然', email='linjiaran@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100301; -- 冀嘉莉 → 林嘉然
UPDATE sys_user SET user_name='linjiaran', real_name='林嘉然', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100301; -- 冀嘉莉 → 林嘉然 / linjiaran
UPDATE sys_employee SET emp_name='师然晴', email='shiranqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100302; -- 龙月娴 → 师然晴
UPDATE sys_user SET user_name='shiranqing', real_name='师然晴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100302; -- 龙月娴 → 师然晴 / shiranqing
UPDATE sys_employee SET emp_name='奚霞琴', email='xixiaqin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100303; -- 鞠慧红 → 奚霞琴
UPDATE sys_user SET user_name='xixiaqin', real_name='奚霞琴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100303; -- 鞠慧红 → 奚霞琴 / xixiaqin
UPDATE sys_employee SET emp_name='刘妍清', email='liuyanqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100304; -- 姜清秀 → 刘妍清
UPDATE sys_user SET user_name='liuyanqing', real_name='刘妍清', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100304; -- 姜清秀 → 刘妍清 / liuyanqing
UPDATE sys_employee SET emp_name='李清宁', email='liqingning@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100305; -- 马丹桐 → 李清宁
UPDATE sys_user SET user_name='liqingning', real_name='李清宁', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100305; -- 马丹桐 → 李清宁 / liqingning
UPDATE sys_employee SET emp_name='王怡澜', email='wangyilan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100306; -- 吴馨怡 → 王怡澜
UPDATE sys_user SET user_name='wangyilan', real_name='王怡澜', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100306; -- 吴馨怡 → 王怡澜 / wangyilan
UPDATE sys_employee SET emp_name='陈雅珍', email='chenyazhen@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100307; -- 肖洁思 → 陈雅珍
UPDATE sys_user SET user_name='chenyazhen', real_name='陈雅珍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100307; -- 肖洁思 → 陈雅珍 / chenyazhen
UPDATE sys_employee SET emp_name='谢云莉', email='xieyunli@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100308; -- 吴婷丹 → 谢云莉
UPDATE sys_user SET user_name='xieyunli', real_name='谢云莉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100308; -- 吴婷丹 → 谢云莉 / xieyunli
UPDATE sys_employee SET emp_name='金梅萍', email='jinmeiping@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100309; -- 周澜丹 → 金梅萍
UPDATE sys_user SET user_name='jinmeiping', real_name='金梅萍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100309; -- 周澜丹 → 金梅萍 / jinmeiping
UPDATE sys_employee SET emp_name='段桐然', email='duantongran@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100310; -- 戴佳静 → 段桐然
UPDATE sys_user SET user_name='duantongran', real_name='段桐然', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100310; -- 戴佳静 → 段桐然 / duantongran
UPDATE sys_employee SET emp_name='袁云婉', email='yuanyunwan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100311; -- 刘玥娴 → 袁云婉
UPDATE sys_user SET user_name='yuanyunwan', real_name='袁云婉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100311; -- 刘玥娴 → 袁云婉 / yuanyunwan
UPDATE sys_employee SET emp_name='谢琪媛', email='xieqiyuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100312; -- 赵欣霞 → 谢琪媛
UPDATE sys_user SET user_name='xieqiyuan', real_name='谢琪媛', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100312; -- 赵欣霞 → 谢琪媛 / xieqiyuan
UPDATE sys_employee SET emp_name='路丹月', email='ludanyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100313; -- 廖婉丹 → 路丹月
UPDATE sys_user SET user_name='ludanyue', real_name='路丹月', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100313; -- 廖婉丹 → 路丹月 / ludanyue
UPDATE sys_employee SET emp_name='黄妍云', email='huangyanyun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100314; -- 刘琴悦 → 黄妍云
UPDATE sys_user SET user_name='huangyanyun', real_name='黄妍云', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100314; -- 刘琴悦 → 黄妍云 / huangyanyun
UPDATE sys_employee SET emp_name='南宫琪丽', email='nangongqili@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100315; -- 刘桐蓉 → 南宫琪丽
UPDATE sys_user SET user_name='nangongqili', real_name='南宫琪丽', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100315; -- 刘桐蓉 → 南宫琪丽 / nangongqili
UPDATE sys_employee SET emp_name='吴婉蓉', email='wuwanrong@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100316; -- 于秀媛 → 吴婉蓉
UPDATE sys_user SET user_name='wuwanrong', real_name='吴婉蓉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100316; -- 于秀媛 → 吴婉蓉 / wuwanrong
UPDATE sys_employee SET emp_name='沈汐嘉', email='shenxijia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100317; -- 仇艳菲 → 沈汐嘉
UPDATE sys_user SET user_name='shenxijia', real_name='沈汐嘉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100317; -- 仇艳菲 → 沈汐嘉 / shenxijia
UPDATE sys_employee SET emp_name='张秀嘉', email='zhangxiujia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100318; -- 欧阳雪琪 → 张秀嘉
UPDATE sys_user SET user_name='zhangxiujia', real_name='张秀嘉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100318; -- 欧阳雪琪 → 张秀嘉 / zhangxiujia
UPDATE sys_employee SET emp_name='杨莉琳', email='yanglilin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100319; -- 程佳珂 → 杨莉琳
UPDATE sys_user SET user_name='yanglilin', real_name='杨莉琳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100319; -- 程佳珂 → 杨莉琳 / yanglilin
UPDATE sys_employee SET emp_name='孟思莉', email='mengsili@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100320; -- 李薇岑 → 孟思莉
UPDATE sys_user SET user_name='mengsili', real_name='孟思莉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100320; -- 李薇岑 → 孟思莉 / mengsili
UPDATE sys_employee SET emp_name='袁瑾菲', email='yuanjinfei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100321; -- 贺婷慧 → 袁瑾菲
UPDATE sys_user SET user_name='yuanjinfei', real_name='袁瑾菲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100321; -- 贺婷慧 → 袁瑾菲 / yuanjinfei
UPDATE sys_employee SET emp_name='杨晴颖', email='yangqingying@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100322; -- 汪宁莉 → 杨晴颖
UPDATE sys_user SET user_name='yangqingying', real_name='杨晴颖', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100322; -- 汪宁莉 → 杨晴颖 / yangqingying
UPDATE sys_employee SET emp_name='曹萍雯', email='caopingwen@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100323; -- 王桐宁 → 曹萍雯
UPDATE sys_user SET user_name='caopingwen', real_name='曹萍雯', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100323; -- 王桐宁 → 曹萍雯 / caopingwen
UPDATE sys_employee SET emp_name='叶佳霞', email='yejiaxia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100324; -- 束艺桐 → 叶佳霞
UPDATE sys_user SET user_name='yejiaxia', real_name='叶佳霞', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100324; -- 束艺桐 → 叶佳霞 / yejiaxia
UPDATE sys_employee SET emp_name='徐雅涵', email='xuyahan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100325; -- 莫宁璇 → 徐雅涵
UPDATE sys_user SET user_name='xuyahan', real_name='徐雅涵', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100325; -- 莫宁璇 → 徐雅涵 / xuyahan
UPDATE sys_employee SET emp_name='蔡瑾玲', email='caijinling@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100326; -- 臧莉琳 → 蔡瑾玲
UPDATE sys_user SET user_name='caijinling', real_name='蔡瑾玲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100326; -- 臧莉琳 → 蔡瑾玲 / caijinling
UPDATE sys_employee SET emp_name='陈宁艺', email='chenningyi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100327; -- 杨珂悦 → 陈宁艺
UPDATE sys_user SET user_name='chenningyi', real_name='陈宁艺', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100327; -- 杨珂悦 → 陈宁艺 / chenningyi
UPDATE sys_employee SET emp_name='陆珂晴', email='lukeqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100328; -- 陈珍蕊 → 陆珂晴
UPDATE sys_user SET user_name='lukeqing', real_name='陆珂晴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100328; -- 陈珍蕊 → 陆珂晴 / lukeqing
UPDATE sys_employee SET emp_name='郭怡春', email='guoyichun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100329; -- 郭珂玥 → 郭怡春
UPDATE sys_user SET user_name='guoyichun', real_name='郭怡春', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100329; -- 郭珂玥 → 郭怡春 / guoyichun
UPDATE sys_employee SET emp_name='邵华汐', email='shaohuaxi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100330; -- 揭霞倩 → 邵华汐
UPDATE sys_user SET user_name='shaohuaxi', real_name='邵华汐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100330; -- 揭霞倩 → 邵华汐 / shaohuaxi
UPDATE sys_employee SET emp_name='王红嘉', email='wanghongjia@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100331; -- 葛云敏 → 王红嘉
UPDATE sys_user SET user_name='wanghongjia', real_name='王红嘉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100331; -- 葛云敏 → 王红嘉 / wanghongjia
UPDATE sys_employee SET emp_name='李慧媛', email='lihuiyuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100332; -- 饶萍雯 → 李慧媛
UPDATE sys_user SET user_name='lihuiyuan', real_name='李慧媛', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100332; -- 饶萍雯 → 李慧媛 / lihuiyuan
UPDATE sys_employee SET emp_name='张雯娟', email='zhangwenjuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100333; -- 范晴慧 → 张雯娟
UPDATE sys_user SET user_name='zhangwenjuan', real_name='张雯娟', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100333; -- 范晴慧 → 张雯娟 / zhangwenjuan
UPDATE sys_employee SET emp_name='钟云英', email='zhongyunying@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100334; -- 高雅丹 → 钟云英
UPDATE sys_user SET user_name='zhongyunying', real_name='钟云英', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100334; -- 高雅丹 → 钟云英 / zhongyunying
UPDATE sys_employee SET emp_name='耿清璇', email='gengqingxuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100335; -- 田红佳 → 耿清璇
UPDATE sys_user SET user_name='gengqingxuan', real_name='耿清璇', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100335; -- 田红佳 → 耿清璇 / gengqingxuan
UPDATE sys_employee SET emp_name='孟雅雪', email='mengyaxue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100336; -- 王春瑾 → 孟雅雪
UPDATE sys_user SET user_name='mengyaxue', real_name='孟雅雪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100336; -- 王春瑾 → 孟雅雪 / mengyaxue
UPDATE sys_employee SET emp_name='王玥青', email='wangyueqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100337; -- 张璇倩 → 王玥青
UPDATE sys_user SET user_name='wangyueqing', real_name='王玥青', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100337; -- 张璇倩 → 王玥青 / wangyueqing
UPDATE sys_employee SET emp_name='符妍英', email='fuyanying@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100338; -- 王娴芳 → 符妍英
UPDATE sys_user SET user_name='fuyanying', real_name='符妍英', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100338; -- 王娴芳 → 符妍英 / fuyanying
UPDATE sys_employee SET emp_name='孙春敏', email='sunchunmin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100339; -- 张婉珍 → 孙春敏
UPDATE sys_user SET user_name='sunchunmin', real_name='孙春敏', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100339; -- 张婉珍 → 孙春敏 / sunchunmin
UPDATE sys_employee SET emp_name='胡清云', email='huqingyun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100340; -- 刘兰璐 → 胡清云
UPDATE sys_user SET user_name='huqingyun', real_name='胡清云', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100340; -- 刘兰璐 → 胡清云 / huqingyun
UPDATE sys_employee SET emp_name='赵曼璇', email='zhaomanxuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100341; -- 郝艳澜 → 赵曼璇
UPDATE sys_user SET user_name='zhaomanxuan', real_name='赵曼璇', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100341; -- 郝艳澜 → 赵曼璇 / zhaomanxuan
UPDATE sys_employee SET emp_name='卢珂静', email='lukejing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100342; -- 东方蓉雪 → 卢珂静
UPDATE sys_user SET user_name='lukejing', real_name='卢珂静', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100342; -- 东方蓉雪 → 卢珂静 / lukejing
UPDATE sys_employee SET emp_name='苏艳春', email='suyanchun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100343; -- 孙清妍 → 苏艳春
UPDATE sys_user SET user_name='suyanchun', real_name='苏艳春', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100343; -- 孙清妍 → 苏艳春 / suyanchun
UPDATE sys_employee SET emp_name='赵媛婷', email='zhaoyuanting@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100344; -- 赵雅沁 → 赵媛婷
UPDATE sys_user SET user_name='zhaoyuanting', real_name='赵媛婷', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100344; -- 赵雅沁 → 赵媛婷 / zhaoyuanting
UPDATE sys_employee SET emp_name='张晴玥', email='zhangqingyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100345; -- 姚欣岑 → 张晴玥
UPDATE sys_user SET user_name='zhangqingyue', real_name='张晴玥', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100345; -- 姚欣岑 → 张晴玥 / zhangqingyue
UPDATE sys_employee SET emp_name='黄琴敏', email='huangqinmin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100346; -- 孙丽琳 → 黄琴敏
UPDATE sys_user SET user_name='huangqinmin', real_name='黄琴敏', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100346; -- 孙丽琳 → 黄琴敏 / huangqinmin
UPDATE sys_employee SET emp_name='邢媛薇', email='xingyuanwei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100347; -- 张雯燕 → 邢媛薇
UPDATE sys_user SET user_name='xingyuanwei', real_name='邢媛薇', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100347; -- 张雯燕 → 邢媛薇 / xingyuanwei
UPDATE sys_employee SET emp_name='袁娟芳', email='yuanjuanfang@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100348; -- 郭清馨 → 袁娟芳
UPDATE sys_user SET user_name='yuanjuanfang', real_name='袁娟芳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100348; -- 郭清馨 → 袁娟芳 / yuanjuanfang
UPDATE sys_employee SET emp_name='韦涵珊', email='weihanshan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100349; -- 隆琳敏 → 韦涵珊
UPDATE sys_user SET user_name='weihanshan', real_name='韦涵珊', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100349; -- 隆琳敏 → 韦涵珊 / weihanshan
UPDATE sys_employee SET emp_name='袁雪曼', email='yuanxueman@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100350; -- 羊珂妍 → 袁雪曼
UPDATE sys_user SET user_name='yuanxueman', real_name='袁雪曼', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100350; -- 羊珂妍 → 袁雪曼 / yuanxueman
UPDATE sys_employee SET emp_name='陈玲青', email='chenlingqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100351; -- 张怡婉 → 陈玲青
UPDATE sys_user SET user_name='chenlingqing', real_name='陈玲青', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100351; -- 张怡婉 → 陈玲青 / chenlingqing
UPDATE sys_employee SET emp_name='郑云然', email='zhengyunran@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100352; -- 张蕾燕 → 郑云然
UPDATE sys_user SET user_name='zhengyunran', real_name='郑云然', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100352; -- 张蕾燕 → 郑云然 / zhengyunran
UPDATE sys_employee SET emp_name='张玥雪', email='zhangyuexue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100353; -- 初珂珍 → 张玥雪
UPDATE sys_user SET user_name='zhangyuexue', real_name='张玥雪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100353; -- 初珂珍 → 张玥雪 / zhangyuexue
UPDATE sys_employee SET emp_name='邱洁然', email='qiujieran@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100354; -- 赵娟琴 → 邱洁然
UPDATE sys_user SET user_name='qiujieran', real_name='邱洁然', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100354; -- 赵娟琴 → 邱洁然 / qiujieran
UPDATE sys_employee SET emp_name='周萍清', email='zhoupingqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100355; -- 李静馨 → 周萍清
UPDATE sys_user SET user_name='zhoupingqing', real_name='周萍清', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100355; -- 李静馨 → 周萍清 / zhoupingqing
UPDATE sys_employee SET emp_name='景婷琪', email='jingtingqi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100356; -- 赵馨琳 → 景婷琪
UPDATE sys_user SET user_name='jingtingqi', real_name='景婷琪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100356; -- 赵馨琳 → 景婷琪 / jingtingqi
UPDATE sys_employee SET emp_name='曾玲清', email='zenglingqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100357; -- 黄秀颖 → 曾玲清
UPDATE sys_user SET user_name='zenglingqing', real_name='曾玲清', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100357; -- 黄秀颖 → 曾玲清 / zenglingqing
UPDATE sys_employee SET emp_name='袁芳澜', email='yuanfanglan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100358; -- 徐晴欣 → 袁芳澜
UPDATE sys_user SET user_name='yuanfanglan', real_name='袁芳澜', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100358; -- 徐晴欣 → 袁芳澜 / yuanfanglan
UPDATE sys_employee SET emp_name='樊敏珍', email='fanminzhen@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100359; -- 麦红琴 → 樊敏珍
UPDATE sys_user SET user_name='fanminzhen', real_name='樊敏珍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100359; -- 麦红琴 → 樊敏珍 / fanminzhen
UPDATE sys_employee SET emp_name='成珍萍', email='chengzhenping@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100360; -- 方燕佳 → 成珍萍
UPDATE sys_user SET user_name='chengzhenping', real_name='成珍萍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100360; -- 方燕佳 → 成珍萍 / chengzhenping
UPDATE sys_employee SET emp_name='闻蕊悦', email='wenruiyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100361; -- 孙琳兰 → 闻蕊悦
UPDATE sys_user SET user_name='wenruiyue', real_name='闻蕊悦', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100361; -- 孙琳兰 → 闻蕊悦 / wenruiyue
UPDATE sys_employee SET emp_name='杨清玥', email='yangqingyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100362; -- 戚雯芳 → 杨清玥
UPDATE sys_user SET user_name='yangqingyue', real_name='杨清玥', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100362; -- 戚雯芳 → 杨清玥 / yangqingyue
UPDATE sys_employee SET emp_name='杨蕊欣', email='yangruixin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100363; -- 庄汐艳 → 杨蕊欣
UPDATE sys_user SET user_name='yangruixin', real_name='杨蕊欣', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100363; -- 庄汐艳 → 杨蕊欣 / yangruixin
UPDATE sys_employee SET emp_name='巫梅雅', email='wumeiya@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100364; -- 彭菲萍 → 巫梅雅
UPDATE sys_user SET user_name='wumeiya', real_name='巫梅雅', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100364; -- 彭菲萍 → 巫梅雅 / wumeiya
UPDATE sys_employee SET emp_name='楼蕾菲', email='louleifei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100365; -- 赵婷娟 → 楼蕾菲
UPDATE sys_user SET user_name='louleifei', real_name='楼蕾菲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100365; -- 赵婷娟 → 楼蕾菲 / louleifei
UPDATE sys_employee SET emp_name='蔡云英', email='caiyunying@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100366; -- 罗璐欣 → 蔡云英
UPDATE sys_user SET user_name='caiyunying', real_name='蔡云英', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100366; -- 罗璐欣 → 蔡云英 / caiyunying
UPDATE sys_employee SET emp_name='许静涵', email='xujinghan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100367; -- 司徒娴华 → 许静涵
UPDATE sys_user SET user_name='xujinghan', real_name='许静涵', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100367; -- 司徒娴华 → 许静涵 / xujinghan
UPDATE sys_employee SET emp_name='孙瑶沁', email='sunyaoqin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100368; -- 周静秀 → 孙瑶沁
UPDATE sys_user SET user_name='sunyaoqin', real_name='孙瑶沁', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100368; -- 周静秀 → 孙瑶沁 / sunyaoqin
UPDATE sys_employee SET emp_name='敖珊静', email='aoshanjing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100369; -- 伊芳嘉 → 敖珊静
UPDATE sys_user SET user_name='aoshanjing', real_name='敖珊静', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100369; -- 伊芳嘉 → 敖珊静 / aoshanjing
UPDATE sys_employee SET emp_name='潘红英', email='panhongying@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100370; -- 陈静菲 → 潘红英
UPDATE sys_user SET user_name='panhongying', real_name='潘红英', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100370; -- 陈静菲 → 潘红英 / panhongying
UPDATE sys_employee SET emp_name='韩颖青', email='hanyingqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100371; -- 何兰玲 → 韩颖青
UPDATE sys_user SET user_name='hanyingqing', real_name='韩颖青', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100371; -- 何兰玲 → 韩颖青 / hanyingqing
UPDATE sys_employee SET emp_name='阳英汐', email='yangyingxi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100372; -- 郁琴兰 → 阳英汐
UPDATE sys_user SET user_name='yangyingxi', real_name='阳英汐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100372; -- 郁琴兰 → 阳英汐 / yangyingxi
UPDATE sys_employee SET emp_name='陆晴然', email='luqingran@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100373; -- 冶妍思 → 陆晴然
UPDATE sys_user SET user_name='luqingran', real_name='陆晴然', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100373; -- 冶妍思 → 陆晴然 / luqingran
UPDATE sys_employee SET emp_name='胡蓉兰', email='huronglan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100374; -- 张岑瑶 → 胡蓉兰
UPDATE sys_user SET user_name='huronglan', real_name='胡蓉兰', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100374; -- 张岑瑶 → 胡蓉兰 / huronglan
UPDATE sys_employee SET emp_name='杨语梅', email='yangyumei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100375; -- 张丹曼 → 杨语梅
UPDATE sys_user SET user_name='yangyumei', real_name='杨语梅', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100375; -- 张丹曼 → 杨语梅 / yangyumei
UPDATE sys_employee SET emp_name='马曼蓉', email='mamanrong@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100376; -- 岳蕾宁 → 马曼蓉
UPDATE sys_user SET user_name='mamanrong', real_name='马曼蓉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100376; -- 岳蕾宁 → 马曼蓉 / mamanrong
UPDATE sys_employee SET emp_name='丁月汐', email='dingyuexi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100377; -- 邵娟薇 → 丁月汐
UPDATE sys_user SET user_name='dingyuexi', real_name='丁月汐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100377; -- 邵娟薇 → 丁月汐 / dingyuexi
UPDATE sys_employee SET emp_name='邵霞汐', email='shaoxiaxi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100378; -- 王蕊静 → 邵霞汐
UPDATE sys_user SET user_name='shaoxiaxi', real_name='邵霞汐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100378; -- 王蕊静 → 邵霞汐 / shaoxiaxi
UPDATE sys_employee SET emp_name='陈红曼', email='chenhongman@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100379; -- 刘芳兰 → 陈红曼
UPDATE sys_user SET user_name='chenhongman', real_name='陈红曼', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100379; -- 刘芳兰 → 陈红曼 / chenhongman
UPDATE sys_employee SET emp_name='熊悦思', email='xiongyuesi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100380; -- 茹琴婷 → 熊悦思
UPDATE sys_user SET user_name='xiongyuesi', real_name='熊悦思', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100380; -- 茹琴婷 → 熊悦思 / xiongyuesi
UPDATE sys_employee SET emp_name='白云玲', email='baiyunling@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100381; -- 黄春雅 → 白云玲
UPDATE sys_user SET user_name='baiyunling', real_name='白云玲', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100381; -- 黄春雅 → 白云玲 / baiyunling
UPDATE sys_employee SET emp_name='邵梅丽', email='shaomeili@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100382; -- 张汐舒 → 邵梅丽
UPDATE sys_user SET user_name='shaomeili', real_name='邵梅丽', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100382; -- 张汐舒 → 邵梅丽 / shaomeili
UPDATE sys_employee SET emp_name='陈思云', email='chensiyun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100383; -- 谢涵思 → 陈思云
UPDATE sys_user SET user_name='chensiyun', real_name='陈思云', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100383; -- 谢涵思 → 陈思云 / chensiyun
UPDATE sys_employee SET emp_name='高汐珍', email='gaoxizhen@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100384; -- 徐萍春 → 高汐珍
UPDATE sys_user SET user_name='gaoxizhen', real_name='高汐珍', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100384; -- 徐萍春 → 高汐珍 / gaoxizhen
UPDATE sys_employee SET emp_name='杨思欣', email='yangsixin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100385; -- 曹思语 → 杨思欣
UPDATE sys_user SET user_name='yangsixin', real_name='杨思欣', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100385; -- 曹思语 → 杨思欣 / yangsixin
UPDATE sys_employee SET emp_name='余燕然', email='yuyanran@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100386; -- 邱桐菲 → 余燕然
UPDATE sys_user SET user_name='yuyanran', real_name='余燕然', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100386; -- 邱桐菲 → 余燕然 / yuyanran
UPDATE sys_employee SET emp_name='祝玥梅', email='zhuyuemei@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100387; -- 赵月娴 → 祝玥梅
UPDATE sys_user SET user_name='zhuyuemei', real_name='祝玥梅', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100387; -- 赵月娴 → 祝玥梅 / zhuyuemei
UPDATE sys_employee SET emp_name='吕然雅', email='lvranya@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100388; -- 吴瑾宁 → 吕然雅
UPDATE sys_user SET user_name='lvranya', real_name='吕然雅', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100388; -- 吴瑾宁 → 吕然雅 / lvranya
UPDATE sys_employee SET emp_name='陈珂澜', email='chenkelan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100389; -- 周玥然 → 陈珂澜
UPDATE sys_user SET user_name='chenkelan', real_name='陈珂澜', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100389; -- 周玥然 → 陈珂澜 / chenkelan
UPDATE sys_employee SET emp_name='邹薇英', email='zouweiying@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100390; -- 陈沁涵 → 邹薇英
UPDATE sys_user SET user_name='zouweiying', real_name='邹薇英', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100390; -- 陈沁涵 → 邹薇英 / zouweiying
UPDATE sys_employee SET emp_name='郝芳秀', email='haofangxiu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100391; -- 冉舒华 → 郝芳秀
UPDATE sys_user SET user_name='haofangxiu', real_name='郝芳秀', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100391; -- 冉舒华 → 郝芳秀 / haofangxiu
UPDATE sys_employee SET emp_name='杜云青', email='duyunqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100392; -- 阴瑶丽 → 杜云青
UPDATE sys_user SET user_name='duyunqing', real_name='杜云青', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100392; -- 阴瑶丽 → 杜云青 / duyunqing
UPDATE sys_employee SET emp_name='董沁丹', email='dongqindan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100393; -- 刘佳华 → 董沁丹
UPDATE sys_user SET user_name='dongqindan', real_name='董沁丹', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100393; -- 刘佳华 → 董沁丹 / dongqindan
UPDATE sys_employee SET emp_name='王蕾艳', email='wangleiyan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100394; -- 吴艺秀 → 王蕾艳
UPDATE sys_user SET user_name='wangleiyan', real_name='王蕾艳', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100394; -- 吴艺秀 → 王蕾艳 / wangleiyan
UPDATE sys_employee SET emp_name='韩艳红', email='hanyanhong@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100395; -- 季汐澜 → 韩艳红
UPDATE sys_user SET user_name='hanyanhong', real_name='韩艳红', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100395; -- 季汐澜 → 韩艳红 / hanyanhong
UPDATE sys_employee SET emp_name='刘燕倩', email='liuyanqian@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100396; -- 胥敏欣 → 刘燕倩
UPDATE sys_user SET user_name='liuyanqian', real_name='刘燕倩', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100396; -- 胥敏欣 → 刘燕倩 / liuyanqian
UPDATE sys_employee SET emp_name='蔡馨琴', email='caixinqin@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100397; -- 朱艳思 → 蔡馨琴
UPDATE sys_user SET user_name='caixinqin', real_name='蔡馨琴', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100397; -- 朱艳思 → 蔡馨琴 / caixinqin
UPDATE sys_employee SET emp_name='余妍华', email='yuyanhua@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100398; -- 刘敏云 → 余妍华
UPDATE sys_user SET user_name='yuyanhua', real_name='余妍华', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100398; -- 刘敏云 → 余妍华 / yuyanhua
UPDATE sys_employee SET emp_name='韦倩媛', email='weiqianyuan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100399; -- 罗梅怡 → 韦倩媛
UPDATE sys_user SET user_name='weiqianyuan', real_name='韦倩媛', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100399; -- 罗梅怡 → 韦倩媛 / weiqianyuan
UPDATE sys_employee SET emp_name='肖沁玥', email='xiaoqinyue@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100400; -- 王瑾蓉 → 肖沁玥
UPDATE sys_user SET user_name='xiaoqinyue', real_name='肖沁玥', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100400; -- 王瑾蓉 → 肖沁玥 / xiaoqinyue
UPDATE sys_employee SET emp_name='卢嘉雅', email='lujiaya@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100401; -- 冯婉舒 → 卢嘉雅
UPDATE sys_user SET user_name='lujiaya', real_name='卢嘉雅', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100401; -- 冯婉舒 → 卢嘉雅 / lujiaya
UPDATE sys_employee SET emp_name='方曼珂', email='fangmanke@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100402; -- 蒋思萍 → 方曼珂
UPDATE sys_user SET user_name='fangmanke', real_name='方曼珂', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100402; -- 蒋思萍 → 方曼珂 / fangmanke
UPDATE sys_employee SET emp_name='杨云曼', email='yangyunman@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100403; -- 高琪语 → 杨云曼
UPDATE sys_user SET user_name='yangyunman', real_name='杨云曼', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100403; -- 高琪语 → 杨云曼 / yangyunman
UPDATE sys_employee SET emp_name='罗瑾琪', email='luojinqi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100404; -- 陈娟雪 → 罗瑾琪
UPDATE sys_user SET user_name='luojinqi', real_name='罗瑾琪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100404; -- 陈娟雪 → 罗瑾琪 / luojinqi
UPDATE sys_employee SET emp_name='曹蕊琪', email='caoruiqi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100405; -- 张语岑 → 曹蕊琪
UPDATE sys_user SET user_name='caoruiqi', real_name='曹蕊琪', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100405; -- 张语岑 → 曹蕊琪 / caoruiqi
UPDATE sys_employee SET emp_name='刘玲清', email='liulingqing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100406; -- 石语琳 → 刘玲清
UPDATE sys_user SET user_name='liulingqing', real_name='刘玲清', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100406; -- 石语琳 → 刘玲清 / liulingqing
UPDATE sys_employee SET emp_name='冯琪汐', email='fengqixi@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100407; -- 刘璇沁 → 冯琪汐
UPDATE sys_user SET user_name='fengqixi', real_name='冯琪汐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100407; -- 刘璇沁 → 冯琪汐 / fengqixi
UPDATE sys_employee SET emp_name='陈悦静', email='chenyuejing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100408; -- 皇甫沁雅 → 陈悦静
UPDATE sys_user SET user_name='chenyuejing', real_name='陈悦静', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100408; -- 皇甫沁雅 → 陈悦静 / chenyuejing
UPDATE sys_employee SET emp_name='叶青兰', email='yeqinglan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100409; -- 熊蕊娟 → 叶青兰
UPDATE sys_user SET user_name='yeqinglan', real_name='叶青兰', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100409; -- 熊蕊娟 → 叶青兰 / yeqinglan
UPDATE sys_employee SET emp_name='贺梅璐', email='hemeilu@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100410; -- 蒲玲妍 → 贺梅璐
UPDATE sys_user SET user_name='hemeilu', real_name='贺梅璐', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100410; -- 蒲玲妍 → 贺梅璐 / hemeilu
UPDATE sys_employee SET emp_name='王倩云', email='wangqianyun@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100411; -- 吕沁雯 → 王倩云
UPDATE sys_user SET user_name='wangqianyun', real_name='王倩云', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100411; -- 吕沁雯 → 王倩云 / wangqianyun
UPDATE sys_employee SET emp_name='高青婉', email='gaoqingwan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100412; -- 龚英红 → 高青婉
UPDATE sys_user SET user_name='gaoqingwan', real_name='高青婉', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100412; -- 龚英红 → 高青婉 / gaoqingwan
UPDATE sys_employee SET emp_name='杨怡静', email='yangyijing@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100413; -- 浦蕾桐 → 杨怡静
UPDATE sys_user SET user_name='yangyijing', real_name='杨怡静', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100413; -- 浦蕾桐 → 杨怡静 / yangyijing
UPDATE sys_employee SET emp_name='邓颖然', email='dengyingran@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100414; -- 梁薇曼 → 邓颖然
UPDATE sys_user SET user_name='dengyingran', real_name='邓颖然', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100414; -- 梁薇曼 → 邓颖然 / dengyingran
UPDATE sys_employee SET emp_name='满语澜', email='manyulan@cslk-his.local', update_by='sql588', update_time=NOW() WHERE id=8999000000000100415; -- 刘媛华 → 满语澜
UPDATE sys_user SET user_name='manyulan', real_name='满语澜', update_by='sql588', update_time=NOW() WHERE emp_id=8999000000000100415; -- 刘媛华 → 满语澜 / manyulan
