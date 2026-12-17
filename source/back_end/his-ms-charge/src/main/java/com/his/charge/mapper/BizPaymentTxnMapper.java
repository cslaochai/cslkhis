package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.charge.entity.BizPaymentTxn;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;

/**
 * 支付资金流水 Mapper。
 */
@Mapper
public interface BizPaymentTxnMapper extends BaseMapper<BizPaymentTxn> {

    /**
     * 本账单净已收（收款为正、退款为负，一次 SUM 即净额）
     */
    @Select("""
            SELECT IFNULL(SUM(t.amount), 0)
            FROM biz_payment_txn t
            WHERE t.del_flag = 0 AND t.txn_status = 1 AND t.bill_id = #{billId}
            """)
    BigDecimal sumNetByBill(@Param("billId") Long billId);

    /**
     * 本账单收款合计（正数）
     */
    @Select("""
            SELECT IFNULL(SUM(t.amount), 0)
            FROM biz_payment_txn t
            WHERE t.del_flag = 0 AND t.txn_status = 1 AND t.direction = 1 AND t.bill_id = #{billId}
            """)
    BigDecimal sumChargedByBill(@Param("billId") Long billId);

    /**
     * 本账单已退合计（返回正数表示的退款总额）
     */
    @Select("""
            SELECT IFNULL(SUM(-t.amount), 0)
            FROM biz_payment_txn t
            WHERE t.del_flag = 0 AND t.txn_status = 1 AND t.direction = 2 AND t.bill_id = #{billId}
            """)
    BigDecimal sumRefundedByBill(@Param("billId") Long billId);

    @Select("""
            SELECT t.*
            FROM biz_payment_txn t
            WHERE t.del_flag = 0 AND t.bill_id = #{billId}
            ORDER BY t.txn_time, t.id
            """)
    List<BizPaymentTxn> selectByBill(@Param("billId") Long billId);

    /**
     * 某笔收款流水还能退多少（原收款额 + 已退的负数合计）。
     * 原路退回必须退在具体的那一笔钱上，退超了渠道侧就会出现"本地退了 30、渠道只收过 20"。
     */
    @Select("""
            SELECT IFNULL((SELECT t.amount FROM biz_payment_txn t
                           WHERE t.del_flag = 0 AND t.txn_status = 1 AND t.id = #{txnId}), 0)
                 + IFNULL((SELECT SUM(r.amount) FROM biz_payment_txn r
                           WHERE r.del_flag = 0 AND r.txn_status = 1 AND r.direction = 2
                             AND r.orig_txn_id = #{txnId}), 0)
            """)
    BigDecimal sumRefundableByTxn(@Param("txnId") Long txnId);

    /**
     * 某次就诊在<b>账单上直接收</b>的钱（收正退负，净额）：欠费口径里的"已收"。
     *
     * <p>本系统不设住院预交金，患者的钱都落在账单收款流水上（bill_id IS NOT NULL）；
     * 退款流水带负号参与 SUM，净额即实收。
     */
    @Select("""
            SELECT IFNULL(SUM(t.amount), 0)
            FROM biz_payment_txn t
            WHERE t.del_flag = 0 AND t.txn_status = 1 AND t.bill_id IS NOT NULL
              AND t.encounter_type = #{encounterType} AND t.encounter_id = #{encounterId}
            """)
    BigDecimal sumDirectChargedByEncounter(@Param("encounterType") Integer encounterType,
                                           @Param("encounterId") Long encounterId);
    /**
     * 这些退费申请执行出去的退款流水（一页申请单一次 in 捞回来，别逐行查打成 N+1）。
     *
     * <p>一笔申请常常拆成多笔原路退回（现金 + 微信 + 余额），所以返回<b>全部</b>流水由调用方分组：
     * 只取第一笔会把"退出去多少钱"说小。
     */
    @Select("""
            <script>
            SELECT t.*
            FROM biz_payment_txn t
            WHERE t.del_flag = 0 AND t.direction = 2 AND t.txn_status = 1 AND t.apply_id IN
            <foreach item="id" collection="applyIds" open="(" separator="," close=")">#{id}</foreach>
            ORDER BY t.apply_id, t.id
            </script>
            """)
    List<BizPaymentTxn> selectRefundsByApplyIds(@Param("applyIds") List<Long> applyIds);
}
