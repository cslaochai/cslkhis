-- 633-患者主索引补死亡标志（挂号/预约/入院拦截用）
--
-- 背景：
--   原系统里「人已死亡」只存在于死亡证明与死亡登记两张文书表，患者主索引（biz_patient）
--   没有任何死亡事实，导致：
--     · 窗口/小程序照样能给已死亡患者挂号、预约、收治入院；
--     · 各业务域要判死亡都得跨表联查证明或出院记录，口径必然漂移；
--     · 证明作废（文书行为）与「人是否死亡」（事实）被混为一谈。
--
-- 口径：
--   · 死亡是患者主索引上的事实，判据一律看 death_flag；死亡证明/登记/死亡离院是证据（写入口）。
--   · death_flag 不由前端提交，由死亡离院办理、证明签发、死亡登记确认三处回写。
--   · 作废文书不复活患者：只有三条证据全部不在时（离院方式回退、无已开具证明、无已登记登记）
--     才把 death_flag 归 0。
--
-- 回填：
--   存量按已发生的死亡事实回填——出院记录 death_flag = 1 的（人已死于院内）与已开具证明的，
--   死亡时间取最早一条证据时间。

ALTER TABLE `biz_patient`
    ADD COLUMN `death_flag` tinyint NOT NULL DEFAULT '0' COMMENT '死亡标志（0-否 1-是）' AFTER `status`,
    ADD COLUMN `death_date` datetime NULL COMMENT '死亡时间' AFTER `death_flag`;

UPDATE `biz_patient` p
  JOIN (SELECT t.patient_id, MIN(t.death_time) AS death_time
          FROM (SELECT d.patient_id, d.discharge_time AS death_time
                  FROM `biz_discharge` d
                 WHERE d.del_flag = 0 AND d.death_flag = 1 AND d.patient_id IS NOT NULL
                UNION ALL
                SELECT c.patient_id, c.death_time
                  FROM `biz_death_certificate` c
                 WHERE c.del_flag = 0 AND c.cert_status = 3 AND c.patient_id IS NOT NULL
                UNION ALL
                SELECT r.patient_id, r.death_time
                  FROM `biz_death_registration` r
                 WHERE r.del_flag = 0 AND r.register_status = 2 AND r.patient_id IS NOT NULL
               ) t
         GROUP BY t.patient_id) e ON e.patient_id = p.id
   SET p.death_flag = 1,
       p.death_date = e.death_time
 WHERE p.del_flag = 0;
