-- 512 慢病菜单改为「台账」口径
-- 建档主路径已迁到医生站/急诊站结诊就地认定；本菜单实际承担的是在管台账、到期复审、作废、统计与医保备案对账。
-- 菜单名继续叫「慢病建档与长处方认定」会让医生以为要来这里建档（来过一次就不会再来），改名如实反映用途。
-- 只改名字，不动 id / path / component / permission：sys_role_menu 授权与前端 v-perm 码全部不变。

UPDATE sys_menu SET menu_name = '慢病档案与长处方台账'
WHERE id = 208 AND menu_name = '慢病建档与长处方认定';

UPDATE sys_menu SET menu_name = '慢病档案台账-建档/复审'
WHERE id = 2642 AND menu_name = '慢病建档与认定-建档认定';

UPDATE sys_menu SET menu_name = '慢病档案台账-作废'
WHERE id = 2643 AND menu_name = '慢病建档与认定-作废';

-- 菜单名走 his:perm:role:* 缓存（TTL 10 分钟），改完不等缓存自然过期的话清一次：
-- redis-cli -h 192.168.88.132 -a 123456 --scan --pattern 'his:perm:role:*' | xargs -r redis-cli -h 192.168.88.132 -a 123456 del