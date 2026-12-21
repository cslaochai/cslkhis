package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.charge.dto.PendingEncounterPageQueryDTO;
import com.his.charge.entity.BizSettlementBill;
import com.his.charge.vo.PendingEncounterVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 结算账单 Mapper。
 */
@Mapper
public interface BizSettlementBillMapper extends BaseMapper<BizSettlementBill> {

    /**
     * 某次就诊下「未收讫」的账单张数（1-待支付 2-部分支付）。
     * 临床侧要问"这个人的费用结清了没有"，读这里，不再读收费单状态列。
     */
    @Select("""
            SELECT COUNT(*)
            FROM biz_settlement_bill b
            WHERE b.del_flag = 0 AND b.bill_status IN (1, 2)
              AND b.encounter_type = #{encounterType} AND b.encounter_id = #{encounterId}
            """)
    long countUnpaid(@Param("encounterType") Integer encounterType,
                     @Param("encounterId") Long encounterId);

    /**
     * 某次就诊未收讫账单的应缴差额合计（应付 - 已收）。
     */
    @Select("""
            SELECT IFNULL(SUM(b.payable_amount - b.paid_amount), 0)
            FROM biz_settlement_bill b
            WHERE b.del_flag = 0 AND b.bill_status IN (1, 2)
              AND b.encounter_type = #{encounterType} AND b.encounter_id = #{encounterId}
            """)
    BigDecimal sumUnpaidGap(@Param("encounterType") Integer encounterType,
                            @Param("encounterId") Long encounterId);

    /**
     * 收费台首屏：按<b>就诊</b>汇总的待收费榜。
     *
     * <p>两个金额必须分开列而不是相加：待出账的应收说明"还没结成账单"，
     * 未收齐的差额说明"账单开了钱没到"，收费员的操作完全不同（先结算 vs 先收款）。
     * 记账行只认 {@code fee_status = 1}：已锁进账单的行由账单侧统计，两边都算一次就翻倍。
     * 差额表达式与 {@link #sumUnpaidGap} 逐字一致，否则列表与详情两个页面两个数。
     *
     * <p>外层包子查询：MP 分页 count 的 join 优化会把无人引用的 LEFT JOIN 删掉，
     * 内层条件引用聚合列时就报 Unknown column。
     *
     * <p>每张表只扫一遍：行数/金额/最后时间在各自的分组里一次算完，再 UNION ALL 回外层按就诊合并。
     * 不能改成「先取就诊 UNION、再两条派生表算金额」的老写法——那是把 21.9 万行的记账表连扫三遍，
     * 实测 count 4.2s、首屏 2.1s。配套索引见增量 SQL 617（idx_fee_pending / idx_bill_pending）。
     *
     * <p>{@code FORCE INDEX} 不是保险丝而是止血钳：不加时优化器在账单段一律选
     * {@code idx_bill_encounter}（按 encounter_id 扫 1.25 万行再回表过滤状态），账单段因此独占 1s。
     * 换成聚合索引后实测首屏+count 从 1.3s 降到 0.6s；统计信息随仿真写入天天在变，
     * 不钉住索引下一次 ANALYZE 又会漂回老计划。两张表的过滤列与索引前导列逐字一致，
     * 改了索引名要同步这里。
     */
    @Select("""
            <script>
            SELECT * FROM (
              SELECT u.encounterType AS encounterType, u.encounterId AS encounterId,
                     MAX(u.encounterNo) AS encounterNo, MAX(u.patientId) AS patientId,
                     MAX(u.patientNo) AS patientNo, MAX(u.patientName) AS patientName,
                     SUM(u.pendingFeeCount) AS pendingFeeCount, SUM(u.pendingFeeAmount) AS pendingFeeAmount,
                     SUM(u.unpaidBillCount) AS unpaidBillCount, SUM(u.unpaidBillAmount) AS unpaidBillAmount,
                     DATE_FORMAT(MAX(u.lastTime), '%Y-%m-%d %H:%i:%s') AS lastTime
                FROM (
                      SELECT encounter_type AS encounterType, encounter_id AS encounterId,
                             MAX(encounter_no) AS encounterNo, MAX(patient_id) AS patientId,
                             MAX(patient_no) AS patientNo, MAX(patient_name) AS patientName,
                             COUNT(*) AS pendingFeeCount, SUM(amount) AS pendingFeeAmount,
                             0 AS unpaidBillCount, 0 AS unpaidBillAmount, MAX(book_time) AS lastTime
                        FROM biz_fee_record FORCE INDEX (idx_fee_pending)
                       WHERE del_flag = 0 AND fee_status = 1 AND encounter_type = #{q.encounterType}
                       GROUP BY encounter_type, encounter_id
                      UNION ALL
                      SELECT encounter_type, encounter_id,
                             MAX(encounter_no), MAX(patient_id), MAX(patient_no), MAX(patient_name),
                             0, 0, COUNT(*), SUM(payable_amount - paid_amount), MAX(bill_time)
                        FROM biz_settlement_bill FORCE INDEX (idx_bill_pending)
                       WHERE del_flag = 0 AND bill_status IN (1, 2) AND encounter_type = #{q.encounterType}
                       GROUP BY encounter_type, encounter_id
                     ) u
               GROUP BY u.encounterType, u.encounterId
            ) t
            WHERE (t.pendingFeeCount &gt; 0 OR t.unpaidBillCount &gt; 0)
            <if test="q.keyword != null and q.keyword != ''">
              AND (t.patientName LIKE CONCAT('%', #{q.keyword}, '%')
                   OR t.patientNo LIKE CONCAT('%', #{q.keyword}, '%')
                   OR t.encounterNo LIKE CONCAT('%', #{q.keyword}, '%'))
            </if>
            ORDER BY t.lastTime DESC, t.encounterId DESC
            </script>
            """)
    IPage<PendingEncounterVO> selectPendingEncounterPage(IPage<PendingEncounterVO> page,
                                                         @Param("q") PendingEncounterPageQueryDTO query);

    /**
     * 日结区间内的账单（含作废，作废也要出现在差异说明里）。
     */
    @Select("""
            SELECT b.*
            FROM biz_settlement_bill b
            WHERE b.del_flag = 0 AND b.bill_date >= #{beginDate} AND b.bill_date <= #{endDate}
            ORDER BY b.id
            """)
    List<BizSettlementBill> selectByBillDate(@Param("beginDate") LocalDate beginDate,
                                             @Param("endDate") LocalDate endDate);

    /**
     * 收款专用：锁行读取账单（FOR UPDATE）。
     *
     * <p>同一账单两个窗口并发收款时，后到的事务阻塞到前一个提交后重新读到已收金额，
     * 「收款合计 &gt; 尚需缴纳」的校验才真正生效 —— READ COMMITTED 下查询式校验
     * 两个事务会同时读到同一剩余金额、双双通过，超收就发生了。
     * 必须在事务内调用（收款 pay 是 @Transactional），单实例多实例语义一致，
     * 等价于按账单 id 加分布式锁，但少一层 Redis 往返。
     */
    @Select("""
            SELECT *
            FROM biz_settlement_bill
            WHERE id = #{id} AND del_flag = 0
            FOR UPDATE
            """)
    BizSettlementBill selectByIdForUpdate(@Param("id") Long id);
}
