package com.his.charge.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.his.spi.dto.BillPayDTO;
import com.his.charge.dto.BillRefundDTO;
import com.his.charge.dto.PaymentTxnPageQueryDTO;
import com.his.charge.entity.BizPaymentTxn;
import com.his.charge.vo.BizPaymentTxnVO;
import com.his.common.base.PageResult;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 支付资金流水服务：真金白银进出的唯一事实。
 */
public interface PaymentService extends IService<BizPaymentTxn> {

    /**
     * 收款：一张账单可以一次提交多笔、多渠道（现金 + 余额 + 医保个账）。
     *
     * <p>每笔各自一行流水；余额支付还会在同一事务里扣账户，两条记录缺一条都对不上。
     */
    List<BizPaymentTxnVO> pay(BillPayDTO dto);

    /**
     * 按账单退费：红冲记账行（应收侧）+ 按原收款流水逐笔退回（资金侧），同一事务。
     *
     * <p>退款退在<b>具体哪一笔收款</b>上（{@code orig_txn_id}）：一账单多渠道组合支付时，
     * 只有原收款流水知道该退回去多少钱、走哪个渠道，退超了就是本地退了 30、渠道只收过 20。
     */
    List<BizPaymentTxnVO> refund(BillRefundDTO dto);

    /**
     * 按金额退差（医保补结算专用）：不动记账行、不回退业务来源，只把患者多付的现金
     * 按原收款流水逐笔原路退回，并按「钱票同真」口径作废本账单有效票据（待重开）。
     *
     * <p>与 {@link #refund} 的区别：补结算是「同一批费用换个人掏钱」（医保出统筹/个账），
     * 费用行本身一红冲就把药/项目也连带退了，口径完全不对。这里只动资金侧：
     * 跳过医保个账流水（医保的钱不走现金退），退完后调 refreshFromTxns 让账单镜像跟上。
     *
     * @param billId    账单
     * @param amount    退款总额（= 补结算 splits 的统筹 + 个账）
     * @param sourceType 退费类来源（{@code TxnSourceEnum} refundKind 必须为 true）
     * @param reason    退费原因（落流水 remark 与票据作废说明）
     */
    List<BizPaymentTxnVO> refundByAmount(Long billId, BigDecimal amount, Integer sourceType, String reason);

    /**
     * 整单撤销（退号、取消一次结算）：钱全额原路退回 + 本账单记账行全额红冲 + 账单作废。
     *
     * <p>与 {@link #refund} 的区别：退费是「按项退钱」，冲多少应收退多少钱，账单还开着；
     * 本方法是「这笔业务整个不要了」，退的钱按<b>净已收</b>算而不是按行金额算 ——
     * 部分支付的账单（欠 100 只收了 40）撤销时只退 40，但那 100 的应收要一并冲干净，
     * 否则号退完了收费台上还挂着一张永远收不到的账。
     *
     * <p>收过钱的账单最终也落在「4-已作废」：一进一出净额为 0，作废比「已退费」更能说明
     * 这张单子整体不存在了；而钱的事实永远在两笔流水里，不靠状态列表达。
     *
     * @return true=本次确实撤销；false=账单不存在或早已关闭（幂等跳过）
     */
    boolean closeBill(Long billId, String reason, Integer sourceType);

    PageResult<BizPaymentTxnVO> selectPage(PaymentTxnPageQueryDTO query);

    /**
     * 某张账单的全部收/退流水（详情与对账回显）
     */
    List<BizPaymentTxn> listByBill(Long billId);

    /**
     * 同上，出参换成 VO（HTTP 详情回显用；跨模块判账仍读 {@link #listByBill}）
     */
    List<BizPaymentTxnVO> listByBillVO(Long billId);

    /**
     * 交班归集：把某收银员<b>在交班时刻之前到达、且尚未被认领</b>的成功流水挂到这张交班单上。
     *
     * <p>只写 {@code cashier_settlement_id} 这一个归集指针，金额、方向、状态一列都不动 ——
     * "流水永不 UPDATE"禁的是销毁资金事实，不包括登记"这笔钱由哪个班认领"。
     * 有了它，日结找"未纳班结的钱"就是 {@code cashier_settlement_id IS NULL} 一次索引扫描，
     * 不必把全院流水和所有班次时段做笛卡尔比对。
     *
     * <p><b>区间只有上界，没有下界</b>：本方法是"这个班的行集"的唯一事实来源，班结快照与
     * 一级复算都按指针取数，不再用 {@code (period_begin, period_end]} 去猜。
     * 留下界会漏：流水时间与 {@code period_end} 都只截到秒，交班那一秒<b>后</b>到达的
     * 收款既没被本班统计过（聚合和归集都发生在它之前），又会被下一班的下界
     * {@code > period_begin}（= 上一次交班时刻）永久排除 —— 这笔钱就成了没人认领的孤儿，
     * 二级对账的"忘交班"差额再也归不了零，而它并不是有人忘交班。
     * 去掉下界后，凡是还没被认领的钱一律归这次交班，天然收敛，也顺带收回历史遗漏的孤儿流水。
     *
     * <p>收退两向都归集：交班单上既有点钞交出去的钱，也有从抽屉拿出去的退款，
     * 只归收款会让退款永远挂着"没交班"。
     *
     * @return 本次归集的流水笔数
     */
    int claimForShift(Long cashierId, LocalDateTime periodEnd, Long settlementId);

}
