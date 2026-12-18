-- 585 造人姓名随机化（长沙麓康医院仿真库 hn_biz_his）
-- 背景：583/584 新造的 415 人姓名集中于「王」姓（204 人），本次按中国姓氏人口权重重新分配姓名。
-- 内容：员工姓名 + 邮箱 415 条、账号登录名 + 实名 415 条。工号（emp_code）、岗位、权限均不变。
-- 可重放：UPDATE 按主键，重放结果一致（第二次执行时姓名已是新值，不会再变）。
-- 执行：mysql -h192.168.88.132 -uxz_feng -p hn_biz_his < 585-造人姓名随机化.sql

UPDATE sys_employee SET emp_name='唐建东', email='tangjiandong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100001; -- 王建国 → 唐建东
UPDATE sys_user SET user_name='tangjiandong', real_name='唐建东', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100001; -- 王建国 → 唐建东 / tangjiandong
UPDATE sys_employee SET emp_name='梁艳婷', email='liangyanting@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100002; -- 王秀英 → 梁艳婷
UPDATE sys_user SET user_name='liangyanting', real_name='梁艳婷', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100002; -- 王秀英 → 梁艳婷 / liangyanting
UPDATE sys_employee SET emp_name='梁梅媛', email='liangmeiyuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100003; -- 王秀华 → 梁梅媛
UPDATE sys_user SET user_name='liangmeiyuan', real_name='梁梅媛', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100003; -- 王秀华 → 梁梅媛 / liangmeiyuan
UPDATE sys_employee SET emp_name='肖青琪', email='xiaoqingqi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100004; -- 王秀敏 → 肖青琪
UPDATE sys_user SET user_name='xiaoqingqi', real_name='肖青琪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100004; -- 王秀敏 → 肖青琪 / xiaoqingqi
UPDATE sys_employee SET emp_name='韩颖敏', email='hanyingmin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100005; -- 王秀静 → 韩颖敏
UPDATE sys_user SET user_name='hanyingmin', real_name='韩颖敏', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100005; -- 王秀静 → 韩颖敏 / hanyingmin
UPDATE sys_employee SET emp_name='曹宁梅', email='caoningmei@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100006; -- 王秀丽 → 曹宁梅
UPDATE sys_user SET user_name='caoningmei', real_name='曹宁梅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100006; -- 王秀丽 → 曹宁梅 / caoningmei
UPDATE sys_employee SET emp_name='于佳蓉', email='yujiarong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100007; -- 王秀娟 → 于佳蓉
UPDATE sys_user SET user_name='yujiarong', real_name='于佳蓉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100007; -- 王秀娟 → 于佳蓉 / yujiarong
UPDATE sys_employee SET emp_name='罗英思', email='luoyingsi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100008; -- 王秀艳 → 罗英思
UPDATE sys_user SET user_name='luoyingsi', real_name='罗英思', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100008; -- 王秀艳 → 罗英思 / luoyingsi
UPDATE sys_employee SET emp_name='谢芳春', email='xiefangchun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100009; -- 王秀芳 → 谢芳春
UPDATE sys_user SET user_name='xiefangchun', real_name='谢芳春', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100009; -- 王秀芳 → 谢芳春 / xiefangchun
UPDATE sys_employee SET emp_name='郑琴玲', email='zhengqinling@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100010; -- 王秀萍 → 郑琴玲
UPDATE sys_user SET user_name='zhengqinling', real_name='郑琴玲', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100010; -- 王秀萍 → 郑琴玲 / zhengqinling
UPDATE sys_employee SET emp_name='韩兰青', email='hanlanqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100011; -- 王秀玲 → 韩兰青
UPDATE sys_user SET user_name='hanlanqing', real_name='韩兰青', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100011; -- 王秀玲 → 韩兰青 / hanlanqing
UPDATE sys_employee SET emp_name='郑媛悦', email='zhengyuanyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100012; -- 王秀燕 → 郑媛悦
UPDATE sys_user SET user_name='zhengyuanyue', real_name='郑媛悦', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100012; -- 王秀燕 → 郑媛悦 / zhengyuanyue
UPDATE sys_employee SET emp_name='谢思鑫', email='xiesixin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100013; -- 王秀霞 → 谢思鑫
UPDATE sys_user SET user_name='xiesixin', real_name='谢思鑫', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100013; -- 王秀霞 → 谢思鑫 / xiesixin
UPDATE sys_employee SET emp_name='宋鑫娟', email='songxinjuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100014; -- 王秀红 → 宋鑫娟
UPDATE sys_user SET user_name='songxinjuan', real_name='宋鑫娟', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100014; -- 王秀红 → 宋鑫娟 / songxinjuan
UPDATE sys_employee SET emp_name='唐华倩', email='tanghuaqian@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100015; -- 王秀梅 → 唐华倩
UPDATE sys_user SET user_name='tanghuaqian', real_name='唐华倩', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100015; -- 王秀梅 → 唐华倩 / tanghuaqian
UPDATE sys_employee SET emp_name='韩萍颖', email='hanpingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100016; -- 王秀琴 → 韩萍颖
UPDATE sys_user SET user_name='hanpingying', real_name='韩萍颖', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100016; -- 王秀琴 → 韩萍颖 / hanpingying
UPDATE sys_employee SET emp_name='冯慧雅', email='fenghuiya@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100017; -- 王秀慧 → 冯慧雅
UPDATE sys_user SET user_name='fenghuiya', real_name='冯慧雅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100017; -- 王秀慧 → 冯慧雅 / fenghuiya
UPDATE sys_employee SET emp_name='曾珍华', email='zengzhenhua@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100018; -- 王秀巧 → 曾珍华
UPDATE sys_user SET user_name='zengzhenhua', real_name='曾珍华', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100018; -- 王秀巧 → 曾珍华 / zengzhenhua
UPDATE sys_employee SET emp_name='田怡红', email='tianyihong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100019; -- 王秀娥 → 田怡红
UPDATE sys_user SET user_name='tianyihong', real_name='田怡红', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100019; -- 王秀娥 → 田怡红 / tianyihong
UPDATE sys_employee SET emp_name='于语云', email='yuyuyun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100020; -- 王秀娣 → 于语云
UPDATE sys_user SET user_name='yuyuyun', real_name='于语云', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100020; -- 王秀娣 → 于语云 / yuyuyun
UPDATE sys_employee SET emp_name='罗洁宁', email='luojiening@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100021; -- 王秀倩 → 罗洁宁
UPDATE sys_user SET user_name='luojiening', real_name='罗洁宁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100021; -- 王秀倩 → 罗洁宁 / luojiening
UPDATE sys_employee SET emp_name='郑敏月', email='zhengminyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100022; -- 王秀婷 → 郑敏月
UPDATE sys_user SET user_name='zhengminyue', real_name='郑敏月', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100022; -- 王秀婷 → 郑敏月 / zhengminyue
UPDATE sys_employee SET emp_name='梁玲萍', email='lianglingping@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100023; -- 王秀雪 → 梁玲萍
UPDATE sys_user SET user_name='lianglingping', real_name='梁玲萍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100023; -- 王秀雪 → 梁玲萍 / lianglingping
UPDATE sys_employee SET emp_name='梁倩丹', email='liangqiandan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100024; -- 王秀丹 → 梁倩丹
UPDATE sys_user SET user_name='liangqiandan', real_name='梁倩丹', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100024; -- 王秀丹 → 梁倩丹 / liangqiandan
UPDATE sys_employee SET emp_name='梁云欣', email='liangyunxin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100025; -- 王秀青 → 梁云欣
UPDATE sys_user SET user_name='liangyunxin', real_name='梁云欣', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100025; -- 王秀青 → 梁云欣 / liangyunxin
UPDATE sys_employee SET emp_name='王欣佳', email='wangxinjia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100026; -- 王秀兰 → 王欣佳
UPDATE sys_user SET user_name='wangxinjia', real_name='王欣佳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100026; -- 王秀兰 → 王欣佳 / wangxinjia
UPDATE sys_employee SET emp_name='王舒丽', email='wangshuli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100027; -- 王秀珍 → 王舒丽
UPDATE sys_user SET user_name='wangshuli', real_name='王舒丽', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100027; -- 王秀珍 → 王舒丽 / wangshuli
UPDATE sys_employee SET emp_name='王清慧', email='wangqinghui@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100028; -- 王秀珠 → 王清慧
UPDATE sys_user SET user_name='wangqinghui', real_name='王清慧', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100028; -- 王秀珠 → 王清慧 / wangqinghui
UPDATE sys_employee SET emp_name='王艳悦', email='wangyanyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100029; -- 王秀云 → 王艳悦
UPDATE sys_user SET user_name='wangyanyue', real_name='王艳悦', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100029; -- 王秀云 → 王艳悦 / wangyanyue
UPDATE sys_employee SET emp_name='王燕舒', email='wangyanshu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100030; -- 王秀飞 → 王燕舒
UPDATE sys_user SET user_name='wangyanshu', real_name='王燕舒', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100030; -- 王秀飞 → 王燕舒 / wangyanshu
UPDATE sys_employee SET emp_name='王婷英', email='wangtingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100031; -- 王英秀 → 王婷英
UPDATE sys_user SET user_name='wangtingying', real_name='王婷英', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100031; -- 王英秀 → 王婷英 / wangtingying
UPDATE sys_employee SET emp_name='王蓉霞', email='wangrongxia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100032; -- 王英华 → 王蓉霞
UPDATE sys_user SET user_name='wangrongxia', real_name='王蓉霞', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100032; -- 王英华 → 王蓉霞 / wangrongxia
UPDATE sys_employee SET emp_name='王悦珍', email='wangyuezhen@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100033; -- 王英敏 → 王悦珍
UPDATE sys_user SET user_name='wangyuezhen', real_name='王悦珍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100033; -- 王英敏 → 王悦珍 / wangyuezhen
UPDATE sys_employee SET emp_name='王雅嘉', email='wangyajia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100034; -- 王英静 → 王雅嘉
UPDATE sys_user SET user_name='wangyajia', real_name='王雅嘉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100034; -- 王英静 → 王雅嘉 / wangyajia
UPDATE sys_employee SET emp_name='王月清', email='wangyueqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100035; -- 王英丽 → 王月清
UPDATE sys_user SET user_name='wangyueqing', real_name='王月清', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100035; -- 王英丽 → 王月清 / wangyueqing
UPDATE sys_employee SET emp_name='王芳红', email='wangfanghong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100036; -- 王英娟 → 王芳红
UPDATE sys_user SET user_name='wangfanghong', real_name='王芳红', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100036; -- 王英娟 → 王芳红 / wangfanghong
UPDATE sys_employee SET emp_name='王霞雪', email='wangxiaxue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100037; -- 王英艳 → 王霞雪
UPDATE sys_user SET user_name='wangxiaxue', real_name='王霞雪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100037; -- 王英艳 → 王霞雪 / wangxiaxue
UPDATE sys_employee SET emp_name='王雪怡', email='wangxueyi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100038; -- 王英芳 → 王雪怡
UPDATE sys_user SET user_name='wangxueyi', real_name='王雪怡', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100038; -- 王英芳 → 王雪怡 / wangxueyi
UPDATE sys_employee SET emp_name='王洁琳', email='wangjielin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100039; -- 王英萍 → 王洁琳
UPDATE sys_user SET user_name='wangjielin', real_name='王洁琳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100039; -- 王英萍 → 王洁琳 / wangjielin
UPDATE sys_employee SET emp_name='王妍静', email='wangyanjing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100040; -- 王英玲 → 王妍静
UPDATE sys_user SET user_name='wangyanjing', real_name='王妍静', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100040; -- 王英玲 → 王妍静 / wangyanjing
UPDATE sys_employee SET emp_name='王琪琴', email='wangqiqin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100041; -- 王英燕 → 王琪琴
UPDATE sys_user SET user_name='wangqiqin', real_name='王琪琴', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100041; -- 王英燕 → 王琪琴 / wangqiqin
UPDATE sys_employee SET emp_name='王春洁', email='wangchunjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100042; -- 王英霞 → 王春洁
UPDATE sys_user SET user_name='wangchunjie', real_name='王春洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100042; -- 王英霞 → 王春洁 / wangchunjie
UPDATE sys_employee SET emp_name='王娟语', email='wangjuanyu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100043; -- 王英红 → 王娟语
UPDATE sys_user SET user_name='wangjuanyu', real_name='王娟语', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100043; -- 王英红 → 王娟语 / wangjuanyu
UPDATE sys_employee SET emp_name='王慧丽', email='wanghuili@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100044; -- 王英梅 → 王慧丽
UPDATE sys_user SET user_name='wanghuili', real_name='王慧丽', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100044; -- 王英梅 → 王慧丽 / wanghuili
UPDATE sys_employee SET emp_name='王丹燕', email='wangdanyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100045; -- 王英琴 → 王丹燕
UPDATE sys_user SET user_name='wangdanyan', real_name='王丹燕', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100045; -- 王英琴 → 王丹燕 / wangdanyan
UPDATE sys_employee SET emp_name='王怡莉', email='wangyili@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100046; -- 王英慧 → 王怡莉
UPDATE sys_user SET user_name='wangyili', real_name='王怡莉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100046; -- 王英慧 → 王怡莉 / wangyili
UPDATE sys_employee SET emp_name='王嘉妍', email='wangjiayan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100047; -- 王英巧 → 王嘉妍
UPDATE sys_user SET user_name='wangjiayan', real_name='王嘉妍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100047; -- 王英巧 → 王嘉妍 / wangjiayan
UPDATE sys_employee SET emp_name='王琳洁', email='wanglinjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100048; -- 王英娥 → 王琳洁
UPDATE sys_user SET user_name='wanglinjie', real_name='王琳洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100048; -- 王英娥 → 王琳洁 / wanglinjie
UPDATE sys_employee SET emp_name='王娟倩', email='wangjuanqian@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100049; -- 王英娣 → 王娟倩
UPDATE sys_user SET user_name='wangjuanqian', real_name='王娟倩', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100049; -- 王英娣 → 王娟倩 / wangjuanqian
UPDATE sys_employee SET emp_name='王艳婷', email='wangyanting@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100050; -- 王英倩 → 王艳婷
UPDATE sys_user SET user_name='wangyanting', real_name='王艳婷', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100050; -- 王英倩 → 王艳婷 / wangyanting
UPDATE sys_employee SET emp_name='王梅媛', email='wangmeiyuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100051; -- 王英婷 → 王梅媛
UPDATE sys_user SET user_name='wangmeiyuan', real_name='王梅媛', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100051; -- 王英婷 → 王梅媛 / wangmeiyuan
UPDATE sys_employee SET emp_name='王青琪', email='wangqingqi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100052; -- 王英雪 → 王青琪
UPDATE sys_user SET user_name='wangqingqi', real_name='王青琪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100052; -- 王英雪 → 王青琪 / wangqingqi
UPDATE sys_employee SET emp_name='王欣芳', email='wangxinfang@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100053; -- 王英丹 → 王欣芳
UPDATE sys_user SET user_name='wangxinfang', real_name='王欣芳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100053; -- 王英丹 → 王欣芳 / wangxinfang
UPDATE sys_employee SET emp_name='王宁梅', email='wangningmei@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100054; -- 王英青 → 王宁梅
UPDATE sys_user SET user_name='wangningmei', real_name='王宁梅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100054; -- 王英青 → 王宁梅 / wangningmei
UPDATE sys_employee SET emp_name='王佳蓉', email='wangjiarong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100055; -- 王英兰 → 王佳蓉
UPDATE sys_user SET user_name='wangjiarong', real_name='王佳蓉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100055; -- 王英兰 → 王佳蓉 / wangjiarong
UPDATE sys_employee SET emp_name='王英思', email='wangyingsi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100056; -- 王英珍 → 王英思
UPDATE sys_user SET user_name='wangyingsi', real_name='王英思', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100056; -- 王英珍 → 王英思 / wangyingsi
UPDATE sys_employee SET emp_name='王芳春', email='wangfangchun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100057; -- 王英珠 → 王芳春
UPDATE sys_user SET user_name='wangfangchun', real_name='王芳春', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100057; -- 王英珠 → 王芳春 / wangfangchun
UPDATE sys_employee SET emp_name='王琴玲', email='wangqinling@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100058; -- 王英云 → 王琴玲
UPDATE sys_user SET user_name='wangqinling', real_name='王琴玲', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100058; -- 王英云 → 王琴玲 / wangqinling
UPDATE sys_employee SET emp_name='王兰青', email='wanglanqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100059; -- 王英飞 → 王兰青
UPDATE sys_user SET user_name='wanglanqing', real_name='王兰青', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100059; -- 王英飞 → 王兰青 / wanglanqing
UPDATE sys_employee SET emp_name='王媛悦', email='wangyuanyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100060; -- 王华秀 → 王媛悦
UPDATE sys_user SET user_name='wangyuanyue', real_name='王媛悦', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100060; -- 王华秀 → 王媛悦 / wangyuanyue
UPDATE sys_employee SET emp_name='王思鑫', email='wangsixin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100061; -- 王华英 → 王思鑫
UPDATE sys_user SET user_name='wangsixin', real_name='王思鑫', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100061; -- 王华英 → 王思鑫 / wangsixin
UPDATE sys_employee SET emp_name='王鑫娟', email='wangxinjuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100062; -- 王华敏 → 王鑫娟
UPDATE sys_user SET user_name='wangxinjuan', real_name='王鑫娟', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100062; -- 王华敏 → 王鑫娟 / wangxinjuan
UPDATE sys_employee SET emp_name='王芳莉', email='wangfangli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100063; -- 王华静 → 王芳莉
UPDATE sys_user SET user_name='wangfangli', real_name='王芳莉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100063; -- 王华静 → 王芳莉 / wangfangli
UPDATE sys_employee SET emp_name='王萍颖', email='wangpingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100064; -- 王华丽 → 王萍颖
UPDATE sys_user SET user_name='wangpingying', real_name='王萍颖', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100064; -- 王华丽 → 王萍颖 / wangpingying
UPDATE sys_employee SET emp_name='王慧雅', email='wanghuiya@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100065; -- 王华娟 → 王慧雅
UPDATE sys_user SET user_name='wanghuiya', real_name='王慧雅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100065; -- 王华娟 → 王慧雅 / wanghuiya
UPDATE sys_employee SET emp_name='王珍华', email='wangzhenhua@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100066; -- 王华艳 → 王珍华
UPDATE sys_user SET user_name='wangzhenhua', real_name='王珍华', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100066; -- 王华艳 → 王珍华 / wangzhenhua
UPDATE sys_employee SET emp_name='王怡红', email='wangyihong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100067; -- 王华芳 → 王怡红
UPDATE sys_user SET user_name='wangyihong', real_name='王怡红', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100067; -- 王华芳 → 王怡红 / wangyihong
UPDATE sys_employee SET emp_name='王语云', email='wangyuyun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100068; -- 王华萍 → 王语云
UPDATE sys_user SET user_name='wangyuyun', real_name='王语云', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100068; -- 王华萍 → 王语云 / wangyuyun
UPDATE sys_employee SET emp_name='王洁宁', email='wangjiening@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100069; -- 王华玲 → 王洁宁
UPDATE sys_user SET user_name='wangjiening', real_name='王洁宁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100069; -- 王华玲 → 王洁宁 / wangjiening
UPDATE sys_employee SET emp_name='王敏月', email='wangminyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100070; -- 王华燕 → 王敏月
UPDATE sys_user SET user_name='wangminyue', real_name='王敏月', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100070; -- 王华燕 → 王敏月 / wangminyue
UPDATE sys_employee SET emp_name='王玲萍', email='wanglingping@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100071; -- 王华霞 → 王玲萍
UPDATE sys_user SET user_name='wanglingping', real_name='王玲萍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100071; -- 王华霞 → 王玲萍 / wanglingping
UPDATE sys_employee SET emp_name='王倩丹', email='wangqiandan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100072; -- 王华红 → 王倩丹
UPDATE sys_user SET user_name='wangqiandan', real_name='王倩丹', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100072; -- 王华红 → 王倩丹 / wangqiandan
UPDATE sys_employee SET emp_name='王云欣', email='wangyunxin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100073; -- 王华梅 → 王云欣
UPDATE sys_user SET user_name='wangyunxin', real_name='王云欣', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100073; -- 王华梅 → 王云欣 / wangyunxin
UPDATE sys_employee SET emp_name='王嘉春', email='wangjiachun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100074; -- 王华琴 → 王嘉春
UPDATE sys_user SET user_name='wangjiachun', real_name='王嘉春', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100074; -- 王华琴 → 王嘉春 / wangjiachun
UPDATE sys_employee SET emp_name='王琳玲', email='wanglinling@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100075; -- 王华慧 → 王琳玲
UPDATE sys_user SET user_name='wanglinling', real_name='王琳玲', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100075; -- 王华慧 → 王琳玲 / wanglinling
UPDATE sys_employee SET emp_name='王敏洁', email='wangminjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100076; -- 王华巧 → 王敏洁
UPDATE sys_user SET user_name='wangminjie', real_name='王敏洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100076; -- 王华巧 → 王敏洁 / wangminjie
UPDATE sys_employee SET emp_name='王玲语', email='wanglingyu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100077; -- 王华娥 → 王玲语
UPDATE sys_user SET user_name='wanglingyu', real_name='王玲语', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100077; -- 王华娥 → 王玲语 / wanglingyu
UPDATE sys_employee SET emp_name='王梅鑫', email='wangmeixin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100078; -- 王华娣 → 王梅鑫
UPDATE sys_user SET user_name='wangmeixin', real_name='王梅鑫', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100078; -- 王华娣 → 王梅鑫 / wangmeixin
UPDATE sys_employee SET emp_name='王青娟', email='wangqingjuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100079; -- 王华倩 → 王青娟
UPDATE sys_user SET user_name='wangqingjuan', real_name='王青娟', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100079; -- 王华倩 → 王青娟 / wangqingjuan
UPDATE sys_employee SET emp_name='李蓉霞', email='lirongxia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100080; -- 王华婷 → 李蓉霞
UPDATE sys_user SET user_name='lirongxia', real_name='李蓉霞', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100080; -- 王华婷 → 李蓉霞 / lirongxia
UPDATE sys_employee SET emp_name='李悦珍', email='liyuezhen@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100081; -- 王华雪 → 李悦珍
UPDATE sys_user SET user_name='liyuezhen', real_name='李悦珍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100081; -- 王华雪 → 李悦珍 / liyuezhen
UPDATE sys_employee SET emp_name='李雅嘉', email='liyajia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100082; -- 王华丹 → 李雅嘉
UPDATE sys_user SET user_name='liyajia', real_name='李雅嘉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100082; -- 王华丹 → 李雅嘉 / liyajia
UPDATE sys_employee SET emp_name='李月清', email='liyueqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100083; -- 王华青 → 李月清
UPDATE sys_user SET user_name='liyueqing', real_name='李月清', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100083; -- 王华青 → 李月清 / liyueqing
UPDATE sys_employee SET emp_name='李丽芳', email='lilifang@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100084; -- 王华兰 → 李丽芳
UPDATE sys_user SET user_name='lilifang', real_name='李丽芳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100084; -- 王华兰 → 李丽芳 / lilifang
UPDATE sys_employee SET emp_name='李霞雪', email='lixiaxue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100085; -- 王华珍 → 李霞雪
UPDATE sys_user SET user_name='lixiaxue', real_name='李霞雪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100085; -- 王华珍 → 李霞雪 / lixiaxue
UPDATE sys_employee SET emp_name='李雪怡', email='lixueyi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100086; -- 王华珠 → 李雪怡
UPDATE sys_user SET user_name='lixueyi', real_name='李雪怡', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100086; -- 王华珠 → 李雪怡 / lixueyi
UPDATE sys_employee SET emp_name='李洁琳', email='lijielin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100087; -- 王华云 → 李洁琳
UPDATE sys_user SET user_name='lijielin', real_name='李洁琳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100087; -- 王华云 → 李洁琳 / lijielin
UPDATE sys_employee SET emp_name='李妍静', email='liyanjing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100088; -- 王华飞 → 李妍静
UPDATE sys_user SET user_name='liyanjing', real_name='李妍静', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100088; -- 王华飞 → 李妍静 / liyanjing
UPDATE sys_employee SET emp_name='李琪琴', email='liqiqin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100089; -- 王敏秀 → 李琪琴
UPDATE sys_user SET user_name='liqiqin', real_name='李琪琴', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100089; -- 王敏秀 → 李琪琴 / liqiqin
UPDATE sys_employee SET emp_name='李春洁', email='lichunjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100090; -- 王敏英 → 李春洁
UPDATE sys_user SET user_name='lichunjie', real_name='李春洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100090; -- 王敏英 → 李春洁 / lichunjie
UPDATE sys_employee SET emp_name='李娟语', email='lijuanyu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100091; -- 王敏华 → 李娟语
UPDATE sys_user SET user_name='lijuanyu', real_name='李娟语', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100091; -- 王敏华 → 李娟语 / lijuanyu
UPDATE sys_employee SET emp_name='李红秀', email='lihongxiu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100092; -- 王敏静 → 李红秀
UPDATE sys_user SET user_name='lihongxiu', real_name='李红秀', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100092; -- 王敏静 → 李红秀 / lihongxiu
UPDATE sys_employee SET emp_name='李丹燕', email='lidanyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100093; -- 王敏丽 → 李丹燕
UPDATE sys_user SET user_name='lidanyan', real_name='李丹燕', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100093; -- 王敏丽 → 李丹燕 / lidanyan
UPDATE sys_employee SET emp_name='李莉兰', email='lililan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100094; -- 王敏娟 → 李莉兰
UPDATE sys_user SET user_name='lililan', real_name='李莉兰', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100094; -- 王敏娟 → 李莉兰 / lililan
UPDATE sys_employee SET emp_name='李嘉妍', email='lijiayan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100095; -- 王敏艳 → 李嘉妍
UPDATE sys_user SET user_name='lijiayan', real_name='李嘉妍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100095; -- 王敏艳 → 李嘉妍 / lijiayan
UPDATE sys_employee SET emp_name='李琳洁', email='lilinjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100096; -- 王敏芳 → 李琳洁
UPDATE sys_user SET user_name='lilinjie', real_name='李琳洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100096; -- 王敏芳 → 李琳洁 / lilinjie
UPDATE sys_employee SET emp_name='李秀艳', email='lixiuyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100097; -- 王敏萍 → 李秀艳
UPDATE sys_user SET user_name='lixiuyan', real_name='李秀艳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100097; -- 王敏萍 → 李秀艳 / lixiuyan
UPDATE sys_employee SET emp_name='李艳婷', email='liyanting@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100098; -- 王敏玲 → 李艳婷
UPDATE sys_user SET user_name='liyanting', real_name='李艳婷', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100098; -- 王敏玲 → 李艳婷 / liyanting
UPDATE sys_employee SET emp_name='李梅媛', email='limeiyuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100099; -- 王敏燕 → 李梅媛
UPDATE sys_user SET user_name='limeiyuan', real_name='李梅媛', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100099; -- 王敏燕 → 李梅媛 / limeiyuan
UPDATE sys_employee SET emp_name='李青琪', email='liqingqi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100100; -- 王敏霞 → 李青琪
UPDATE sys_user SET user_name='liqingqi', real_name='李青琪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100100; -- 王敏霞 → 李青琪 / liqingqi
UPDATE sys_employee SET emp_name='李颖敏', email='liyingmin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100101; -- 王敏红 → 李颖敏
UPDATE sys_user SET user_name='liyingmin', real_name='李颖敏', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100101; -- 王敏红 → 李颖敏 / liyingmin
UPDATE sys_employee SET emp_name='李宁梅', email='liningmei@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100102; -- 王敏梅 → 李宁梅
UPDATE sys_user SET user_name='liningmei', real_name='李宁梅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100102; -- 王敏梅 → 李宁梅 / liningmei
UPDATE sys_employee SET emp_name='李佳蓉', email='lijiarong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100103; -- 王敏琴 → 李佳蓉
UPDATE sys_user SET user_name='lijiarong', real_name='李佳蓉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100103; -- 王敏琴 → 李佳蓉 / lijiarong
UPDATE sys_employee SET emp_name='李英思', email='liyingsi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100104; -- 王敏慧 → 李英思
UPDATE sys_user SET user_name='liyingsi', real_name='李英思', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100104; -- 王敏慧 → 李英思 / liyingsi
UPDATE sys_employee SET emp_name='李芳春', email='lifangchun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100105; -- 王敏巧 → 李芳春
UPDATE sys_user SET user_name='lifangchun', real_name='李芳春', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100105; -- 王敏巧 → 李芳春 / lifangchun
UPDATE sys_employee SET emp_name='李琴玲', email='liqinling@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100106; -- 王敏娥 → 李琴玲
UPDATE sys_user SET user_name='liqinling', real_name='李琴玲', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100106; -- 王敏娥 → 李琴玲 / liqinling
UPDATE sys_employee SET emp_name='李兰青', email='lilanqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100107; -- 王敏娣 → 李兰青
UPDATE sys_user SET user_name='lilanqing', real_name='李兰青', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100107; -- 王敏娣 → 李兰青 / lilanqing
UPDATE sys_employee SET emp_name='李媛悦', email='liyuanyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100108; -- 王敏倩 → 李媛悦
UPDATE sys_user SET user_name='liyuanyue', real_name='李媛悦', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100108; -- 王敏倩 → 李媛悦 / liyuanyue
UPDATE sys_employee SET emp_name='李思鑫', email='lisixin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100109; -- 王敏婷 → 李思鑫
UPDATE sys_user SET user_name='lisixin', real_name='李思鑫', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100109; -- 王敏婷 → 李思鑫 / lisixin
UPDATE sys_employee SET emp_name='李鑫娟', email='lixinjuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100110; -- 王敏雪 → 李鑫娟
UPDATE sys_user SET user_name='lixinjuan', real_name='李鑫娟', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100110; -- 王敏雪 → 李鑫娟 / lixinjuan
UPDATE sys_employee SET emp_name='李华倩', email='lihuaqian@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100111; -- 王敏丹 → 李华倩
UPDATE sys_user SET user_name='lihuaqian', real_name='李华倩', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100111; -- 王敏丹 → 李华倩 / lihuaqian
UPDATE sys_employee SET emp_name='李辉伟', email='lihuiwei@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100112; -- 王建志 → 李辉伟
UPDATE sys_user SET user_name='lihuiwei', real_name='李辉伟', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100112; -- 王建志 → 李辉伟 / lihuiwei
UPDATE sys_employee SET emp_name='李德浩', email='lidehao@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100113; -- 王建强 → 李德浩
UPDATE sys_user SET user_name='lidehao', real_name='李德浩', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100113; -- 王建强 → 李德浩 / lidehao
UPDATE sys_employee SET emp_name='李飞华', email='lifeihua@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100114; -- 王建伟 → 李飞华
UPDATE sys_user SET user_name='lifeihua', real_name='李飞华', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100114; -- 王建伟 → 李飞华 / lifeihua
UPDATE sys_employee SET emp_name='李怡红', email='liyihong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100115; -- 王敏青 → 李怡红
UPDATE sys_user SET user_name='liyihong', real_name='李怡红', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100115; -- 王敏青 → 李怡红 / liyihong
UPDATE sys_employee SET emp_name='李语云', email='liyuyun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100116; -- 王敏兰 → 李语云
UPDATE sys_user SET user_name='liyuyun', real_name='李语云', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100116; -- 王敏兰 → 李语云 / liyuyun
UPDATE sys_employee SET emp_name='李洁宁', email='lijiening@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100117; -- 王敏珍 → 李洁宁
UPDATE sys_user SET user_name='lijiening', real_name='李洁宁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100117; -- 王敏珍 → 李洁宁 / lijiening
UPDATE sys_employee SET emp_name='李敏月', email='liminyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100118; -- 王敏珠 → 李敏月
UPDATE sys_user SET user_name='liminyue', real_name='李敏月', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100118; -- 王敏珠 → 李敏月 / liminyue
UPDATE sys_employee SET emp_name='李玲萍', email='lilingping@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100119; -- 王敏云 → 李玲萍
UPDATE sys_user SET user_name='lilingping', real_name='李玲萍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100119; -- 王敏云 → 李玲萍 / lilingping
UPDATE sys_employee SET emp_name='李倩丹', email='liqiandan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100120; -- 王敏飞 → 李倩丹
UPDATE sys_user SET user_name='liqiandan', real_name='李倩丹', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100120; -- 王敏飞 → 李倩丹 / liqiandan
UPDATE sys_employee SET emp_name='李云欣', email='liyunxin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100121; -- 王静秀 → 李云欣
UPDATE sys_user SET user_name='liyunxin', real_name='李云欣', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100121; -- 王静秀 → 李云欣 / liyunxin
UPDATE sys_employee SET emp_name='李欣佳', email='lixinjia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100122; -- 王静英 → 李欣佳
UPDATE sys_user SET user_name='lixinjia', real_name='李欣佳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100122; -- 王静英 → 李欣佳 / lixinjia
UPDATE sys_employee SET emp_name='李舒丽', email='lishuli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100123; -- 王静华 → 李舒丽
UPDATE sys_user SET user_name='lishuli', real_name='李舒丽', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100123; -- 王静华 → 李舒丽 / lishuli
UPDATE sys_employee SET emp_name='李柏德', email='libaide@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100124; -- 王建军 → 李柏德
UPDATE sys_user SET user_name='libaide', real_name='李柏德', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100124; -- 王建军 → 李柏德 / libaide
UPDATE sys_employee SET emp_name='李伟强', email='liweiqiang@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100125; -- 王建平 → 李伟强
UPDATE sys_user SET user_name='liweiqiang', real_name='李伟强', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100125; -- 王建平 → 李伟强 / liweiqiang
UPDATE sys_employee SET emp_name='李峰鹏', email='lifengpeng@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100126; -- 王建东 → 李峰鹏
UPDATE sys_user SET user_name='lifengpeng', real_name='李峰鹏', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100126; -- 王建东 → 李峰鹏 / lifengpeng
UPDATE sys_employee SET emp_name='李婷英', email='litingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100127; -- 王静敏 → 李婷英
UPDATE sys_user SET user_name='litingying', real_name='李婷英', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100127; -- 王静敏 → 李婷英 / litingying
UPDATE sys_employee SET emp_name='李颖倩', email='liyingqian@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100128; -- 王静丽 → 李颖倩
UPDATE sys_user SET user_name='liyingqian', real_name='李颖倩', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100128; -- 王静丽 → 李颖倩 / liyingqian
UPDATE sys_employee SET emp_name='张悦珍', email='zhangyuezhen@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100129; -- 王静娟 → 张悦珍
UPDATE sys_user SET user_name='zhangyuezhen', real_name='张悦珍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100129; -- 王静娟 → 张悦珍 / zhangyuezhen
UPDATE sys_employee SET emp_name='张雅嘉', email='zhangyajia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100130; -- 王静艳 → 张雅嘉
UPDATE sys_user SET user_name='zhangyajia', real_name='张雅嘉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100130; -- 王静艳 → 张雅嘉 / zhangyajia
UPDATE sys_employee SET emp_name='张月清', email='zhangyueqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100131; -- 王静芳 → 张月清
UPDATE sys_user SET user_name='zhangyueqing', real_name='张月清', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100131; -- 王静芳 → 张月清 / zhangyueqing
UPDATE sys_employee SET emp_name='张丽芳', email='zhanglifang@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100132; -- 王静萍 → 张丽芳
UPDATE sys_user SET user_name='zhanglifang', real_name='张丽芳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100132; -- 王静萍 → 张丽芳 / zhanglifang
UPDATE sys_employee SET emp_name='张霞雪', email='zhangxiaxue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100133; -- 王静玲 → 张霞雪
UPDATE sys_user SET user_name='zhangxiaxue', real_name='张霞雪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100133; -- 王静玲 → 张霞雪 / zhangxiaxue
UPDATE sys_employee SET emp_name='张雪怡', email='zhangxueyi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100134; -- 王静燕 → 张雪怡
UPDATE sys_user SET user_name='zhangxueyi', real_name='张雪怡', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100134; -- 王静燕 → 张雪怡 / zhangxueyi
UPDATE sys_employee SET emp_name='张洁琳', email='zhangjielin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100135; -- 王静霞 → 张洁琳
UPDATE sys_user SET user_name='zhangjielin', real_name='张洁琳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100135; -- 王静霞 → 张洁琳 / zhangjielin
UPDATE sys_employee SET emp_name='张妍静', email='zhangyanjing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100136; -- 王静红 → 张妍静
UPDATE sys_user SET user_name='zhangyanjing', real_name='张妍静', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100136; -- 王静红 → 张妍静 / zhangyanjing
UPDATE sys_employee SET emp_name='张琪琴', email='zhangqiqin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100137; -- 王静梅 → 张琪琴
UPDATE sys_user SET user_name='zhangqiqin', real_name='张琪琴', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100137; -- 王静梅 → 张琪琴 / zhangqiqin
UPDATE sys_employee SET emp_name='张凯志', email='zhangkaizhi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100138; -- 王建林 → 张凯志
UPDATE sys_user SET user_name='zhangkaizhi', real_name='张凯志', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100138; -- 王建林 → 张凯志 / zhangkaizhi
UPDATE sys_employee SET emp_name='张娟语', email='zhangjuanyu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100139; -- 王静琴 → 张娟语
UPDATE sys_user SET user_name='zhangjuanyu', real_name='张娟语', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100139; -- 王静琴 → 张娟语 / zhangjuanyu
UPDATE sys_employee SET emp_name='张红秀', email='zhanghongxiu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100140; -- 王静慧 → 张红秀
UPDATE sys_user SET user_name='zhanghongxiu', real_name='张红秀', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100140; -- 王静慧 → 张红秀 / zhanghongxiu
UPDATE sys_employee SET emp_name='张珍慧', email='zhangzhenhui@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100141; -- 王静巧 → 张珍慧
UPDATE sys_user SET user_name='zhangzhenhui', real_name='张珍慧', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100141; -- 王静巧 → 张珍慧 / zhangzhenhui
UPDATE sys_employee SET emp_name='张莉兰', email='zhanglilan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100142; -- 王静娥 → 张莉兰
UPDATE sys_user SET user_name='zhanglilan', real_name='张莉兰', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100142; -- 王静娥 → 张莉兰 / zhanglilan
UPDATE sys_employee SET emp_name='张嘉妍', email='zhangjiayan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100143; -- 王静娣 → 张嘉妍
UPDATE sys_user SET user_name='zhangjiayan', real_name='张嘉妍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100143; -- 王静娣 → 张嘉妍 / zhangjiayan
UPDATE sys_employee SET emp_name='张琳洁', email='zhanglinjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100144; -- 王静倩 → 张琳洁
UPDATE sys_user SET user_name='zhanglinjie', real_name='张琳洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100144; -- 王静倩 → 张琳洁 / zhanglinjie
UPDATE sys_employee SET emp_name='张秀艳', email='zhangxiuyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100145; -- 王静婷 → 张秀艳
UPDATE sys_user SET user_name='zhangxiuyan', real_name='张秀艳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100145; -- 王静婷 → 张秀艳 / zhangxiuyan
UPDATE sys_employee SET emp_name='张艳婷', email='zhangyanting@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100146; -- 王静雪 → 张艳婷
UPDATE sys_user SET user_name='zhangyanting', real_name='张艳婷', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100146; -- 王静雪 → 张艳婷 / zhangyanting
UPDATE sys_employee SET emp_name='张梅媛', email='zhangmeiyuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100147; -- 王静丹 → 张梅媛
UPDATE sys_user SET user_name='zhangmeiyuan', real_name='张梅媛', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100147; -- 王静丹 → 张梅媛 / zhangmeiyuan
UPDATE sys_employee SET emp_name='张青琪', email='zhangqingqi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100148; -- 王静青 → 张青琪
UPDATE sys_user SET user_name='zhangqingqi', real_name='张青琪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100148; -- 王静青 → 张青琪 / zhangqingqi
UPDATE sys_employee SET emp_name='张颖敏', email='zhangyingmin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100149; -- 王静兰 → 张颖敏
UPDATE sys_user SET user_name='zhangyingmin', real_name='张颖敏', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100149; -- 王静兰 → 张颖敏 / zhangyingmin
UPDATE sys_employee SET emp_name='张宁梅', email='zhangningmei@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100150; -- 王静珍 → 张宁梅
UPDATE sys_user SET user_name='zhangningmei', real_name='张宁梅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100150; -- 王静珍 → 张宁梅 / zhangningmei
UPDATE sys_employee SET emp_name='张佳蓉', email='zhangjiarong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100151; -- 王静珠 → 张佳蓉
UPDATE sys_user SET user_name='zhangjiarong', real_name='张佳蓉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100151; -- 王静珠 → 张佳蓉 / zhangjiarong
UPDATE sys_employee SET emp_name='张英思', email='zhangyingsi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100152; -- 王静云 → 张英思
UPDATE sys_user SET user_name='zhangyingsi', real_name='张英思', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100152; -- 王静云 → 张英思 / zhangyingsi
UPDATE sys_employee SET emp_name='张芳春', email='zhangfangchun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100153; -- 王静飞 → 张芳春
UPDATE sys_user SET user_name='zhangfangchun', real_name='张芳春', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100153; -- 王静飞 → 张芳春 / zhangfangchun
UPDATE sys_employee SET emp_name='张琴玲', email='zhangqinling@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100154; -- 王丽秀 → 张琴玲
UPDATE sys_user SET user_name='zhangqinling', real_name='张琴玲', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100154; -- 王丽秀 → 张琴玲 / zhangqinling
UPDATE sys_employee SET emp_name='张兰青', email='zhanglanqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100155; -- 王丽英 → 张兰青
UPDATE sys_user SET user_name='zhanglanqing', real_name='张兰青', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100155; -- 王丽英 → 张兰青 / zhanglanqing
UPDATE sys_employee SET emp_name='张媛悦', email='zhangyuanyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100156; -- 王丽华 → 张媛悦
UPDATE sys_user SET user_name='zhangyuanyue', real_name='张媛悦', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100156; -- 王丽华 → 张媛悦 / zhangyuanyue
UPDATE sys_employee SET emp_name='张思鑫', email='zhangsixin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100157; -- 王丽敏 → 张思鑫
UPDATE sys_user SET user_name='zhangsixin', real_name='张思鑫', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100157; -- 王丽敏 → 张思鑫 / zhangsixin
UPDATE sys_employee SET emp_name='张鑫娟', email='zhangxinjuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100158; -- 王丽静 → 张鑫娟
UPDATE sys_user SET user_name='zhangxinjuan', real_name='张鑫娟', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100158; -- 王丽静 → 张鑫娟 / zhangxinjuan
UPDATE sys_employee SET emp_name='张华倩', email='zhanghuaqian@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100159; -- 王丽娟 → 张华倩
UPDATE sys_user SET user_name='zhanghuaqian', real_name='张华倩', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100159; -- 王丽娟 → 张华倩 / zhanghuaqian
UPDATE sys_employee SET emp_name='张萍颖', email='zhangpingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100160; -- 王丽艳 → 张萍颖
UPDATE sys_user SET user_name='zhangpingying', real_name='张萍颖', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100160; -- 王丽艳 → 张萍颖 / zhangpingying
UPDATE sys_employee SET emp_name='张慧雅', email='zhanghuiya@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100161; -- 王丽芳 → 张慧雅
UPDATE sys_user SET user_name='zhanghuiya', real_name='张慧雅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100161; -- 王丽芳 → 张慧雅 / zhanghuiya
UPDATE sys_employee SET emp_name='张珍华', email='zhangzhenhua@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100162; -- 王丽萍 → 张珍华
UPDATE sys_user SET user_name='zhangzhenhua', real_name='张珍华', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100162; -- 王丽萍 → 张珍华 / zhangzhenhua
UPDATE sys_employee SET emp_name='张怡红', email='zhangyihong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100163; -- 王丽玲 → 张怡红
UPDATE sys_user SET user_name='zhangyihong', real_name='张怡红', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100163; -- 王丽玲 → 张怡红 / zhangyihong
UPDATE sys_employee SET emp_name='张语云', email='zhangyuyun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100164; -- 王丽燕 → 张语云
UPDATE sys_user SET user_name='zhangyuyun', real_name='张语云', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100164; -- 王丽燕 → 张语云 / zhangyuyun
UPDATE sys_employee SET emp_name='张洁宁', email='zhangjiening@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100165; -- 王丽霞 → 张洁宁
UPDATE sys_user SET user_name='zhangjiening', real_name='张洁宁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100165; -- 王丽霞 → 张洁宁 / zhangjiening
UPDATE sys_employee SET emp_name='张敏月', email='zhangminyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100166; -- 王丽红 → 张敏月
UPDATE sys_user SET user_name='zhangminyue', real_name='张敏月', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100166; -- 王丽红 → 张敏月 / zhangminyue
UPDATE sys_employee SET emp_name='张玲萍', email='zhanglingping@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100167; -- 王丽梅 → 张玲萍
UPDATE sys_user SET user_name='zhanglingping', real_name='张玲萍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100167; -- 王丽梅 → 张玲萍 / zhanglingping
UPDATE sys_employee SET emp_name='张倩丹', email='zhangqiandan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100168; -- 王丽琴 → 张倩丹
UPDATE sys_user SET user_name='zhangqiandan', real_name='张倩丹', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100168; -- 王丽琴 → 张倩丹 / zhangqiandan
UPDATE sys_employee SET emp_name='张云欣', email='zhangyunxin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100169; -- 王丽慧 → 张云欣
UPDATE sys_user SET user_name='zhangyunxin', real_name='张云欣', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100169; -- 王丽慧 → 张云欣 / zhangyunxin
UPDATE sys_employee SET emp_name='张欣佳', email='zhangxinjia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100170; -- 王丽巧 → 张欣佳
UPDATE sys_user SET user_name='zhangxinjia', real_name='张欣佳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100170; -- 王丽巧 → 张欣佳 / zhangxinjia
UPDATE sys_employee SET emp_name='张舒丽', email='zhangshuli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100171; -- 王丽娥 → 张舒丽
UPDATE sys_user SET user_name='zhangshuli', real_name='张舒丽', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100171; -- 王丽娥 → 张舒丽 / zhangshuli
UPDATE sys_employee SET emp_name='张清慧', email='zhangqinghui@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100172; -- 王丽娣 → 张清慧
UPDATE sys_user SET user_name='zhangqinghui', real_name='张清慧', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100172; -- 王丽娣 → 张清慧 / zhangqinghui
UPDATE sys_employee SET emp_name='张静莉', email='zhangjingli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100173; -- 王丽倩 → 张静莉
UPDATE sys_user SET user_name='zhangjingli', real_name='张静莉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100173; -- 王丽倩 → 张静莉 / zhangjingli
UPDATE sys_employee SET emp_name='张燕舒', email='zhangyanshu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100174; -- 王丽婷 → 张燕舒
UPDATE sys_user SET user_name='zhangyanshu', real_name='张燕舒', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100174; -- 王丽婷 → 张燕舒 / zhangyanshu
UPDATE sys_employee SET emp_name='张婷英', email='zhangtingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100175; -- 王丽雪 → 张婷英
UPDATE sys_user SET user_name='zhangtingying', real_name='张婷英', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100175; -- 王丽雪 → 张婷英 / zhangtingying
UPDATE sys_employee SET emp_name='张蓉霞', email='zhangrongxia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100176; -- 王丽丹 → 张蓉霞
UPDATE sys_user SET user_name='zhangrongxia', real_name='张蓉霞', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100176; -- 王丽丹 → 张蓉霞 / zhangrongxia
UPDATE sys_employee SET emp_name='张宁颖', email='zhangningying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100177; -- 王丽青 → 张宁颖
UPDATE sys_user SET user_name='zhangningying', real_name='张宁颖', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100177; -- 王丽青 → 张宁颖 / zhangningying
UPDATE sys_employee SET emp_name='张佳雅', email='zhangjiaya@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100178; -- 王丽兰 → 张佳雅
UPDATE sys_user SET user_name='zhangjiaya', real_name='张佳雅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100178; -- 王丽兰 → 张佳雅 / zhangjiaya
UPDATE sys_employee SET emp_name='张英华', email='zhangyinghua@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100179; -- 王丽珍 → 张英华
UPDATE sys_user SET user_name='zhangyinghua', real_name='张英华', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100179; -- 王丽珍 → 张英华 / zhangyinghua
UPDATE sys_employee SET emp_name='刘丽芳', email='liulifang@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100180; -- 王丽珠 → 刘丽芳
UPDATE sys_user SET user_name='liulifang', real_name='刘丽芳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100180; -- 王丽珠 → 刘丽芳 / liulifang
UPDATE sys_employee SET emp_name='刘霞雪', email='liuxiaxue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100181; -- 王丽云 → 刘霞雪
UPDATE sys_user SET user_name='liuxiaxue', real_name='刘霞雪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100181; -- 王丽云 → 刘霞雪 / liuxiaxue
UPDATE sys_employee SET emp_name='刘雪怡', email='liuxueyi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100182; -- 王丽飞 → 刘雪怡
UPDATE sys_user SET user_name='liuxueyi', real_name='刘雪怡', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100182; -- 王丽飞 → 刘雪怡 / liuxueyi
UPDATE sys_employee SET emp_name='刘洁琳', email='liujielin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100183; -- 王娟秀 → 刘洁琳
UPDATE sys_user SET user_name='liujielin', real_name='刘洁琳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100183; -- 王娟秀 → 刘洁琳 / liujielin
UPDATE sys_employee SET emp_name='刘妍静', email='liuyanjing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100184; -- 王娟英 → 刘妍静
UPDATE sys_user SET user_name='liuyanjing', real_name='刘妍静', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100184; -- 王娟英 → 刘妍静 / liuyanjing
UPDATE sys_employee SET emp_name='刘琪琴', email='liuqiqin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100185; -- 王娟华 → 刘琪琴
UPDATE sys_user SET user_name='liuqiqin', real_name='刘琪琴', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100185; -- 王娟华 → 刘琪琴 / liuqiqin
UPDATE sys_employee SET emp_name='刘春洁', email='liuchunjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100186; -- 王娟敏 → 刘春洁
UPDATE sys_user SET user_name='liuchunjie', real_name='刘春洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100186; -- 王娟敏 → 刘春洁 / liuchunjie
UPDATE sys_employee SET emp_name='刘娟语', email='liujuanyu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100187; -- 王娟静 → 刘娟语
UPDATE sys_user SET user_name='liujuanyu', real_name='刘娟语', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100187; -- 王娟静 → 刘娟语 / liujuanyu
UPDATE sys_employee SET emp_name='刘红秀', email='liuhongxiu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100188; -- 王娟丽 → 刘红秀
UPDATE sys_user SET user_name='liuhongxiu', real_name='刘红秀', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100188; -- 王娟丽 → 刘红秀 / liuhongxiu
UPDATE sys_employee SET emp_name='刘丹燕', email='liudanyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100189; -- 王娟艳 → 刘丹燕
UPDATE sys_user SET user_name='liudanyan', real_name='刘丹燕', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100189; -- 王娟艳 → 刘丹燕 / liudanyan
UPDATE sys_employee SET emp_name='刘莉兰', email='liulilan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100190; -- 王娟芳 → 刘莉兰
UPDATE sys_user SET user_name='liulilan', real_name='刘莉兰', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100190; -- 王娟芳 → 刘莉兰 / liulilan
UPDATE sys_employee SET emp_name='刘嘉妍', email='liujiayan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100191; -- 王娟萍 → 刘嘉妍
UPDATE sys_user SET user_name='liujiayan', real_name='刘嘉妍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100191; -- 王娟萍 → 刘嘉妍 / liujiayan
UPDATE sys_employee SET emp_name='刘琳洁', email='liulinjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100192; -- 王娟玲 → 刘琳洁
UPDATE sys_user SET user_name='liulinjie', real_name='刘琳洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100192; -- 王娟玲 → 刘琳洁 / liulinjie
UPDATE sys_employee SET emp_name='刘秀艳', email='liuxiuyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100193; -- 王娟燕 → 刘秀艳
UPDATE sys_user SET user_name='liuxiuyan', real_name='刘秀艳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100193; -- 王娟燕 → 刘秀艳 / liuxiuyan
UPDATE sys_employee SET emp_name='刘艳婷', email='liuyanting@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100194; -- 王娟霞 → 刘艳婷
UPDATE sys_user SET user_name='liuyanting', real_name='刘艳婷', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100194; -- 王娟霞 → 刘艳婷 / liuyanting
UPDATE sys_employee SET emp_name='刘梅媛', email='liumeiyuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100195; -- 王娟红 → 刘梅媛
UPDATE sys_user SET user_name='liumeiyuan', real_name='刘梅媛', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100195; -- 王娟红 → 刘梅媛 / liumeiyuan
UPDATE sys_employee SET emp_name='刘青琪', email='liuqingqi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100196; -- 王娟梅 → 刘青琪
UPDATE sys_user SET user_name='liuqingqi', real_name='刘青琪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100196; -- 王娟梅 → 刘青琪 / liuqingqi
UPDATE sys_employee SET emp_name='刘颖敏', email='liuyingmin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100197; -- 王娟琴 → 刘颖敏
UPDATE sys_user SET user_name='liuyingmin', real_name='刘颖敏', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100197; -- 王娟琴 → 刘颖敏 / liuyingmin
UPDATE sys_employee SET emp_name='刘宁梅', email='liuningmei@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100198; -- 王娟慧 → 刘宁梅
UPDATE sys_user SET user_name='liuningmei', real_name='刘宁梅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100198; -- 王娟慧 → 刘宁梅 / liuningmei
UPDATE sys_employee SET emp_name='刘佳蓉', email='liujiarong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100199; -- 王娟巧 → 刘佳蓉
UPDATE sys_user SET user_name='liujiarong', real_name='刘佳蓉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100199; -- 王娟巧 → 刘佳蓉 / liujiarong
UPDATE sys_employee SET emp_name='刘英思', email='liuyingsi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100200; -- 王娟娥 → 刘英思
UPDATE sys_user SET user_name='liuyingsi', real_name='刘英思', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100200; -- 王娟娥 → 刘英思 / liuyingsi
UPDATE sys_employee SET emp_name='刘芳春', email='liufangchun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100201; -- 王秀秀 → 刘芳春
UPDATE sys_user SET user_name='liufangchun', real_name='刘芳春', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100201; -- 王秀秀 → 刘芳春 / liufangchun
UPDATE sys_employee SET emp_name='刘琴玲', email='liuqinling@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100202; -- 黄梅娟 → 刘琴玲
UPDATE sys_user SET user_name='liuqinling', real_name='刘琴玲', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100202; -- 黄梅娟 → 刘琴玲 / liuqinling
UPDATE sys_employee SET emp_name='刘兰青', email='liulanqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100203; -- 胡蓉燕 → 刘兰青
UPDATE sys_user SET user_name='liulanqing', real_name='刘兰青', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100203; -- 胡蓉燕 → 刘兰青 / liulanqing
UPDATE sys_employee SET emp_name='刘媛悦', email='liuyuanyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100204; -- 梁玲慧 → 刘媛悦
UPDATE sys_user SET user_name='liuyuanyue', real_name='刘媛悦', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100204; -- 梁玲慧 → 刘媛悦 / liuyuanyue
UPDATE sys_employee SET emp_name='刘思鑫', email='liusixin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100205; -- 彭兰丹 → 刘思鑫
UPDATE sys_user SET user_name='liusixin', real_name='刘思鑫', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100205; -- 彭兰丹 → 刘思鑫 / liusixin
UPDATE sys_employee SET emp_name='刘鑫娟', email='liuxinjuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100206; -- 杜娟飞 → 刘鑫娟
UPDATE sys_user SET user_name='liuxinjuan', real_name='刘鑫娟', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100206; -- 杜娟飞 → 刘鑫娟 / liuxinjuan
UPDATE sys_employee SET emp_name='刘华倩', email='liuhuaqian@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100207; -- 姚婷秀 → 刘华倩
UPDATE sys_user SET user_name='liuhuaqian', real_name='刘华倩', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100207; -- 姚婷秀 → 刘华倩 / liuhuaqian
UPDATE sys_employee SET emp_name='刘萍颖', email='liupingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100208; -- 范英娟 → 刘萍颖
UPDATE sys_user SET user_name='liupingying', real_name='刘萍颖', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100208; -- 范英娟 → 刘萍颖 / liupingying
UPDATE sys_employee SET emp_name='刘慧雅', email='liuhuiya@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100209; -- 张琴燕 → 刘慧雅
UPDATE sys_user SET user_name='liuhuiya', real_name='刘慧雅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100209; -- 张琴燕 → 刘慧雅 / liuhuiya
UPDATE sys_employee SET emp_name='刘珍华', email='liuzhenhua@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100210; -- 徐秀巧 → 刘珍华
UPDATE sys_user SET user_name='liuzhenhua', real_name='刘珍华', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100210; -- 徐秀巧 → 刘珍华 / liuzhenhua
UPDATE sys_employee SET emp_name='刘怡红', email='liuyihong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100211; -- 何燕丹 → 刘怡红
UPDATE sys_user SET user_name='liuyihong', real_name='刘怡红', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100211; -- 何燕丹 → 刘怡红 / liuyihong
UPDATE sys_employee SET emp_name='刘语云', email='liuyuyun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100212; -- 唐珍飞 → 刘语云
UPDATE sys_user SET user_name='liuyuyun', real_name='刘语云', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100212; -- 唐珍飞 → 刘语云 / liuyuyun
UPDATE sys_employee SET emp_name='刘洁宁', email='liujiening@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100213; -- 潘艳秀 → 刘洁宁
UPDATE sys_user SET user_name='liujiening', real_name='刘洁宁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100213; -- 潘艳秀 → 刘洁宁 / liujiening
UPDATE sys_employee SET emp_name='刘敏月', email='liuminyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100214; -- 魏雪娟 → 刘敏月
UPDATE sys_user SET user_name='liuminyue', real_name='刘敏月', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100214; -- 魏雪娟 → 刘敏月 / liuminyue
UPDATE sys_employee SET emp_name='刘玲萍', email='liulingping@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100215; -- 姜敏燕 → 刘玲萍
UPDATE sys_user SET user_name='liulingping', real_name='刘玲萍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100215; -- 姜敏燕 → 刘玲萍 / liulingping
UPDATE sys_employee SET emp_name='刘倩丹', email='liuqiandan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100216; -- 石慧慧 → 刘倩丹
UPDATE sys_user SET user_name='liuqiandan', real_name='刘倩丹', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100216; -- 石慧慧 → 刘倩丹 / liuqiandan
UPDATE sys_employee SET emp_name='刘云欣', email='liuyunxin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100217; -- 陈莉丹 → 刘云欣
UPDATE sys_user SET user_name='liuyunxin', real_name='刘云欣', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100217; -- 陈莉丹 → 刘云欣 / liuyunxin
UPDATE sys_employee SET emp_name='刘欣佳', email='liuxinjia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100218; -- 孙霞飞 → 刘欣佳
UPDATE sys_user SET user_name='liuxinjia', real_name='刘欣佳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100218; -- 孙霞飞 → 刘欣佳 / liuxinjia
UPDATE sys_employee SET emp_name='刘舒丽', email='liushuli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100219; -- 林云秀 → 刘舒丽
UPDATE sys_user SET user_name='liushuli', real_name='刘舒丽', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100219; -- 林云秀 → 刘舒丽 / liushuli
UPDATE sys_employee SET emp_name='陈清慧', email='chenqinghui@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100220; -- 曹芳娟 → 陈清慧
UPDATE sys_user SET user_name='chenqinghui', real_name='陈清慧', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100220; -- 曹芳娟 → 陈清慧 / chenqinghui
UPDATE sys_employee SET emp_name='陈静莉', email='chenjingli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100221; -- 董丹燕 → 陈静莉
UPDATE sys_user SET user_name='chenjingli', real_name='陈静莉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100221; -- 董丹燕 → 陈静莉 / chenjingli
UPDATE sys_employee SET emp_name='陈燕舒', email='chenyanshu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100222; -- 丁静慧 → 陈燕舒
UPDATE sys_user SET user_name='chenyanshu', real_name='陈燕舒', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100222; -- 丁静慧 → 陈燕舒 / chenyanshu
UPDATE sys_employee SET emp_name='陈婷英', email='chentingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100223; -- 钟巧丹 → 陈婷英
UPDATE sys_user SET user_name='chentingying', real_name='陈婷英', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100223; -- 钟巧丹 → 陈婷英 / chentingying
UPDATE sys_employee SET emp_name='陈蓉霞', email='chenrongxia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100224; -- 贾颖飞 → 陈蓉霞
UPDATE sys_user SET user_name='chenrongxia', real_name='陈蓉霞', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100224; -- 贾颖飞 → 陈蓉霞 / chenrongxia
UPDATE sys_employee SET emp_name='陈悦珍', email='chenyuezhen@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100225; -- 赵红秀 → 陈悦珍
UPDATE sys_user SET user_name='chenyuezhen', real_name='陈悦珍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100225; -- 赵红秀 → 陈悦珍 / chenyuezhen
UPDATE sys_employee SET emp_name='陈雅嘉', email='chenyajia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100226; -- 朱飞娟 → 陈雅嘉
UPDATE sys_user SET user_name='chenyajia', real_name='陈雅嘉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100226; -- 朱飞娟 → 陈雅嘉 / chenyajia
UPDATE sys_employee SET emp_name='陈月清', email='chenyueqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100227; -- 郑萍燕 → 陈月清
UPDATE sys_user SET user_name='chenyueqing', real_name='陈月清', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100227; -- 郑萍燕 → 陈月清 / chenyueqing
UPDATE sys_employee SET emp_name='陈丽芳', email='chenlifang@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100228; -- 冯青慧 → 陈丽芳
UPDATE sys_user SET user_name='chenlifang', real_name='陈丽芳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100228; -- 冯青慧 → 陈丽芳 / chenlifang
UPDATE sys_employee SET emp_name='陈霞雪', email='chenxiaxue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100229; -- 蒋丽丹 → 陈霞雪
UPDATE sys_user SET user_name='chenxiaxue', real_name='陈霞雪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100229; -- 蒋丽丹 → 陈霞雪 / chenxiaxue
UPDATE sys_employee SET emp_name='陈兰宁', email='chenlanning@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100230; -- 沈倩飞 → 陈兰宁
UPDATE sys_user SET user_name='chenlanning', real_name='陈兰宁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100230; -- 沈倩飞 → 陈兰宁 / chenlanning
UPDATE sys_employee SET emp_name='陈洁琳', email='chenjielin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100231; -- 陆秀秀 → 陈洁琳
UPDATE sys_user SET user_name='chenjielin', real_name='陈洁琳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100231; -- 陆秀秀 → 陈洁琳 / chenjielin
UPDATE sys_employee SET emp_name='陈妍静', email='chenyanjing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100232; -- 李梅娟 → 陈妍静
UPDATE sys_user SET user_name='chenyanjing', real_name='陈妍静', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100232; -- 李梅娟 → 陈妍静 / chenyanjing
UPDATE sys_employee SET emp_name='陈琪琴', email='chenqiqin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100233; -- 周蓉燕 → 陈琪琴
UPDATE sys_user SET user_name='chenqiqin', real_name='陈琪琴', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100233; -- 周蓉燕 → 陈琪琴 / chenqiqin
UPDATE sys_employee SET emp_name='陈春洁', email='chenchunjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100234; -- 郭玲慧 → 陈春洁
UPDATE sys_user SET user_name='chenchunjie', real_name='陈春洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100234; -- 郭玲慧 → 陈春洁 / chenchunjie
UPDATE sys_employee SET emp_name='陈娟语', email='chenjuanyu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100235; -- 谢兰丹 → 陈娟语
UPDATE sys_user SET user_name='chenjuanyu', real_name='陈娟语', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100235; -- 谢兰丹 → 陈娟语 / chenjuanyu
UPDATE sys_employee SET emp_name='陈红秀', email='chenhongxiu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100236; -- 蔡娟飞 → 陈红秀
UPDATE sys_user SET user_name='chenhongxiu', real_name='陈红秀', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100236; -- 蔡娟飞 → 陈红秀 / chenhongxiu
UPDATE sys_employee SET emp_name='陈丹燕', email='chendanyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100237; -- 苏婷秀 → 陈丹燕
UPDATE sys_user SET user_name='chendanyan', real_name='陈丹燕', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100237; -- 苏婷秀 → 陈丹燕 / chendanyan
UPDATE sys_employee SET emp_name='陈莉兰', email='chenlilan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100238; -- 卢英娟 → 陈莉兰
UPDATE sys_user SET user_name='chenlilan', real_name='陈莉兰', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100238; -- 卢英娟 → 陈莉兰 / chenlilan
UPDATE sys_employee SET emp_name='陈嘉妍', email='chenjiayan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100239; -- 金琴燕 → 陈嘉妍
UPDATE sys_user SET user_name='chenjiayan', real_name='陈嘉妍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100239; -- 金琴燕 → 陈嘉妍 / chenjiayan
UPDATE sys_employee SET emp_name='陈琳洁', email='chenlinjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100240; -- 刘洁慧 → 陈琳洁
UPDATE sys_user SET user_name='chenlinjie', real_name='陈琳洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100240; -- 刘洁慧 → 陈琳洁 / chenlinjie
UPDATE sys_employee SET emp_name='陈秀艳', email='chenxiuyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100241; -- 徐燕丹 → 陈秀艳
UPDATE sys_user SET user_name='chenxiuyan', real_name='陈秀艳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100241; -- 徐燕丹 → 陈秀艳 / chenxiuyan
UPDATE sys_employee SET emp_name='陈艳婷', email='chenyanting@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100242; -- 高珍飞 → 陈艳婷
UPDATE sys_user SET user_name='chenyanting', real_name='陈艳婷', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100242; -- 高珍飞 → 陈艳婷 / chenyanting
UPDATE sys_employee SET emp_name='陈梅媛', email='chenmeiyuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100243; -- 韩艳秀 → 陈梅媛
UPDATE sys_user SET user_name='chenmeiyuan', real_name='陈梅媛', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100243; -- 韩艳秀 → 陈梅媛 / chenmeiyuan
UPDATE sys_employee SET emp_name='陈青琪', email='chenqingqi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100244; -- 田雪娟 → 陈青琪
UPDATE sys_user SET user_name='chenqingqi', real_name='陈青琪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100244; -- 田雪娟 → 陈青琪 / chenqingqi
UPDATE sys_employee SET emp_name='陈颖敏', email='chenyingmin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100245; -- 程敏燕 → 陈颖敏
UPDATE sys_user SET user_name='chenyingmin', real_name='陈颖敏', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100245; -- 程敏燕 → 陈颖敏 / chenyingmin
UPDATE sys_employee SET emp_name='陈宁梅', email='chenningmei@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100246; -- 崔慧慧 → 陈宁梅
UPDATE sys_user SET user_name='chenningmei', real_name='陈宁梅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100246; -- 崔慧慧 → 陈宁梅 / chenningmei
UPDATE sys_employee SET emp_name='陈佳蓉', email='chenjiarong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100247; -- 廖莉丹 → 陈佳蓉
UPDATE sys_user SET user_name='chenjiarong', real_name='陈佳蓉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100247; -- 廖莉丹 → 陈佳蓉 / chenjiarong
UPDATE sys_employee SET emp_name='陈英思', email='chenyingsi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100248; -- 杨霞飞 → 陈英思
UPDATE sys_user SET user_name='chenyingsi', real_name='陈英思', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100248; -- 杨霞飞 → 陈英思 / chenyingsi
UPDATE sys_employee SET emp_name='陈芳春', email='chenfangchun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100249; -- 马云秀 → 陈芳春
UPDATE sys_user SET user_name='chenfangchun', real_name='陈芳春', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100249; -- 马云秀 → 陈芳春 / chenfangchun
UPDATE sys_employee SET emp_name='陈琴玲', email='chenqinling@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100250; -- 罗芳娟 → 陈琴玲
UPDATE sys_user SET user_name='chenqinling', real_name='陈琴玲', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100250; -- 罗芳娟 → 陈琴玲 / chenqinling
UPDATE sys_employee SET emp_name='杨兰青', email='yanglanqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100251; -- 邓丹燕 → 杨兰青
UPDATE sys_user SET user_name='yanglanqing', real_name='杨兰青', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100251; -- 邓丹燕 → 杨兰青 / yanglanqing
UPDATE sys_employee SET emp_name='杨媛悦', email='yangyuanyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100252; -- 袁静慧 → 杨媛悦
UPDATE sys_user SET user_name='yangyuanyue', real_name='杨媛悦', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100252; -- 袁静慧 → 杨媛悦 / yangyuanyue
UPDATE sys_employee SET emp_name='杨思鑫', email='yangsixin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100253; -- 任巧丹 → 杨思鑫
UPDATE sys_user SET user_name='yangsixin', real_name='杨思鑫', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100253; -- 任巧丹 → 杨思鑫 / yangsixin
UPDATE sys_employee SET emp_name='杨鑫娟', email='yangxinjuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100254; -- 谭颖飞 → 杨鑫娟
UPDATE sys_user SET user_name='yangxinjuan', real_name='杨鑫娟', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100254; -- 谭颖飞 → 杨鑫娟 / yangxinjuan
UPDATE sys_employee SET emp_name='杨华倩', email='yanghuaqian@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100255; -- 王红秀 → 杨华倩
UPDATE sys_user SET user_name='yanghuaqian', real_name='杨华倩', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100255; -- 王红秀 → 杨华倩 / yanghuaqian
UPDATE sys_employee SET emp_name='杨萍颖', email='yangpingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100256; -- 黄飞娟 → 杨萍颖
UPDATE sys_user SET user_name='yangpingying', real_name='杨萍颖', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100256; -- 黄飞娟 → 杨萍颖 / yangpingying
UPDATE sys_employee SET emp_name='杨慧雅', email='yanghuiya@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100257; -- 胡萍燕 → 杨慧雅
UPDATE sys_user SET user_name='yanghuiya', real_name='杨慧雅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100257; -- 胡萍燕 → 杨慧雅 / yanghuiya
UPDATE sys_employee SET emp_name='杨珍华', email='yangzhenhua@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100258; -- 梁青慧 → 杨珍华
UPDATE sys_user SET user_name='yangzhenhua', real_name='杨珍华', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100258; -- 梁青慧 → 杨珍华 / yangzhenhua
UPDATE sys_employee SET emp_name='杨怡红', email='yangyihong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100259; -- 彭丽丹 → 杨怡红
UPDATE sys_user SET user_name='yangyihong', real_name='杨怡红', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100259; -- 彭丽丹 → 杨怡红 / yangyihong
UPDATE sys_employee SET emp_name='杨语云', email='yangyuyun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100260; -- 杜倩飞 → 杨语云
UPDATE sys_user SET user_name='yangyuyun', real_name='杨语云', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100260; -- 杜倩飞 → 杨语云 / yangyuyun
UPDATE sys_employee SET emp_name='杨洁宁', email='yangjiening@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100261; -- 姚秀秀 → 杨洁宁
UPDATE sys_user SET user_name='yangjiening', real_name='杨洁宁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100261; -- 姚秀秀 → 杨洁宁 / yangjiening
UPDATE sys_employee SET emp_name='杨敏月', email='yangminyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100262; -- 范梅娟 → 杨敏月
UPDATE sys_user SET user_name='yangminyue', real_name='杨敏月', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100262; -- 范梅娟 → 杨敏月 / yangminyue
UPDATE sys_employee SET emp_name='杨玲萍', email='yanglingping@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100263; -- 张蓉燕 → 杨玲萍
UPDATE sys_user SET user_name='yanglingping', real_name='杨玲萍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100263; -- 张蓉燕 → 杨玲萍 / yanglingping
UPDATE sys_employee SET emp_name='杨倩丹', email='yangqiandan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100264; -- 吴玲慧 → 杨倩丹
UPDATE sys_user SET user_name='yangqiandan', real_name='杨倩丹', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100264; -- 吴玲慧 → 杨倩丹 / yangqiandan
UPDATE sys_employee SET emp_name='杨云欣', email='yangyunxin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100265; -- 何兰丹 → 杨云欣
UPDATE sys_user SET user_name='yangyunxin', real_name='杨云欣', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100265; -- 何兰丹 → 杨云欣 / yangyunxin
UPDATE sys_employee SET emp_name='杨欣佳', email='yangxinjia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100266; -- 唐娟飞 → 杨欣佳
UPDATE sys_user SET user_name='yangxinjia', real_name='杨欣佳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100266; -- 唐娟飞 → 杨欣佳 / yangxinjia
UPDATE sys_employee SET emp_name='杨舒丽', email='yangshuli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100267; -- 潘婷秀 → 杨舒丽
UPDATE sys_user SET user_name='yangshuli', real_name='杨舒丽', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100267; -- 潘婷秀 → 杨舒丽 / yangshuli
UPDATE sys_employee SET emp_name='杨清慧', email='yangqinghui@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100268; -- 魏英娟 → 杨清慧
UPDATE sys_user SET user_name='yangqinghui', real_name='杨清慧', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100268; -- 魏英娟 → 杨清慧 / yangqinghui
UPDATE sys_employee SET emp_name='杨静莉', email='yangjingli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100269; -- 姜琴燕 → 杨静莉
UPDATE sys_user SET user_name='yangjingli', real_name='杨静莉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100269; -- 姜琴燕 → 杨静莉 / yangjingli
UPDATE sys_employee SET emp_name='杨燕舒', email='yangyanshu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100270; -- 石洁慧 → 杨燕舒
UPDATE sys_user SET user_name='yangyanshu', real_name='杨燕舒', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100270; -- 石洁慧 → 杨燕舒 / yangyanshu
UPDATE sys_employee SET emp_name='杨婷英', email='yangtingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100271; -- 陈燕丹 → 杨婷英
UPDATE sys_user SET user_name='yangtingying', real_name='杨婷英', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100271; -- 陈燕丹 → 杨婷英 / yangtingying
UPDATE sys_employee SET emp_name='杨蓉霞', email='yangrongxia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100272; -- 孙珍飞 → 杨蓉霞
UPDATE sys_user SET user_name='yangrongxia', real_name='杨蓉霞', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100272; -- 孙珍飞 → 杨蓉霞 / yangrongxia
UPDATE sys_employee SET emp_name='黄悦珍', email='huangyuezhen@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100273; -- 林艳秀 → 黄悦珍
UPDATE sys_user SET user_name='huangyuezhen', real_name='黄悦珍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100273; -- 林艳秀 → 黄悦珍 / huangyuezhen
UPDATE sys_employee SET emp_name='黄雅嘉', email='huangyajia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100274; -- 曹雪娟 → 黄雅嘉
UPDATE sys_user SET user_name='huangyajia', real_name='黄雅嘉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100274; -- 曹雪娟 → 黄雅嘉 / huangyajia
UPDATE sys_employee SET emp_name='黄月清', email='huangyueqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100275; -- 董敏燕 → 黄月清
UPDATE sys_user SET user_name='huangyueqing', real_name='黄月清', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100275; -- 董敏燕 → 黄月清 / huangyueqing
UPDATE sys_employee SET emp_name='黄丽芳', email='huanglifang@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100276; -- 丁慧慧 → 黄丽芳
UPDATE sys_user SET user_name='huanglifang', real_name='黄丽芳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100276; -- 丁慧慧 → 黄丽芳 / huanglifang
UPDATE sys_employee SET emp_name='黄霞雪', email='huangxiaxue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100277; -- 钟莉丹 → 黄霞雪
UPDATE sys_user SET user_name='huangxiaxue', real_name='黄霞雪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100277; -- 钟莉丹 → 黄霞雪 / huangxiaxue
UPDATE sys_employee SET emp_name='黄雪怡', email='huangxueyi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100278; -- 贾霞飞 → 黄雪怡
UPDATE sys_user SET user_name='huangxueyi', real_name='黄雪怡', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100278; -- 贾霞飞 → 黄雪怡 / huangxueyi
UPDATE sys_employee SET emp_name='黄洁琳', email='huangjielin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100279; -- 赵云秀 → 黄洁琳
UPDATE sys_user SET user_name='huangjielin', real_name='黄洁琳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100279; -- 赵云秀 → 黄洁琳 / huangjielin
UPDATE sys_employee SET emp_name='黄妍静', email='huangyanjing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100280; -- 朱芳娟 → 黄妍静
UPDATE sys_user SET user_name='huangyanjing', real_name='黄妍静', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100280; -- 朱芳娟 → 黄妍静 / huangyanjing
UPDATE sys_employee SET emp_name='黄琪琴', email='huangqiqin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100281; -- 郑丹燕 → 黄琪琴
UPDATE sys_user SET user_name='huangqiqin', real_name='黄琪琴', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100281; -- 郑丹燕 → 黄琪琴 / huangqiqin
UPDATE sys_employee SET emp_name='黄春洁', email='huangchunjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100282; -- 冯静慧 → 黄春洁
UPDATE sys_user SET user_name='huangchunjie', real_name='黄春洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100282; -- 冯静慧 → 黄春洁 / huangchunjie
UPDATE sys_employee SET emp_name='黄娟语', email='huangjuanyu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100283; -- 蒋巧丹 → 黄娟语
UPDATE sys_user SET user_name='huangjuanyu', real_name='黄娟语', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100283; -- 蒋巧丹 → 黄娟语 / huangjuanyu
UPDATE sys_employee SET emp_name='黄红秀', email='huanghongxiu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100284; -- 沈颖飞 → 黄红秀
UPDATE sys_user SET user_name='huanghongxiu', real_name='黄红秀', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100284; -- 沈颖飞 → 黄红秀 / huanghongxiu
UPDATE sys_employee SET emp_name='黄丹燕', email='huangdanyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100285; -- 陆红秀 → 黄丹燕
UPDATE sys_user SET user_name='huangdanyan', real_name='黄丹燕', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100285; -- 陆红秀 → 黄丹燕 / huangdanyan
UPDATE sys_employee SET emp_name='黄莉兰', email='huanglilan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100286; -- 李飞娟 → 黄莉兰
UPDATE sys_user SET user_name='huanglilan', real_name='黄莉兰', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100286; -- 李飞娟 → 黄莉兰 / huanglilan
UPDATE sys_employee SET emp_name='黄嘉妍', email='huangjiayan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100287; -- 周萍燕 → 黄嘉妍
UPDATE sys_user SET user_name='huangjiayan', real_name='黄嘉妍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100287; -- 周萍燕 → 黄嘉妍 / huangjiayan
UPDATE sys_employee SET emp_name='黄琳洁', email='huanglinjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100288; -- 郭青慧 → 黄琳洁
UPDATE sys_user SET user_name='huanglinjie', real_name='黄琳洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100288; -- 郭青慧 → 黄琳洁 / huanglinjie
UPDATE sys_employee SET emp_name='黄秀艳', email='huangxiuyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100289; -- 谢丽丹 → 黄秀艳
UPDATE sys_user SET user_name='huangxiuyan', real_name='黄秀艳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100289; -- 谢丽丹 → 黄秀艳 / huangxiuyan
UPDATE sys_employee SET emp_name='黄艳婷', email='huangyanting@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100290; -- 蔡倩飞 → 黄艳婷
UPDATE sys_user SET user_name='huangyanting', real_name='黄艳婷', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100290; -- 蔡倩飞 → 黄艳婷 / huangyanting
UPDATE sys_employee SET emp_name='黄梅媛', email='huangmeiyuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100291; -- 苏秀秀 → 黄梅媛
UPDATE sys_user SET user_name='huangmeiyuan', real_name='黄梅媛', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100291; -- 苏秀秀 → 黄梅媛 / huangmeiyuan
UPDATE sys_employee SET emp_name='黄青琪', email='huangqingqi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100292; -- 卢梅娟 → 黄青琪
UPDATE sys_user SET user_name='huangqingqi', real_name='黄青琪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100292; -- 卢梅娟 → 黄青琪 / huangqingqi
UPDATE sys_employee SET emp_name='黄颖敏', email='huangyingmin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100293; -- 金蓉燕 → 黄颖敏
UPDATE sys_user SET user_name='huangyingmin', real_name='黄颖敏', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100293; -- 金蓉燕 → 黄颖敏 / huangyingmin
UPDATE sys_employee SET emp_name='赵宁梅', email='zhaoningmei@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100294; -- 刘玲慧 → 赵宁梅
UPDATE sys_user SET user_name='zhaoningmei', real_name='赵宁梅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100294; -- 刘玲慧 → 赵宁梅 / zhaoningmei
UPDATE sys_employee SET emp_name='赵佳蓉', email='zhaojiarong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100295; -- 徐兰丹 → 赵佳蓉
UPDATE sys_user SET user_name='zhaojiarong', real_name='赵佳蓉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100295; -- 徐兰丹 → 赵佳蓉 / zhaojiarong
UPDATE sys_employee SET emp_name='赵英思', email='zhaoyingsi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100296; -- 高娟飞 → 赵英思
UPDATE sys_user SET user_name='zhaoyingsi', real_name='赵英思', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100296; -- 高娟飞 → 赵英思 / zhaoyingsi
UPDATE sys_employee SET emp_name='赵芳春', email='zhaofangchun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100297; -- 韩婷秀 → 赵芳春
UPDATE sys_user SET user_name='zhaofangchun', real_name='赵芳春', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100297; -- 韩婷秀 → 赵芳春 / zhaofangchun
UPDATE sys_employee SET emp_name='赵琴玲', email='zhaoqinling@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100298; -- 田英娟 → 赵琴玲
UPDATE sys_user SET user_name='zhaoqinling', real_name='赵琴玲', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100298; -- 田英娟 → 赵琴玲 / zhaoqinling
UPDATE sys_employee SET emp_name='赵兰青', email='zhaolanqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100299; -- 程琴燕 → 赵兰青
UPDATE sys_user SET user_name='zhaolanqing', real_name='赵兰青', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100299; -- 程琴燕 → 赵兰青 / zhaolanqing
UPDATE sys_employee SET emp_name='赵媛悦', email='zhaoyuanyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100300; -- 崔洁慧 → 赵媛悦
UPDATE sys_user SET user_name='zhaoyuanyue', real_name='赵媛悦', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100300; -- 崔洁慧 → 赵媛悦 / zhaoyuanyue
UPDATE sys_employee SET emp_name='赵思鑫', email='zhaosixin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100301; -- 廖燕丹 → 赵思鑫
UPDATE sys_user SET user_name='zhaosixin', real_name='赵思鑫', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100301; -- 廖燕丹 → 赵思鑫 / zhaosixin
UPDATE sys_employee SET emp_name='赵鑫娟', email='zhaoxinjuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100302; -- 杨珍飞 → 赵鑫娟
UPDATE sys_user SET user_name='zhaoxinjuan', real_name='赵鑫娟', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100302; -- 杨珍飞 → 赵鑫娟 / zhaoxinjuan
UPDATE sys_employee SET emp_name='赵华倩', email='zhaohuaqian@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100303; -- 马艳秀 → 赵华倩
UPDATE sys_user SET user_name='zhaohuaqian', real_name='赵华倩', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100303; -- 马艳秀 → 赵华倩 / zhaohuaqian
UPDATE sys_employee SET emp_name='赵萍颖', email='zhaopingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100304; -- 罗雪娟 → 赵萍颖
UPDATE sys_user SET user_name='zhaopingying', real_name='赵萍颖', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100304; -- 罗雪娟 → 赵萍颖 / zhaopingying
UPDATE sys_employee SET emp_name='赵慧雅', email='zhaohuiya@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100305; -- 邓敏燕 → 赵慧雅
UPDATE sys_user SET user_name='zhaohuiya', real_name='赵慧雅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100305; -- 邓敏燕 → 赵慧雅 / zhaohuiya
UPDATE sys_employee SET emp_name='赵珍华', email='zhaozhenhua@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100306; -- 袁慧慧 → 赵珍华
UPDATE sys_user SET user_name='zhaozhenhua', real_name='赵珍华', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100306; -- 袁慧慧 → 赵珍华 / zhaozhenhua
UPDATE sys_employee SET emp_name='赵怡红', email='zhaoyihong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100307; -- 任莉丹 → 赵怡红
UPDATE sys_user SET user_name='zhaoyihong', real_name='赵怡红', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100307; -- 任莉丹 → 赵怡红 / zhaoyihong
UPDATE sys_employee SET emp_name='赵语云', email='zhaoyuyun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100308; -- 谭霞飞 → 赵语云
UPDATE sys_user SET user_name='zhaoyuyun', real_name='赵语云', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100308; -- 谭霞飞 → 赵语云 / zhaoyuyun
UPDATE sys_employee SET emp_name='赵洁宁', email='zhaojiening@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100309; -- 王云秀 → 赵洁宁
UPDATE sys_user SET user_name='zhaojiening', real_name='赵洁宁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100309; -- 王云秀 → 赵洁宁 / zhaojiening
UPDATE sys_employee SET emp_name='赵敏月', email='zhaominyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100310; -- 黄芳娟 → 赵敏月
UPDATE sys_user SET user_name='zhaominyue', real_name='赵敏月', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100310; -- 黄芳娟 → 赵敏月 / zhaominyue
UPDATE sys_employee SET emp_name='赵玲萍', email='zhaolingping@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100311; -- 胡丹燕 → 赵玲萍
UPDATE sys_user SET user_name='zhaolingping', real_name='赵玲萍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100311; -- 胡丹燕 → 赵玲萍 / zhaolingping
UPDATE sys_employee SET emp_name='赵倩丹', email='zhaoqiandan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100312; -- 梁静慧 → 赵倩丹
UPDATE sys_user SET user_name='zhaoqiandan', real_name='赵倩丹', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100312; -- 梁静慧 → 赵倩丹 / zhaoqiandan
UPDATE sys_employee SET emp_name='赵云欣', email='zhaoyunxin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100313; -- 彭巧丹 → 赵云欣
UPDATE sys_user SET user_name='zhaoyunxin', real_name='赵云欣', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100313; -- 彭巧丹 → 赵云欣 / zhaoyunxin
UPDATE sys_employee SET emp_name='吴欣佳', email='wuxinjia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100314; -- 杜颖飞 → 吴欣佳
UPDATE sys_user SET user_name='wuxinjia', real_name='吴欣佳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100314; -- 杜颖飞 → 吴欣佳 / wuxinjia
UPDATE sys_employee SET emp_name='吴舒丽', email='wushuli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100315; -- 姚红秀 → 吴舒丽
UPDATE sys_user SET user_name='wushuli', real_name='吴舒丽', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100315; -- 姚红秀 → 吴舒丽 / wushuli
UPDATE sys_employee SET emp_name='吴秀青', email='wuxiuqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100316; -- 范飞娟 → 吴秀青
UPDATE sys_user SET user_name='wuxiuqing', real_name='吴秀青', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100316; -- 范飞娟 → 吴秀青 / wuxiuqing
UPDATE sys_employee SET emp_name='吴静莉', email='wujingli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100317; -- 张萍燕 → 吴静莉
UPDATE sys_user SET user_name='wujingli', real_name='吴静莉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100317; -- 张萍燕 → 吴静莉 / wujingli
UPDATE sys_employee SET emp_name='吴燕舒', email='wuyanshu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100318; -- 吴青慧 → 吴燕舒
UPDATE sys_user SET user_name='wuyanshu', real_name='吴燕舒', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100318; -- 吴青慧 → 吴燕舒 / wuyanshu
UPDATE sys_employee SET emp_name='吴婷英', email='wutingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100319; -- 何丽丹 → 吴婷英
UPDATE sys_user SET user_name='wutingying', real_name='吴婷英', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100319; -- 何丽丹 → 吴婷英 / wutingying
UPDATE sys_employee SET emp_name='吴蓉霞', email='wurongxia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100320; -- 唐倩飞 → 吴蓉霞
UPDATE sys_user SET user_name='wurongxia', real_name='吴蓉霞', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100320; -- 唐倩飞 → 吴蓉霞 / wurongxia
UPDATE sys_employee SET emp_name='吴悦珍', email='wuyuezhen@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100321; -- 潘秀秀 → 吴悦珍
UPDATE sys_user SET user_name='wuyuezhen', real_name='吴悦珍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100321; -- 潘秀秀 → 吴悦珍 / wuyuezhen
UPDATE sys_employee SET emp_name='吴雅嘉', email='wuyajia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100322; -- 魏梅娟 → 吴雅嘉
UPDATE sys_user SET user_name='wuyajia', real_name='吴雅嘉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100322; -- 魏梅娟 → 吴雅嘉 / wuyajia
UPDATE sys_employee SET emp_name='吴月清', email='wuyueqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100323; -- 姜蓉燕 → 吴月清
UPDATE sys_user SET user_name='wuyueqing', real_name='吴月清', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100323; -- 姜蓉燕 → 吴月清 / wuyueqing
UPDATE sys_employee SET emp_name='吴丽芳', email='wulifang@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100324; -- 石玲慧 → 吴丽芳
UPDATE sys_user SET user_name='wulifang', real_name='吴丽芳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100324; -- 石玲慧 → 吴丽芳 / wulifang
UPDATE sys_employee SET emp_name='吴霞雪', email='wuxiaxue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100325; -- 陈兰丹 → 吴霞雪
UPDATE sys_user SET user_name='wuxiaxue', real_name='吴霞雪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100325; -- 陈兰丹 → 吴霞雪 / wuxiaxue
UPDATE sys_employee SET emp_name='吴雪怡', email='wuxueyi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100326; -- 孙娟飞 → 吴雪怡
UPDATE sys_user SET user_name='wuxueyi', real_name='吴雪怡', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100326; -- 孙娟飞 → 吴雪怡 / wuxueyi
UPDATE sys_employee SET emp_name='吴洁琳', email='wujielin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100327; -- 林婷秀 → 吴洁琳
UPDATE sys_user SET user_name='wujielin', real_name='吴洁琳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100327; -- 林婷秀 → 吴洁琳 / wujielin
UPDATE sys_employee SET emp_name='吴妍静', email='wuyanjing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100328; -- 曹英娟 → 吴妍静
UPDATE sys_user SET user_name='wuyanjing', real_name='吴妍静', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100328; -- 曹英娟 → 吴妍静 / wuyanjing
UPDATE sys_employee SET emp_name='吴琪琴', email='wuqiqin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100329; -- 董琴燕 → 吴琪琴
UPDATE sys_user SET user_name='wuqiqin', real_name='吴琪琴', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100329; -- 董琴燕 → 吴琪琴 / wuqiqin
UPDATE sys_employee SET emp_name='吴春洁', email='wuchunjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100330; -- 丁洁慧 → 吴春洁
UPDATE sys_user SET user_name='wuchunjie', real_name='吴春洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100330; -- 丁洁慧 → 吴春洁 / wuchunjie
UPDATE sys_employee SET emp_name='吴娟语', email='wujuanyu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100331; -- 钟燕丹 → 吴娟语
UPDATE sys_user SET user_name='wujuanyu', real_name='吴娟语', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100331; -- 钟燕丹 → 吴娟语 / wujuanyu
UPDATE sys_employee SET emp_name='周红秀', email='zhouhongxiu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100332; -- 贾珍飞 → 周红秀
UPDATE sys_user SET user_name='zhouhongxiu', real_name='周红秀', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100332; -- 贾珍飞 → 周红秀 / zhouhongxiu
UPDATE sys_employee SET emp_name='周珍慧', email='zhouzhenhui@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100333; -- 赵艳秀 → 周珍慧
UPDATE sys_user SET user_name='zhouzhenhui', real_name='周珍慧', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100333; -- 赵艳秀 → 周珍慧 / zhouzhenhui
UPDATE sys_employee SET emp_name='周莉兰', email='zhoulilan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100334; -- 朱雪娟 → 周莉兰
UPDATE sys_user SET user_name='zhoulilan', real_name='周莉兰', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100334; -- 朱雪娟 → 周莉兰 / zhoulilan
UPDATE sys_employee SET emp_name='周嘉妍', email='zhoujiayan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100335; -- 郑敏燕 → 周嘉妍
UPDATE sys_user SET user_name='zhoujiayan', real_name='周嘉妍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100335; -- 郑敏燕 → 周嘉妍 / zhoujiayan
UPDATE sys_employee SET emp_name='周琳洁', email='zhoulinjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100336; -- 冯慧慧 → 周琳洁
UPDATE sys_user SET user_name='zhoulinjie', real_name='周琳洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100336; -- 冯慧慧 → 周琳洁 / zhoulinjie
UPDATE sys_employee SET emp_name='周秀艳', email='zhouxiuyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100337; -- 杜英青 → 周秀艳
UPDATE sys_user SET user_name='zhouxiuyan', real_name='周秀艳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100337; -- 杜英青 → 周秀艳 / zhouxiuyan
UPDATE sys_employee SET emp_name='周艳婷', email='zhouyanting@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100338; -- 沈霞飞 → 周艳婷
UPDATE sys_user SET user_name='zhouyanting', real_name='周艳婷', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100338; -- 沈霞飞 → 周艳婷 / zhouyanting
UPDATE sys_employee SET emp_name='周梅媛', email='zhoumeiyuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100339; -- 陆云秀 → 周梅媛
UPDATE sys_user SET user_name='zhoumeiyuan', real_name='周梅媛', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100339; -- 陆云秀 → 周梅媛 / zhoumeiyuan
UPDATE sys_employee SET emp_name='周青琪', email='zhouqingqi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100340; -- 李芳娟 → 周青琪
UPDATE sys_user SET user_name='zhouqingqi', real_name='周青琪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100340; -- 李芳娟 → 周青琪 / zhouqingqi
UPDATE sys_employee SET emp_name='周颖敏', email='zhouyingmin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100341; -- 周丹燕 → 周颖敏
UPDATE sys_user SET user_name='zhouyingmin', real_name='周颖敏', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100341; -- 周丹燕 → 周颖敏 / zhouyingmin
UPDATE sys_employee SET emp_name='周宁梅', email='zhouningmei@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100342; -- 郭静慧 → 周宁梅
UPDATE sys_user SET user_name='zhouningmei', real_name='周宁梅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100342; -- 郭静慧 → 周宁梅 / zhouningmei
UPDATE sys_employee SET emp_name='周佳蓉', email='zhoujiarong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100343; -- 谢巧丹 → 周佳蓉
UPDATE sys_user SET user_name='zhoujiarong', real_name='周佳蓉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100343; -- 谢巧丹 → 周佳蓉 / zhoujiarong
UPDATE sys_employee SET emp_name='周英思', email='zhouyingsi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100344; -- 蔡颖飞 → 周英思
UPDATE sys_user SET user_name='zhouyingsi', real_name='周英思', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100344; -- 蔡颖飞 → 周英思 / zhouyingsi
UPDATE sys_employee SET emp_name='周芳春', email='zhoufangchun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100345; -- 苏红秀 → 周芳春
UPDATE sys_user SET user_name='zhoufangchun', real_name='周芳春', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100345; -- 苏红秀 → 周芳春 / zhoufangchun
UPDATE sys_employee SET emp_name='周琴玲', email='zhouqinling@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100346; -- 卢飞娟 → 周琴玲
UPDATE sys_user SET user_name='zhouqinling', real_name='周琴玲', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100346; -- 卢飞娟 → 周琴玲 / zhouqinling
UPDATE sys_employee SET emp_name='徐兰青', email='xulanqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100347; -- 金萍燕 → 徐兰青
UPDATE sys_user SET user_name='xulanqing', real_name='徐兰青', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100347; -- 金萍燕 → 徐兰青 / xulanqing
UPDATE sys_employee SET emp_name='徐媛悦', email='xuyuanyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100348; -- 刘青慧 → 徐媛悦
UPDATE sys_user SET user_name='xuyuanyue', real_name='徐媛悦', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100348; -- 刘青慧 → 徐媛悦 / xuyuanyue
UPDATE sys_employee SET emp_name='徐思鑫', email='xusixin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100349; -- 徐丽丹 → 徐思鑫
UPDATE sys_user SET user_name='xusixin', real_name='徐思鑫', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100349; -- 徐丽丹 → 徐思鑫 / xusixin
UPDATE sys_employee SET emp_name='徐鑫娟', email='xuxinjuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100350; -- 高倩飞 → 徐鑫娟
UPDATE sys_user SET user_name='xuxinjuan', real_name='徐鑫娟', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100350; -- 高倩飞 → 徐鑫娟 / xuxinjuan
UPDATE sys_employee SET emp_name='徐华倩', email='xuhuaqian@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100351; -- 韩秀秀 → 徐华倩
UPDATE sys_user SET user_name='xuhuaqian', real_name='徐华倩', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100351; -- 韩秀秀 → 徐华倩 / xuhuaqian
UPDATE sys_employee SET emp_name='徐萍颖', email='xupingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100352; -- 田梅娟 → 徐萍颖
UPDATE sys_user SET user_name='xupingying', real_name='徐萍颖', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100352; -- 田梅娟 → 徐萍颖 / xupingying
UPDATE sys_employee SET emp_name='徐慧雅', email='xuhuiya@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100353; -- 程蓉燕 → 徐慧雅
UPDATE sys_user SET user_name='xuhuiya', real_name='徐慧雅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100353; -- 程蓉燕 → 徐慧雅 / xuhuiya
UPDATE sys_employee SET emp_name='徐珍华', email='xuzhenhua@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100354; -- 崔玲慧 → 徐珍华
UPDATE sys_user SET user_name='xuzhenhua', real_name='徐珍华', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100354; -- 崔玲慧 → 徐珍华 / xuzhenhua
UPDATE sys_employee SET emp_name='徐怡红', email='xuyihong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100355; -- 廖兰丹 → 徐怡红
UPDATE sys_user SET user_name='xuyihong', real_name='徐怡红', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100355; -- 廖兰丹 → 徐怡红 / xuyihong
UPDATE sys_employee SET emp_name='徐语云', email='xuyuyun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100356; -- 杨娟飞 → 徐语云
UPDATE sys_user SET user_name='xuyuyun', real_name='徐语云', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100356; -- 杨娟飞 → 徐语云 / xuyuyun
UPDATE sys_employee SET emp_name='徐洁宁', email='xujiening@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100357; -- 马婷秀 → 徐洁宁
UPDATE sys_user SET user_name='xujiening', real_name='徐洁宁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100357; -- 马婷秀 → 徐洁宁 / xujiening
UPDATE sys_employee SET emp_name='孙敏月', email='sunminyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100358; -- 罗英娟 → 孙敏月
UPDATE sys_user SET user_name='sunminyue', real_name='孙敏月', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100358; -- 罗英娟 → 孙敏月 / sunminyue
UPDATE sys_employee SET emp_name='孙玲萍', email='sunlingping@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100359; -- 邓琴燕 → 孙玲萍
UPDATE sys_user SET user_name='sunlingping', real_name='孙玲萍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100359; -- 邓琴燕 → 孙玲萍 / sunlingping
UPDATE sys_employee SET emp_name='孙倩丹', email='sunqiandan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100360; -- 袁洁慧 → 孙倩丹
UPDATE sys_user SET user_name='sunqiandan', real_name='孙倩丹', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100360; -- 袁洁慧 → 孙倩丹 / sunqiandan
UPDATE sys_employee SET emp_name='孙云欣', email='sunyunxin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100361; -- 任燕丹 → 孙云欣
UPDATE sys_user SET user_name='sunyunxin', real_name='孙云欣', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100361; -- 任燕丹 → 孙云欣 / sunyunxin
UPDATE sys_employee SET emp_name='孙欣佳', email='sunxinjia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100362; -- 谭珍飞 → 孙欣佳
UPDATE sys_user SET user_name='sunxinjia', real_name='孙欣佳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100362; -- 谭珍飞 → 孙欣佳 / sunxinjia
UPDATE sys_employee SET emp_name='孙舒丽', email='sunshuli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100363; -- 王艳秀 → 孙舒丽
UPDATE sys_user SET user_name='sunshuli', real_name='孙舒丽', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100363; -- 王艳秀 → 孙舒丽 / sunshuli
UPDATE sys_employee SET emp_name='孙清慧', email='sunqinghui@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100364; -- 黄雪娟 → 孙清慧
UPDATE sys_user SET user_name='sunqinghui', real_name='孙清慧', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100364; -- 黄雪娟 → 孙清慧 / sunqinghui
UPDATE sys_employee SET emp_name='孙静莉', email='sunjingli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100365; -- 胡敏燕 → 孙静莉
UPDATE sys_user SET user_name='sunjingli', real_name='孙静莉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100365; -- 胡敏燕 → 孙静莉 / sunjingli
UPDATE sys_employee SET emp_name='孙燕舒', email='sunyanshu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100366; -- 梁慧慧 → 孙燕舒
UPDATE sys_user SET user_name='sunyanshu', real_name='孙燕舒', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100366; -- 梁慧慧 → 孙燕舒 / sunyanshu
UPDATE sys_employee SET emp_name='孙婷英', email='suntingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100367; -- 蔡英青 → 孙婷英
UPDATE sys_user SET user_name='suntingying', real_name='孙婷英', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100367; -- 蔡英青 → 孙婷英 / suntingying
UPDATE sys_employee SET emp_name='孙蓉霞', email='sunrongxia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100368; -- 杜霞飞 → 孙蓉霞
UPDATE sys_user SET user_name='sunrongxia', real_name='孙蓉霞', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100368; -- 杜霞飞 → 孙蓉霞 / sunrongxia
UPDATE sys_employee SET emp_name='马悦珍', email='mayuezhen@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100369; -- 姚云秀 → 马悦珍
UPDATE sys_user SET user_name='mayuezhen', real_name='马悦珍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100369; -- 姚云秀 → 马悦珍 / mayuezhen
UPDATE sys_employee SET emp_name='马雅嘉', email='mayajia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100370; -- 范芳娟 → 马雅嘉
UPDATE sys_user SET user_name='mayajia', real_name='马雅嘉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100370; -- 范芳娟 → 马雅嘉 / mayajia
UPDATE sys_employee SET emp_name='马月清', email='mayueqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100371; -- 张丹燕 → 马月清
UPDATE sys_user SET user_name='mayueqing', real_name='马月清', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100371; -- 张丹燕 → 马月清 / mayueqing
UPDATE sys_employee SET emp_name='马丽芳', email='malifang@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100372; -- 吴静慧 → 马丽芳
UPDATE sys_user SET user_name='malifang', real_name='马丽芳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100372; -- 吴静慧 → 马丽芳 / malifang
UPDATE sys_employee SET emp_name='马霞雪', email='maxiaxue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100373; -- 何巧丹 → 马霞雪
UPDATE sys_user SET user_name='maxiaxue', real_name='马霞雪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100373; -- 何巧丹 → 马霞雪 / maxiaxue
UPDATE sys_employee SET emp_name='马雪怡', email='maxueyi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100374; -- 唐颖飞 → 马雪怡
UPDATE sys_user SET user_name='maxueyi', real_name='马雪怡', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100374; -- 唐颖飞 → 马雪怡 / maxueyi
UPDATE sys_employee SET emp_name='马洁琳', email='majielin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100375; -- 潘红秀 → 马洁琳
UPDATE sys_user SET user_name='majielin', real_name='马洁琳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100375; -- 潘红秀 → 马洁琳 / majielin
UPDATE sys_employee SET emp_name='马妍静', email='mayanjing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100376; -- 魏飞娟 → 马妍静
UPDATE sys_user SET user_name='mayanjing', real_name='马妍静', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100376; -- 魏飞娟 → 马妍静 / mayanjing
UPDATE sys_employee SET emp_name='马琪琴', email='maqiqin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100377; -- 姜萍燕 → 马琪琴
UPDATE sys_user SET user_name='maqiqin', real_name='马琪琴', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100377; -- 姜萍燕 → 马琪琴 / maqiqin
UPDATE sys_employee SET emp_name='马春洁', email='machunjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100378; -- 石青慧 → 马春洁
UPDATE sys_user SET user_name='machunjie', real_name='马春洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100378; -- 石青慧 → 马春洁 / machunjie
UPDATE sys_employee SET emp_name='马娟语', email='majuanyu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100379; -- 杨芳青 → 马娟语
UPDATE sys_user SET user_name='majuanyu', real_name='马娟语', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100379; -- 杨芳青 → 马娟语 / majuanyu
UPDATE sys_employee SET emp_name='朱红秀', email='zhuhongxiu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100380; -- 孙倩飞 → 朱红秀
UPDATE sys_user SET user_name='zhuhongxiu', real_name='朱红秀', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100380; -- 孙倩飞 → 朱红秀 / zhuhongxiu
UPDATE sys_employee SET emp_name='朱丹燕', email='zhudanyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100381; -- 林秀秀 → 朱丹燕
UPDATE sys_user SET user_name='zhudanyan', real_name='朱丹燕', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100381; -- 林秀秀 → 朱丹燕 / zhudanyan
UPDATE sys_employee SET emp_name='朱莉兰', email='zhulilan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100382; -- 曹梅娟 → 朱莉兰
UPDATE sys_user SET user_name='zhulilan', real_name='朱莉兰', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100382; -- 曹梅娟 → 朱莉兰 / zhulilan
UPDATE sys_employee SET emp_name='朱嘉妍', email='zhujiayan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100383; -- 董蓉燕 → 朱嘉妍
UPDATE sys_user SET user_name='zhujiayan', real_name='朱嘉妍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100383; -- 董蓉燕 → 朱嘉妍 / zhujiayan
UPDATE sys_employee SET emp_name='朱琳洁', email='zhulinjie@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100384; -- 丁玲慧 → 朱琳洁
UPDATE sys_user SET user_name='zhulinjie', real_name='朱琳洁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100384; -- 丁玲慧 → 朱琳洁 / zhulinjie
UPDATE sys_employee SET emp_name='朱秀艳', email='zhuxiuyan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100385; -- 钟兰丹 → 朱秀艳
UPDATE sys_user SET user_name='zhuxiuyan', real_name='朱秀艳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100385; -- 钟兰丹 → 朱秀艳 / zhuxiuyan
UPDATE sys_employee SET emp_name='朱艳婷', email='zhuyanting@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100386; -- 贾娟飞 → 朱艳婷
UPDATE sys_user SET user_name='zhuyanting', real_name='朱艳婷', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100386; -- 贾娟飞 → 朱艳婷 / zhuyanting
UPDATE sys_employee SET emp_name='朱梅媛', email='zhumeiyuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100387; -- 赵婷秀 → 朱梅媛
UPDATE sys_user SET user_name='zhumeiyuan', real_name='朱梅媛', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100387; -- 赵婷秀 → 朱梅媛 / zhumeiyuan
UPDATE sys_employee SET emp_name='朱青琪', email='zhuqingqi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100388; -- 朱英娟 → 朱青琪
UPDATE sys_user SET user_name='zhuqingqi', real_name='朱青琪', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100388; -- 朱英娟 → 朱青琪 / zhuqingqi
UPDATE sys_employee SET emp_name='胡颖敏', email='huyingmin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100389; -- 郑琴燕 → 胡颖敏
UPDATE sys_user SET user_name='huyingmin', real_name='胡颖敏', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100389; -- 郑琴燕 → 胡颖敏 / huyingmin
UPDATE sys_employee SET emp_name='胡宁梅', email='huningmei@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100390; -- 冯洁慧 → 胡宁梅
UPDATE sys_user SET user_name='huningmei', real_name='胡宁梅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100390; -- 冯洁慧 → 胡宁梅 / huningmei
UPDATE sys_employee SET emp_name='胡佳蓉', email='hujiarong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100391; -- 蒋燕丹 → 胡佳蓉
UPDATE sys_user SET user_name='hujiarong', real_name='胡佳蓉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100391; -- 蒋燕丹 → 胡佳蓉 / hujiarong
UPDATE sys_employee SET emp_name='胡英思', email='huyingsi@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100392; -- 沈珍飞 → 胡英思
UPDATE sys_user SET user_name='huyingsi', real_name='胡英思', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100392; -- 沈珍飞 → 胡英思 / huyingsi
UPDATE sys_employee SET emp_name='胡芳春', email='hufangchun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100393; -- 陆艳秀 → 胡芳春
UPDATE sys_user SET user_name='hufangchun', real_name='胡芳春', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100393; -- 陆艳秀 → 胡芳春 / hufangchun
UPDATE sys_employee SET emp_name='胡琴玲', email='huqinling@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100394; -- 李雪娟 → 胡琴玲
UPDATE sys_user SET user_name='huqinling', real_name='胡琴玲', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100394; -- 李雪娟 → 胡琴玲 / huqinling
UPDATE sys_employee SET emp_name='胡兰青', email='hulanqing@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100395; -- 周敏燕 → 胡兰青
UPDATE sys_user SET user_name='hulanqing', real_name='胡兰青', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100395; -- 周敏燕 → 胡兰青 / hulanqing
UPDATE sys_employee SET emp_name='胡媛悦', email='huyuanyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100396; -- 郭慧慧 → 胡媛悦
UPDATE sys_user SET user_name='huyuanyue', real_name='胡媛悦', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100396; -- 郭慧慧 → 胡媛悦 / huyuanyue
UPDATE sys_employee SET emp_name='郭思鑫', email='guosixin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100397; -- 唐英青 → 郭思鑫
UPDATE sys_user SET user_name='guosixin', real_name='郭思鑫', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100397; -- 唐英青 → 郭思鑫 / guosixin
UPDATE sys_employee SET emp_name='郭鑫娟', email='guoxinjuan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100398; -- 蔡霞飞 → 郭鑫娟
UPDATE sys_user SET user_name='guoxinjuan', real_name='郭鑫娟', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100398; -- 蔡霞飞 → 郭鑫娟 / guoxinjuan
UPDATE sys_employee SET emp_name='郭华倩', email='guohuaqian@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100399; -- 苏云秀 → 郭华倩
UPDATE sys_user SET user_name='guohuaqian', real_name='郭华倩', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100399; -- 苏云秀 → 郭华倩 / guohuaqian
UPDATE sys_employee SET emp_name='郭萍颖', email='guopingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100400; -- 卢芳娟 → 郭萍颖
UPDATE sys_user SET user_name='guopingying', real_name='郭萍颖', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100400; -- 卢芳娟 → 郭萍颖 / guopingying
UPDATE sys_employee SET emp_name='郭慧雅', email='guohuiya@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100401; -- 金丹燕 → 郭慧雅
UPDATE sys_user SET user_name='guohuiya', real_name='郭慧雅', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100401; -- 金丹燕 → 郭慧雅 / guohuiya
UPDATE sys_employee SET emp_name='郭珍华', email='guozhenhua@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100402; -- 刘静慧 → 郭珍华
UPDATE sys_user SET user_name='guozhenhua', real_name='郭珍华', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100402; -- 刘静慧 → 郭珍华 / guozhenhua
UPDATE sys_employee SET emp_name='郭怡红', email='guoyihong@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100403; -- 徐巧丹 → 郭怡红
UPDATE sys_user SET user_name='guoyihong', real_name='郭怡红', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100403; -- 徐巧丹 → 郭怡红 / guoyihong
UPDATE sys_employee SET emp_name='何语云', email='heyuyun@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100404; -- 高颖飞 → 何语云
UPDATE sys_user SET user_name='heyuyun', real_name='何语云', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100404; -- 高颖飞 → 何语云 / heyuyun
UPDATE sys_employee SET emp_name='何洁宁', email='hejiening@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100405; -- 韩红秀 → 何洁宁
UPDATE sys_user SET user_name='hejiening', real_name='何洁宁', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100405; -- 韩红秀 → 何洁宁 / hejiening
UPDATE sys_employee SET emp_name='何敏月', email='heminyue@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100406; -- 田飞娟 → 何敏月
UPDATE sys_user SET user_name='heminyue', real_name='何敏月', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100406; -- 田飞娟 → 何敏月 / heminyue
UPDATE sys_employee SET emp_name='高玲萍', email='gaolingping@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100407; -- 程萍燕 → 高玲萍
UPDATE sys_user SET user_name='gaolingping', real_name='高玲萍', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100407; -- 程萍燕 → 高玲萍 / gaolingping
UPDATE sys_employee SET emp_name='高倩丹', email='gaoqiandan@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100408; -- 崔青慧 → 高倩丹
UPDATE sys_user SET user_name='gaoqiandan', real_name='高倩丹', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100408; -- 崔青慧 → 高倩丹 / gaoqiandan
UPDATE sys_employee SET emp_name='高云欣', email='gaoyunxin@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100409; -- 贾芳青 → 高云欣
UPDATE sys_user SET user_name='gaoyunxin', real_name='高云欣', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100409; -- 贾芳青 → 高云欣 / gaoyunxin
UPDATE sys_employee SET emp_name='高欣佳', email='gaoxinjia@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100410; -- 杨倩飞 → 高欣佳
UPDATE sys_user SET user_name='gaoxinjia', real_name='高欣佳', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100410; -- 杨倩飞 → 高欣佳 / gaoxinjia
UPDATE sys_employee SET emp_name='高舒丽', email='gaoshuli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100411; -- 马秀秀 → 高舒丽
UPDATE sys_user SET user_name='gaoshuli', real_name='高舒丽', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100411; -- 马秀秀 → 高舒丽 / gaoshuli
UPDATE sys_employee SET emp_name='高清慧', email='gaoqinghui@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100412; -- 罗梅娟 → 高清慧
UPDATE sys_user SET user_name='gaoqinghui', real_name='高清慧', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100412; -- 罗梅娟 → 高清慧 / gaoqinghui
UPDATE sys_employee SET emp_name='林静莉', email='linjingli@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100413; -- 邓蓉燕 → 林静莉
UPDATE sys_user SET user_name='linjingli', real_name='林静莉', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100413; -- 邓蓉燕 → 林静莉 / linjingli
UPDATE sys_employee SET emp_name='林燕舒', email='linyanshu@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100414; -- 袁玲慧 → 林燕舒
UPDATE sys_user SET user_name='linyanshu', real_name='林燕舒', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100414; -- 袁玲慧 → 林燕舒 / linyanshu
UPDATE sys_employee SET emp_name='林婷英', email='lintingying@cslk-his.local', update_by='sql585', update_time=NOW() WHERE id=8999000000000100415; -- 任兰丹 → 林婷英
UPDATE sys_user SET user_name='lintingying', real_name='林婷英', update_by='sql585', update_time=NOW() WHERE emp_id=8999000000000100415; -- 任兰丹 → 林婷英 / lintingying
