package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.charge.dto.BillRefundDTO;
import com.his.charge.dto.BillVoidDTO;
import com.his.charge.dto.InvoiceIssueDTO;
import com.his.charge.dto.PaymentTxnPageQueryDTO;
import com.his.charge.entity.*;
import com.his.charge.mapper.BizFundAccountTxnMapper;
import com.his.charge.mapper.BizPaymentTxnMapper;
import com.his.charge.mapper.BizSettlementBillItemMapper;
import com.his.charge.service.*;
import com.his.charge.vo.BizPaymentTxnVO;
import com.his.common.base.PageResult;
import com.his.common.enums.*;
import com.his.common.exception.BusinessException;
import com.his.common.mq.HisMqPublisher;
import com.his.common.mq.HisMqTopics;
import com.his.common.mq.event.ChargeBillPaidEvent;
import com.his.common.util.DateFormats;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.spi.dto.BillPayDTO;
import com.his.spi.service.IdempotentGuardService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.RegistFacadeService;
import com.his.spi.vo.RegistBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 支付资金流水实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl extends ServiceImpl<BizPaymentTxnMapper, BizPaymentTxn> implements PaymentService {

    private static final int AMOUNT_SCALE = 2;

    /**
     * 请求幂等防重窗口（分钟）：覆盖「提交 → 收款 → 返回」一次完整操作即可。
     * 业务失败会释放 key，用户可立即重试；成功路径靠 TTL 自然过期。
     */
    private static final int IDEM_TTL_MINUTES = 5;

    /**
     * 无员工上下文（患者端自助、系统任务）时的收银人占位ID：班结会把它单列一栏，不与真人混在一起
     */
    private static final long CASHIER_SYSTEM = 0L;

    /**
     * 渠道流水号列宽：仅用于外部渠道回调报文截断
     */
    private static final int W_CHANNEL_TXN_NO = 64;

    private final SettlementBillService settlementBillService;

    private final FeeRecordService feeRecordService;

    private final SourceAdvanceService sourceAdvanceService;

    private final FundAccountService fundAccountService;

    private final BizFundAccountTxnMapper bizFundAccountTxnMapper;

    private final BizSettlementBillItemMapper bizSettlementBillItemMapper;

    private final PayRefundService payRefundService;

    private final RedisSequenceService redisSequenceService;

    private final IdempotentGuardService idempotentGuardService;

    private final InsuranceSettlementService insuranceSettlementService;

    private final ChargePayChannelService chargePayChannelService;

    private final InvoiceService invoiceService;

    private final HisMqPublisher mqPublisher;

    private final RegistFacadeService registFacadeService;

    private static List<BizPaymentTxnVO> toVOList(List<BizPaymentTxn> txns) {
        List<BizPaymentTxnVO> records = new ArrayList<>(txns.size());
        for (BizPaymentTxn txn : txns) {
            BizPaymentTxnVO vo = new BizPaymentTxnVO();
            BeanUtils.copyProperties(txn, vo);
            records.add(vo);
        }
        return records;
    }

    private static BillRefundDTO.RefundLine refundLineOf(Long feeId, BigDecimal quantity) {
        BillRefundDTO.RefundLine line = new BillRefundDTO.RefundLine();
        line.setFeeId(feeId);
        line.setQuantity(quantity);
        return line;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<BizPaymentTxnVO> pay(BillPayDTO payDTO) {
        boolean idemHeld = idempotentGuardService.tryAcquire("pay", payDTO.getBillId() + ":" + payDTO.getRequestId(), Duration.ofMinutes(IDEM_TTL_MINUTES));
        if (!idemHeld) {
            throw new BusinessException("请勿重复提交：该笔收款请求已受理，正在处理中");
        }
        try {
            java.util.List<BizPaymentTxnVO> out = doPay(payDTO);
            // 成功后也要放锁：锁只防「同一请求并发重复提交」，不是「5 分钟内不许再提交」；
            // 不放锁会让收银员重试同一笔时永远得到「正在处理中」，日志里连真实原因都看不到
            idempotentGuardService.release("pay", payDTO.getBillId() + ":" + payDTO.getRequestId());
            return out;
        } catch (Exception e) {
            idempotentGuardService.release("pay", payDTO.getBillId() + ":" + payDTO.getRequestId());
            throw e;
        }
    }

    /**
     * 收款主体：幂等判重通过后才走到这里。
     *
     * <p>锁行读取账单（FOR UPDATE）：同一账单两个窗口并发收款时，后到的事务阻塞到
     * 前一个提交再重新读到已收金额，下面的「收款合计 &gt; 尚需缴纳」校验才真正拦住超收
     * （READ COMMITTED 下查询式校验两个事务会同时读到同一剩余、双双通过）。
     */
    private List<BizPaymentTxnVO> doPay(BillPayDTO payDTO) {
        BizSettlementBill bill = requirePayableBill(payDTO.getBillId());
        TxnSourceEnum source = TxnSourceEnum.fromCode(payDTO.getSourceType());
        if (source == null) {
            throw new BusinessException("流水来源不合法");
        }
        if (source.refundKind()) {
            throw new BusinessException("收款流水的来源不能是退费类");
        }

        for (BillPayDTO.PayItem item : payDTO.getItems()) {
            PaymentMethodEnum payMethod = PaymentMethodEnum.fromCode(item.getPayMethod());
            boolean channelSettled = payMethod != null && payMethod.channelBacked()
                    && !TextUtil.hasText(item.getAuthCode());
            if (payMethod != null && !channelSettled) {
                long duplicateCount = this.count(new LambdaQueryWrapper<BizPaymentTxn>()
                        .eq(BizPaymentTxn::getBillId, payDTO.getBillId())
                        .eq(BizPaymentTxn::getPayMethod, item.getPayMethod())
                        .eq(BizPaymentTxn::getAmount, NumUtil.scale(item.getAmount(), AMOUNT_SCALE))
                        .ge(BizPaymentTxn::getTxnTime, LocalDateTime.now().minusMinutes(1)));
                if (duplicateCount > 0) {
                    throw new BusinessException("该账单在1分钟内已有相同支付方式的收款记录，请勿重复提交");
                }
            }
        }

        BigDecimal remaining = NumUtil.scale(bill.getPayableAmount()
                .subtract(NumUtil.orZero(bill.getPaidAmount())).add(NumUtil.orZero(bill.getRefundAmount())), AMOUNT_SCALE);
        BigDecimal total = BigDecimal.ZERO;
        for (BillPayDTO.PayItem item : payDTO.getItems()) {
            total = total.add(NumUtil.orZero(item.getAmount()));
        }
        total = NumUtil.scale(total, AMOUNT_SCALE);
        if (total.compareTo(remaining) > 0) {
            throw new BusinessException("收款合计 " + total.toPlainString() + " 超过尚需缴纳的 " + remaining.toPlainString());
        }

        List<BizPaymentTxn> txns = new ArrayList<>();
        for (BillPayDTO.PayItem item : payDTO.getItems()) {
            txns.add(chargeOne(bill, item, source));
        }
        settlementBillService.refreshFromTxns(bill.getId());
        // 厂商口径：收款与出票是同一个动作。账单结清即在同一事务内自动出票，
        // 收费台不留「已支付待出票」中间态；出票失败整笔收款回滚，钱票永远同真同假。
        autoIssueOnPaid(bill.getId());
        log.info("[收款] 账单 {} 收 {} 笔 合计 ¥{}（尚需 ¥{}）来源={}", bill.getBillNo(), txns.size(),
                total.toPlainString(), remaining.toPlainString(), source.getDesc());

        publishBillPaidEventAfterCommit(bill, txns, total);

        return toVOList(txns);
    }

    /**
     * 注册事务提交后回调，发送「账单已支付」领域事件。
     * 若当前没有事务（理论上 pay 一定有 @Transactional），直接发。
     */
    private void publishBillPaidEventAfterCommit(BizSettlementBill bill, List<BizPaymentTxn> txns, BigDecimal paidTotal) {
        List<ChargeBillPaidEvent.PaidTxn> paidTxns = new ArrayList<>(txns.size());
        for (BizPaymentTxn t : txns) {
            paidTxns.add(ChargeBillPaidEvent.PaidTxn.builder()
                    .payMethod(t.getPayMethod())
                    .amount(t.getAmount())
                    .channelTxnNo(TextUtil.cut(t.getChannelTxnNo(), 64))
                    .build());
        }
        ChargeBillPaidEvent event = ChargeBillPaidEvent.builder()
                .billId(bill.getId())
                .billNo(bill.getBillNo())
                .patientId(bill.getPatientId())
                .encounterType(bill.getEncounterType())
                .paidAmount(paidTotal)
                .totalAmount(bill.getTotalAmount())
                .paidTime(LocalDateTime.now())
                .txns(paidTxns)
                .build();

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    mqPublisher.send(HisMqTopics.CHARGE_BILL_PAID, "bill_paid", event,
                            String.valueOf(bill.getId()));
                }
            });
        } else {
            mqPublisher.send(HisMqTopics.CHARGE_BILL_PAID, "bill_paid", event,
                    String.valueOf(bill.getId()));
        }
    }

    /**
     * 收款刷新账单后回读状态：结清（3-已支付）即出票，未收齐不出。
     * 票面金额取净实收（issueByBill 现算流水），部分支付永远走不到这里。
     */
    private void autoIssueOnPaid(Long billId) {
        BizSettlementBill settled = settlementBillService.getById(billId);
        if (settled == null || !BillStatusEnum.PAID.getCode().equals(settled.getBillStatus())) {
            return;
        }
        // 0 元结清（全额减免/纯统筹后付）无票可开，别拿 issueByBill 的报错把收款回滚掉
        if (NumUtil.orZero(settled.getPaidAmount()).subtract(NumUtil.orZero(settled.getRefundAmount())).signum() <= 0) {
            return;
        }
        InvoiceIssueDTO issueDTO = new InvoiceIssueDTO();
        issueDTO.setBillId(billId);
        invoiceService.issueByBill(issueDTO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<BizPaymentTxnVO> refund(BillRefundDTO dto) {
        if (dto.getBillId() == null) {
            throw new BusinessException("缺少账单");
        }
        if (!TextUtil.hasText(dto.getReason())) {
            throw new BusinessException("缺少退费原因");
        }
        BizSettlementBill bill = settlementBillService.getById(dto.getBillId());
        if (bill == null) {
            throw new BusinessException("账单不存在");
        }
        if (BillStatusEnum.VOIDED.getCode().equals(bill.getBillStatus())) {
            throw new BusinessException("账单已作废，没有可退的收款");
        }
        TxnSourceEnum source = TxnSourceEnum.fromCode(dto.getSourceType());
        if (source == null) {
            throw new BusinessException("流水来源不合法");
        }
        if (!source.refundKind()) {
            throw new BusinessException("退费流水的来源必须是退费类（退费申请执行/收费处直退/退号联动/出院结算退差）");
        }

        List<BizSettlementBillItem> items = bizSettlementBillItemMapper.selectByBill(bill.getId());
        List<BillRefundDTO.RefundLine> refundLines = resolveRefundLines(items, dto);
        // 没点名记账行 = 整单全退；点了名但要退的行数正好等于账单全部行，也算整单
        boolean wholeBill = (CollectionUtils.isEmpty(dto.getFeeIds()) && CollectionUtils.isEmpty(dto.getLines()))
                || refundLines.size() >= items.size();
        // 出院结算单不做按行部分退：医院的实际流程是「整单撤销结算 → 病区调整计费 → 重新结算」，
        // 按行退只把账单金额改小，医保那边已结算的病例没有对应的冲正报文，账就对不上
        if (BillTypeEnum.DISCHARGE.getCode().equals(bill.getBillType()) && !wholeBill) {
            throw new BusinessException("出院结算单不支持按行部分退费，请整单撤销结算，调整计费后重新结算");
        }
        // 医保门禁必须放在动钱之前：清单已报盘时医保侧只有整单冲正（4102），部分退要当场拒绝
        insuranceSettlementService.assertBillRefundable(bill.getId(), wholeBill);
        // 药品闸门同样在动钱之前：药已发到患者手里、钱先退了，退费流程不会替药师把药收回架
        if (!refundLines.isEmpty()) {
            sourceAdvanceService.assertDrugReturnedForRefund(feeRecordService.listByIds(
                    refundLines.stream().map(BillRefundDTO.RefundLine::getFeeId).collect(Collectors.toList())), "退费");
        }

        Map<Long, BizSettlementBillItem> itemByFee = itemByFeeId(items);
        BigDecimal refundTotal = BigDecimal.ZERO;
        BigDecimal paidPart = BigDecimal.ZERO;
        for (BillRefundDTO.RefundLine line : refundLines) {
            // 数量为空 = 整行退；给了数量 = 数量级部分退（共 5 盒退 2 盒，金额由 doReverse 末笔倒挤）
            BizFeeRecord neg = line.getQuantity() == null
                    ? feeRecordService.reverseForRefund(line.getFeeId(), dto.getReason())
                    : feeRecordService.reversePartialForRefund(line.getFeeId(), line.getQuantity(), dto.getReason());
            BigDecimal gross = NumUtil.orZero(neg.getAmount()).abs();
            refundTotal = refundTotal.add(gross);
            paidPart = paidPart.add(patientShare(itemByFee.get(line.getFeeId()), gross));
        }
        refundTotal = NumUtil.scale(refundTotal, AMOUNT_SCALE);
        paidPart = NumUtil.scale(paidPart, AMOUNT_SCALE);
        if (refundTotal.signum() == 0) {
            throw new BusinessException("本次退费金额为 0，不生成退费流水");
        }
        BigDecimal charged = NumUtil.scale(NumUtil.orZero(bill.getPaidAmount()).subtract(NumUtil.orZero(bill.getRefundAmount())), AMOUNT_SCALE);
        if (wholeBill && BillTypeEnum.DISCHARGE.getCode().equals(bill.getBillType()) && paidPart.compareTo(charged) > 0) {
            // 撤销结算退的是「收进来的钱」，不是「应收的钱」：出院时欠 500 的那部分从头到尾没进柜面，
            // 撤销结算时它随账单一起核销，不能再当成一笔退款从渠道里退出去
            log.info("[退费] 出院结算整单撤销：应收患者自付 {}，实际净已收 {}，按实收退，差额为未收欠费",
                    paidPart.toPlainString(), charged.toPlainString());
            paidPart = charged;
        }
        if (paidPart.compareTo(charged) > 0) {
            // 比的是「患者掏的那部分」而不是记账行全额：医保账单里统筹那一段从来没收进柜面，
            // 拿它去比净已收，任何一张有统筹记账的账单都退不掉（关键口径，别改回 refundTotal）
            throw new BusinessException("退费金额 " + refundTotal.toPlainString() + "（其中患者实付 "
                    + paidPart.toPlainString() + "）超过该账单净已收 " + charged.toPlainString());
        }

        List<BizPaymentTxn> refunds = payBackEachOrigTxn(bill, paidPart, source, dto);
        // 钱退了、费用冲了，单头的应收必须跟着剩余有效明细重算：不然账单还挂着已退掉的金额，
        // 欠费、日结、医保补结算都会按旧数算（这就是「退费重结」里那一步重新结算）
        settlementBillService.recalcAfterRefund(bill.getId());
        settlementBillService.refreshFromTxns(bill.getId());
        // 收款即出票的连带口径：钱一退，票面就和实收不符，有效票必须同步作废；
        // 收齐后重开走发票管理「重开」，收费台不再留手工出票口
        invoiceService.voidByBill(bill.getId(), "账单退费，票据同步作废：" + dto.getReason());
        // 钱退回去了，来源单据必须跟着退回未缴费：处方挂着「已缴费」，药房就会把退掉的药发出去
        sourceAdvanceService.revertByBill(bill.getId(), dto.getReason());
        // 账单的钱变了，医保清单必须跟着动：整单退 → 作废（已报盘的连带发 4102 撤回）；
        // 部分退 → 三个数不再成立，退回待结算等钱收齐后重新结算
        if (wholeBill) {
            insuranceSettlementService.voidByBill(bill.getId(), dto.getReason());
            // 出院结算整单退 = 撤销结算：钱全退、费用全冲之后，原结算单必须置作废，
            // 住院账上才不会再挂着一张"已退费"的结算单挡着重新结算
            if (BillTypeEnum.DISCHARGE.getCode().equals(bill.getBillType())) {
                BillVoidDTO voidDto = new BillVoidDTO();
                voidDto.setBillId(bill.getId());
                voidDto.setReason("退费重结：整单撤销原出院结算（" + dto.getReason() + "）");
                settlementBillService.voidBill(voidDto);
            }
        } else {
            insuranceSettlementService.resetByBill(bill.getId(), dto.getReason());
        }
        log.info("[退费] 账单 {} 红冲记账行 {} 条，冲减费用 ¥{}（患者实付 ¥{}）分 {} 笔原路退回，来源={} 原因：{}",
                bill.getBillNo(), refundLines.size(), refundTotal.toPlainString(), paidPart.toPlainString(),
                refunds.size(), source.getDesc(), dto.getReason());
        return toVOList(refunds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<BizPaymentTxnVO> refundByAmount(Long billId, BigDecimal amount, Integer sourceType, String reason) {
        if (billId == null) {
            throw new BusinessException("缺少账单");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessException("退款金额必须大于 0");
        }
        if (!TextUtil.hasText(reason)) {
            throw new BusinessException("缺少退费原因");
        }
        BizSettlementBill bill = settlementBillService.getById(billId);
        if (bill == null) {
            throw new BusinessException("账单不存在");
        }
        if (BillStatusEnum.VOIDED.getCode().equals(bill.getBillStatus())) {
            throw new BusinessException("账单已作废，没有可退的收款");
        }
        TxnSourceEnum source = TxnSourceEnum.fromCode(sourceType);
        if (source == null || !source.refundKind()) {
            throw new BusinessException("退费流水的来源必须是退费类（退费申请执行/收费处直退/退号联动/出院结算退差）");
        }
        BigDecimal net = NumUtil.scale(NumUtil.orZero(bill.getPaidAmount()).subtract(NumUtil.orZero(bill.getRefundAmount())), AMOUNT_SCALE);
        if (amount.compareTo(net) > 0) {
            throw new BusinessException("退款金额 " + amount.toPlainString() + " 超过该账单净已收 " + net.toPlainString());
        }
        BillRefundDTO dto = new BillRefundDTO();
        dto.setBillId(billId);
        dto.setReason(reason);
        List<BizPaymentTxn> refunds = payBackCashTxns(bill, NumUtil.scale(amount, AMOUNT_SCALE), source, dto);
        settlementBillService.refreshFromTxns(bill.getId());
        // 钱票同真：补结算后应缴变了（统筹/个账改由医保出），原票面与实收不符，票据同步作废待重开
        invoiceService.voidByBill(bill.getId(), "医保补结算差额退款，票据同步作废：" + reason);
        log.info("[补结算退款] 账单 {} 退现金 ¥{} 分 {} 笔原路退回，来源={} 原因：{}",
                bill.getBillNo(), amount.toPlainString(), refunds.size(), source.getDesc(), reason);
        return toVOList(refunds);
    }

    /**
     * 与 {@link #payBackEachOrigTxn} 同一套「按原收款流水逐笔原路退回」机器，差别只有一条铁律：
     * <b>跳过医保个账流水</b>——个账是医保账户里的钱（补结算刚划扣的那笔），差额退款只能退
     * 患者当场掏的现金/扫码部分，把个账流水也退了，医保账户和柜面两边就都对不上了。
     */
    private List<BizPaymentTxn> payBackCashTxns(BizSettlementBill bill, BigDecimal refundTotal,
                                                TxnSourceEnum source, BillRefundDTO dto) {
        BigDecimal left = refundTotal;
        List<BizPaymentTxn> refunds = new ArrayList<>();
        for (BizPaymentTxn orig : baseMapper.selectByBill(bill.getId())) {
            if (left.signum() <= 0) {
                break;
            }
            if (!PayDirectionEnum.CHARGE.getCode().equals(orig.getDirection())
                    || !PayTxnStatusEnum.SUCCESS.getCode().equals(orig.getTxnStatus())) {
                continue;
            }
            if (PaymentMethodEnum.INSURANCE_ACCOUNT.getCode().equals(orig.getPayMethod())) {
                continue;
            }
            BigDecimal refundable = NumUtil.scale(NumUtil.orZero(baseMapper.sumRefundableByTxn(orig.getId())), AMOUNT_SCALE);
            if (refundable.signum() <= 0) {
                continue;
            }
            BigDecimal part = refundable.compareTo(left) >= 0 ? left : refundable;
            refunds.add(refundOne(bill, orig, part, source, dto));
            left = NumUtil.scale(left.subtract(part), AMOUNT_SCALE);
        }
        if (left.signum() > 0) {
            throw new BusinessException("可退的收款流水不足，尚差 " + left.toPlainString() + "，请先核对支付流水");
        }
        return refunds;
    }

    // 住院预交金：bill_id 为空的收/退流水 + 住院资金账户（sql/140）

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean closeBill(Long billId, String reason, Integer sourceType) {
        BizSettlementBill bill = settlementBillService.getById(billId);
        if (bill == null) {
            return false;
        }
        // 作废/已退平的账单不再处理：撤销是幂等的，退号连点两下不能刷出第二笔退款
        if (BillStatusEnum.VOIDED.getCode().equals(bill.getBillStatus())
                || BillStatusEnum.REFUNDED.getCode().equals(bill.getBillStatus())) {
            return false;
        }
        if (!TextUtil.hasText(reason)) {
            throw new BusinessException("缺少撤销原因");
        }
        TxnSourceEnum source = TxnSourceEnum.fromCode(sourceType);
        if (source == null || !source.refundKind()) {
            source = TxnSourceEnum.DIRECT_REFUND;
        }

        // 记账行清单必须在撤销前拿：账单一作废就清空 bill_id，那时再也认不出这些行原本属于它
        List<BizFeeRecord> rows = feeRecordService.listByBill(billId);
        // 药品闸门：撤销也是退钱，药已发未退同样不能撤（挂号单没有处方锚点，天然放行）
        sourceAdvanceService.assertDrugReturnedForRefund(rows, "撤销账单");
        BigDecimal net = NumUtil.scale(NumUtil.orZero(bill.getPaidAmount()).subtract(NumUtil.orZero(bill.getRefundAmount())), AMOUNT_SCALE);

        BillRefundDTO refundDTO = new BillRefundDTO();
        refundDTO.setBillId(billId);
        refundDTO.setReason(reason);
        refundDTO.setSourceType(source.getCode());
        // 退的是「净已收」而不是「应收合计」：欠 100 只收了 40 的账单，渠道里只有 40 可退
        List<BizPaymentTxn> refunds = net.signum() > 0
                ? payBackEachOrigTxn(bill, net, source, refundDTO) : new ArrayList<>();

        // 账单镜像必须先跟着流水走，否则 voidBill 一看「还有净已收」就把作废挡回来
        settlementBillService.refreshFromTxns(billId);

        BillVoidDTO voidDTO = new BillVoidDTO();
        voidDTO.setBillId(billId);
        voidDTO.setReason(reason);
        settlementBillService.voidBill(voidDTO);
        // 整单撤销连带作废有效票（同退费口径：钱票同真同假）
        invoiceService.voidByBill(billId, "账单撤销，票据同步作废：" + reason);

        int reversed = 0;
        List<Long> reversedFeeIds = new ArrayList<>();
        for (BizFeeRecord row : rows) {
            if (NumUtil.orZero(row.getAmount()).signum() > 0 && !FeeStatusEnum.REVERSED.getCode().equals(row.getFeeStatus())) {
                feeRecordService.reverse(row.getId(), reason);
                reversedFeeIds.add(row.getId());
                reversed++;
            }
        }
        // 账单一作废就把 bill_id 清空了，只能按 ID 把这批行重捞一次（拿到的是红冲后的最新状态），
        // 让来源单据跟着退回未缴费 —— 否则整单退掉的处方还挂着「已缴费」，药房照发不误
        if (!reversedFeeIds.isEmpty()) {
            sourceAdvanceService.revertByRows(feeRecordService.listByIds(reversedFeeIds), reason);
        }
        log.info("[整单撤销] 账单 {} 退款 ¥{} 分 {} 笔，红冲记账行 {} 条，来源={} 原因：{}",
                bill.getBillNo(), net.toPlainString(), refunds.size(), reversed, source.getDesc(), reason);
        return true;
    }

    @Override
    public PageResult<BizPaymentTxnVO> selectPage(PaymentTxnPageQueryDTO query) {
        Page<BizPaymentTxn> page = this.page(new Page<>(query.getPageNum(), query.getPageSize()), buildWrapper(query));
        List<BizPaymentTxnVO> records = new ArrayList<>();
        for (BizPaymentTxn txn : page.getRecords()) {
            BizPaymentTxnVO vo = new BizPaymentTxnVO();
            BeanUtils.copyProperties(txn, vo);
            records.add(vo);
        }
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public List<BizPaymentTxn> listByBill(Long billId) {
        return baseMapper.selectByBill(billId);
    }

    @Override
    public List<BizPaymentTxnVO> listByBillVO(Long billId) {
        return toVOList(baseMapper.selectByBill(billId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int claimForShift(Long cashierId, LocalDateTime periodEnd, Long settlementId) {
        if (cashierId == null || periodEnd == null || settlementId == null) {
            throw new BusinessException("交班归集缺少参数");
        }
        BizPaymentTxn patch = new BizPaymentTxn();
        patch.setCashierSettlementId(settlementId);
        // 只挑还没被认领的：重复交班不会把上一个班认领的流水抢过来，
        // 也让本方法天然幂等 —— 归集是登记，不是重新划分。
        // 不设下界（见接口注释）：这一秒之后才到达的收款若不归下次交班，就永久没人认领。
        return baseMapper.update(patch, new LambdaUpdateWrapper<BizPaymentTxn>()
                .eq(BizPaymentTxn::getCashierId, cashierId)
                .eq(BizPaymentTxn::getTxnStatus, PayTxnStatusEnum.SUCCESS.getCode())
                .isNull(BizPaymentTxn::getCashierSettlementId)
                .le(BizPaymentTxn::getTxnTime, periodEnd));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizPaymentTxn prepayDeposit(PrepaySpec spec) {
        BigDecimal amount = requirePrepayAmount(spec);
        PaymentMethodEnum payMethod = PaymentMethodEnum.fromCode(spec.payMethod());
        if (payMethod == null) {
            throw new BusinessException("支付方式不合法");
        }
        if (payMethod == PaymentMethodEnum.BALANCE || payMethod == PaymentMethodEnum.INSURANCE_ACCOUNT) {
            // 拿院内余额去"充"预交金，钱没进过现金抽屉却在流水里成了收入，日结必然多出一块；
            // 医保个账是刷参保人卡扣的额度，它该出现在账单的自付侧，不是预交金来源
            throw new BusinessException("预交金充值只能用现金/微信/支付宝/银行卡/转账，不能用" + payMethod.getDesc());
        }
        LocalDateTime txnTime = spec.txnTime() == null ? LocalDateTime.now() : spec.txnTime();
        BizPaymentTxn txn = newTxn();
        txn.setTxnNo(redisSequenceService.generatePayTxnNo());
        // bill_id / bill_no 留空：这笔钱没有对应账单（为什么不为它造一张 0 元账单，见接口注释）
        txn.setPatientId(spec.patientId());
        txn.setPatientNo(spec.patientNo());
        txn.setPatientName(spec.patientName());
        txn.setEncounterType(EncounterTypeEnum.INPATIENT.getCode());
        txn.setEncounterId(spec.admissionId());
        txn.setDirection(PayDirectionEnum.CHARGE.getCode());
        txn.setPayMethod(payMethod.getCode());
        txn.setAmount(amount);
        txn.setTxnStatus(PayTxnStatusEnum.SUCCESS.getCode());
        txn.setSourceType(TxnSourceEnum.PREPAY.getCode());
        txn.setChannelTxnNo(TextUtil.cut(channelNoOf(payMethod, null, spec.channelTxnNo(), txn), W_CHANNEL_TXN_NO));
        txn.setCashierId(currentCashier());
        txn.setCashierName(UserUtils.getCurrentUser().getRealName());
        txn.setTxnTime(txnTime);
        txn.setTxnDate(txnTime.toLocalDate());
        txn.setReceiptNo(spec.receiptNo());
        txn.setRemark(spec.remark());
        this.save(txn);

        fundAccountService.apply(new FundAccountService.FundTxnSpec(
                AccountOwnerTypeEnum.ADMISSION.getCode(), spec.admissionId(),
                spec.patientId(), spec.patientNo(), spec.patientName(),
                AccountTxnTypeEnum.PREPAY_RECHARGE.getCode(), amount,
                spec.admissionId(), null, txn.getId(),
                payMethod.getCode(), txn.getTxnNo(), "住院预交金充值 " + txn.getTxnNo() + "（" + payMethod.getDesc() + "）"));
        log.info("[预交金收款] 入院 {} 流水 {} ¥{} 方式={} 收据={} 操作人={}", spec.admissionId(), txn.getTxnNo(),
                amount.toPlainString(), payMethod.getDesc(), spec.receiptNo(), txn.getCashierName());
        return txn;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<BizPaymentTxn> prepayRefund(PrepaySpec spec) {
        BigDecimal amount = requirePrepayAmount(spec);
        BigDecimal balance = NumUtil.scale(NumUtil.orZero(fundAccountService.admissionBalance(spec.admissionId())), AMOUNT_SCALE);
        if (amount.compareTo(balance) > 0) {
            throw new BusinessException("退款金额 " + amount.toPlainString() + " 超过当前预交金余额 "
                    + balance.toPlainString() + "，不能退款");
        }
        return refundPrepay(spec, amount, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<BizPaymentTxn> dischargeRemainder(PrepaySpec spec) {
        BigDecimal amount = requirePrepayAmount(spec);
        BigDecimal balance = NumUtil.scale(NumUtil.orZero(fundAccountService.admissionBalance(spec.admissionId())), AMOUNT_SCALE);
        if (amount.compareTo(balance) > 0) {
            throw new BusinessException("出院退差 " + amount.toPlainString() + " 超过住院账户余额 "
                    + balance.toPlainString() + "，请先核对本次结算");
        }
        return refundPrepay(spec, amount, true);
    }

    /**
     * 按原充值流水 FIFO 逐笔退回：一笔充值退一笔钱，退超了渠道侧就成了长款。
     */
    private List<BizPaymentTxn> refundPrepay(PrepaySpec spec, BigDecimal amount, boolean toPatientWallet) {
        BigDecimal left = amount;
        List<BizPaymentTxn> refunds = new ArrayList<>();
        for (BizPaymentTxn orig : baseMapper.selectPrepayDeposits(spec.admissionId())) {
            if (left.signum() <= 0) {
                break;
            }
            BigDecimal refundable = NumUtil.scale(NumUtil.orZero(baseMapper.sumRefundableByTxn(orig.getId())), AMOUNT_SCALE);
            if (refundable.signum() <= 0) {
                continue;
            }
            BigDecimal part = refundable.compareTo(left) >= 0 ? left : refundable;
            refunds.add(refundPrepayOne(spec, orig, part, toPatientWallet));
            left = NumUtil.scale(left.subtract(part), AMOUNT_SCALE);
        }
        if (left.signum() > 0) {
            // 账户说还有这么多钱，可退的充值流水却摊不完 —— 两边已经不一致，宁可拒绝也不许硬退
            throw new BusinessException("可退的预交金充值流水不足，尚差 " + left.toPlainString() + "，请先核对支付流水");
        }
        return refunds;
    }

    private BizPaymentTxn refundPrepayOne(PrepaySpec spec, BizPaymentTxn orig, BigDecimal amount, boolean toPatientWallet) {
        LocalDateTime txnTime = spec.txnTime() == null ? LocalDateTime.now() : spec.txnTime();
        String txnNo = redisSequenceService.generateRefundTxnNo();
        Integer origMethod = orig.getPayMethod();
        BizFundAccountTxn walletTxn = null;
        String channelRefundNo;
        if (toPatientWallet) {
            // 钱没离开医院，只是从这次住院的预交金搬到患者的院内余额账户
            walletTxn = fundAccountService.apply(new FundAccountService.FundTxnSpec(
                    AccountOwnerTypeEnum.PATIENT.getCode(), spec.patientId(),
                    spec.patientId(), spec.patientNo(), spec.patientName(),
                    AccountTxnTypeEnum.DISCHARGE_DIFF_IN.getCode(), amount,
                    null, null, null, PaymentMethodEnum.BALANCE.getCode(), txnNo,
                    "出院结算退差入账（入院 " + spec.admissionId() + "）"));
            channelRefundNo = walletTxn.getTxnNo();
        } else if (RefundMethodEnum.viaChannel(origMethod)) {
            // 渠道请求放在落库之前：失败就整笔回滚，不允许"台账冲了、钱没退出去"
            // 第三个参数必须是原收款流水的渠道号（预交金扫码充值存的就是渠道交易号），
            // 拿院内流水号去退，渠道只会答"交易不存在"
            PayRefundService.RefundReceipt receipt = payRefundService.refund(new PayRefundService.RefundRequest(
                    origMethod, orig.getTxnNo(), orig.getChannelTxnNo(), txnNo, amount, spec.remark()));
            if (receipt == null || !receipt.success()) {
                String err = receipt == null ? "渠道无响应" : receipt.errMsg();
                throw new BusinessException("渠道原路退回失败，本次预交金退款已撤销：" + TextUtil.cut(err, 200));
            }
            channelRefundNo = receipt.channelRefundNo();
        } else {
            // 现金由柜面点钞出去、转账人工退回，都不产生渠道号
            channelRefundNo = null;
        }

        Integer outMethod = toPatientWallet ? PaymentMethodEnum.BALANCE.getCode() : origMethod;
        BizPaymentTxn txn = newTxn();
        txn.setTxnNo(txnNo);
        txn.setPatientId(spec.patientId());
        txn.setPatientNo(spec.patientNo());
        txn.setPatientName(spec.patientName());
        txn.setEncounterType(EncounterTypeEnum.INPATIENT.getCode());
        txn.setEncounterId(spec.admissionId());
        txn.setDirection(PayDirectionEnum.REFUND.getCode());
        txn.setPayMethod(outMethod);
        txn.setAmount(amount.negate());
        txn.setTxnStatus(PayTxnStatusEnum.SUCCESS.getCode());
        txn.setOrigTxnId(orig.getId());
        // 退差与柜面退现分码值：前者钱没离开医院（不进点钞），后者离开了。
        // 混成 source_type=3 会让"柜面已退预交金"合计凭空多出一笔抽屉里没付过的钱
        txn.setSourceType(toPatientWallet ? TxnSourceEnum.DISCHARGE_DIFF.getCode() : TxnSourceEnum.PREPAY.getCode());
        txn.setRefundMethod(toPatientWallet ? RefundMethodEnum.BALANCE.getCode()
                : RefundMethodEnum.ofPayMethod(origMethod).getCode());
        txn.setChannelTxnNo(TextUtil.cut(channelRefundNo, W_CHANNEL_TXN_NO));
        txn.setCashierId(currentCashier());
        txn.setCashierName(UserUtils.getCurrentUser().getRealName());
        txn.setTxnTime(txnTime);
        txn.setTxnDate(txnTime.toLocalDate());
        txn.setRemark(spec.remark());
        this.save(txn);

        fundAccountService.apply(new FundAccountService.FundTxnSpec(
                AccountOwnerTypeEnum.ADMISSION.getCode(), spec.admissionId(),
                spec.patientId(), spec.patientNo(), spec.patientName(),
                AccountTxnTypeEnum.PREPAY_REFUND.getCode(), amount,
                spec.admissionId(), null, txn.getId(), outMethod, txnNo,
                (toPatientWallet ? "出院结算退差（" : "预交金退款 ") + txn.getTxnNo() + "）"));
        if (walletTxn != null) {
            // 两条账户流水指同一条支付流水：住院侧扣、患者侧入，缺任何一条这笔钱就凭空消失或多出来
            walletTxn.setPaymentTxnId(txn.getId());
            bizFundAccountTxnMapper.updateById(walletTxn);
        }
        log.info("[预交金退款] 入院 {} 流水 {} ¥{} 原流水={} 去向={} 操作人={}", spec.admissionId(), txn.getTxnNo(),
                amount.toPlainString(), orig.getTxnNo(), toPatientWallet ? "患者院内余额" : "原路退回", txn.getCashierName());
        return txn;
    }

    /**
     * 预交金入参底线：主体齐全 + 金额为正。
     *
     * <p>方向由调的方法决定，所以这里必须挡住负数 —— 传 -500 的"退款"在 FIFO 摊派下会退出不存在的钱。
     */
    private BigDecimal requirePrepayAmount(PrepaySpec spec) {
        if (spec == null || spec.admissionId() == null || spec.patientId() == null) {
            throw new BusinessException("预交金缺少住院账户主体（入院ID/患者ID）");
        }
        if (spec.amount() == null) {
            throw new BusinessException("缺少变动金额");
        }
        BigDecimal amount = NumUtil.scale(spec.amount(), AMOUNT_SCALE);
        if (amount.signum() <= 0) {
            throw new BusinessException("预交金金额必须大于 0，方向由接口决定（退款也传正数）");
        }
        return amount;
    }

    /**
     * 一笔收款 = 一行流水。渠道类先定好流水号，渠道号由它派生（对账时两边勾得上）。
     */
    private BizPaymentTxn chargeOne(BizSettlementBill bill, BillPayDTO.PayItem item, TxnSourceEnum source) {
        PaymentMethodEnum payMethod = PaymentMethodEnum.fromCode(item.getPayMethod());
        if (payMethod == null) {
            throw new BusinessException("支付方式不合法");
        }
        BigDecimal amount = NumUtil.scale(item.getAmount(), AMOUNT_SCALE);
        if (amount.signum() <= 0) {
            throw new BusinessException("收款金额必须大于 0");
        }

        // 扫码支付：调真实渠道
        String channelTxnNo = item.getChannelTxnNo();
        if (payMethod.channelBacked() && TextUtil.hasText(item.getAuthCode())) {
            ChargePayChannelService.PayResult result = chargePayChannelService.microPay(
                    item.getAuthCode(),
                    bill.getBillNo(),
                    amount,
                    "门诊缴费-" + bill.getBillNo(),
                    payMethod.getCode() == 2 ? 1 : 2  // 2-微信→channel=1, 3-支付宝→channel=2
            );
            if (!result.success()) {
                throw new BusinessException("支付失败: " + result.errMsg());
            }
            channelTxnNo = result.channelTxnNo();
        }

        String txnNo = redisSequenceService.generatePayTxnNo();
        BizFundAccountTxn accountTxn = null;
        if (payMethod == PaymentMethodEnum.BALANCE) {
            accountTxn = deductBalance(bill, item, amount, txnNo);
        }

        BizPaymentTxn txn = newTxn();
        txn.setTxnNo(txnNo);
        txn.setBillId(bill.getId());
        txn.setBillNo(bill.getBillNo());
        txn.setPatientId(bill.getPatientId());
        txn.setPatientNo(bill.getPatientNo());
        txn.setPatientName(bill.getPatientName());
        txn.setEncounterType(bill.getEncounterType());
        txn.setEncounterId(bill.getEncounterId());
        txn.setDirection(PayDirectionEnum.CHARGE.getCode());
        txn.setPayMethod(payMethod.getCode());
        txn.setAmount(amount);
        txn.setTxnStatus(PayTxnStatusEnum.SUCCESS.getCode());
        txn.setSourceType(source.getCode());
        txn.setChannelTxnNo(TextUtil.cut(channelNoOf(payMethod, accountTxn, channelTxnNo, txn), W_CHANNEL_TXN_NO));
        txn.setCashierId(currentCashier());
        txn.setCashierName(UserUtils.getCurrentUser().getRealName());
        txn.setTxnTime(LocalDateTime.now());
        txn.setTxnDate(LocalDate.now());
        txn.setReason(null);
        txn.setRemark(item.getRemark());
        this.save(txn);
        if (accountTxn != null) {
            // 账户流水与支付流水互相指认：缺任何一条都是"钱动了账没动"，同事务里补上指针
            accountTxn.setPaymentTxnId(txn.getId());
            bizFundAccountTxnMapper.updateById(accountTxn);
        }
        return txn;
    }

    /**
     * 余额支付：先扣账户（余额不足当场拒绝），再落收款流水。
     *
     * <p>门诊余额挂在<b>患者</b>名下、住院预交金挂在<b>入院</b>名下，所以账户主体跟着账单走。
     */
    private BizFundAccountTxn deductBalance(BizSettlementBill bill, BillPayDTO.PayItem item,
                                            BigDecimal amount, String payTxnNo) {
        boolean inpatient = EncounterTypeEnum.INPATIENT.getCode().equals(bill.getEncounterType());
        Integer ownerType = inpatient ? AccountOwnerTypeEnum.ADMISSION.getCode() : AccountOwnerTypeEnum.PATIENT.getCode();
        Long ownerId = item.getOwnerId() != null ? item.getOwnerId()
                : (inpatient ? bill.getEncounterId() : bill.getPatientId());
        if (ownerId == null) {
            throw new BusinessException("余额支付缺少账户主体");
        }
        return fundAccountService.apply(new FundAccountService.FundTxnSpec(
                ownerType, ownerId, bill.getPatientId(), bill.getPatientNo(), bill.getPatientName(),
                AccountTxnTypeEnum.BALANCE_PAY.getCode(), amount,
                inpatient ? bill.getEncounterId() : null, bill.getId(), null,
                PaymentMethodEnum.BALANCE.getCode(), payTxnNo, "账单 " + bill.getBillNo() + " 余额支付"));
    }

    /**
     * 收退流水的统一出口：把「必填且无默认值的列」在一个地方兜住。
     *
     * <p>本表这些列全部 NOT NULL 且不带默认值，插入时漏一个就是 1364 报错（整笔收款失败），
     * 所以新增此类列一律在这里给初值，不要散到四个调用点各写一遍。
     */
    private BizPaymentTxn newTxn() {
        BizPaymentTxn txn = new BizPaymentTxn();
        // 报盘撤销是退费走到医保侧之后才写的 1，新流水一律从「不涉及」起
        txn.setInsuranceCancelled(InsuranceCancelFlagEnum.NOT_INVOLVED.getCode());
        return txn;
    }

    /**
     * 渠道号口径：账户流水号（余额）＞ 调用方带回的真实交易号（患者端支付回调）＞ 柜面扫码的模拟号。
     *
     * <p>模拟号与 {@code PayChannelService} 生成渠道账单用的是同一套拼法，
     * 所以"渠道账单 ↔ 本地流水"的勾对链路能真命中；真渠道接入后走第二种，本方法不用改。
     */
    private String channelNoOf(PaymentMethodEnum payMethod, BizFundAccountTxn accountTxn,
                               String provided, BizPaymentTxn txn) {
        if (accountTxn != null) {
            return accountTxn.getTxnNo();
        }
        if (TextUtil.hasText(provided)) {
            return provided;
        }
        if (!payMethod.channelBacked()) {
            return null;
        }
        return "SIMU-" + payMethod.getCode() + "-" + LocalDate.now().format(DateFormats.COMPACT_DATE) + "-" + txn.getTxnNo();
    }

    /**
     * 按原收款流水逐笔退回：FIFO 吃掉每笔收款的可退余额，直到本次退费金额摊完。
     */
    private List<BizPaymentTxn> payBackEachOrigTxn(BizSettlementBill bill, BigDecimal refundTotal,
                                                   TxnSourceEnum source, BillRefundDTO dto) {
        BigDecimal left = refundTotal;
        List<BizPaymentTxn> refunds = new ArrayList<>();
        for (BizPaymentTxn orig : baseMapper.selectByBill(bill.getId())) {
            if (left.signum() <= 0) {
                break;
            }
            if (!PayDirectionEnum.CHARGE.getCode().equals(orig.getDirection())
                    || !PayTxnStatusEnum.SUCCESS.getCode().equals(orig.getTxnStatus())) {
                continue;
            }
            BigDecimal refundable = NumUtil.scale(NumUtil.orZero(baseMapper.sumRefundableByTxn(orig.getId())), AMOUNT_SCALE);
            if (refundable.signum() <= 0) {
                continue;
            }
            BigDecimal part = refundable.compareTo(left) >= 0 ? left : refundable;
            refunds.add(refundOne(bill, orig, part, source, dto));
            left = NumUtil.scale(left.subtract(part), AMOUNT_SCALE);
        }
        if (left.signum() > 0) {
            // 账单镜像说收过这么多钱，流水里却退不出来 —— 说明两边已经不一致，宁可拒绝也不许硬退
            throw new BusinessException("可退的收款流水不足，尚差 " + left.toPlainString() + "，请先核对支付流水");
        }
        return refunds;
    }

    private BizPaymentTxn refundOne(BizSettlementBill bill, BizPaymentTxn orig, BigDecimal amount,
                                    TxnSourceEnum source, BillRefundDTO dto) {
        PaymentMethodEnum payMethod = PaymentMethodEnum.fromCode(orig.getPayMethod());
        if (payMethod == null) {
            throw new BusinessException("原收款流水的支付方式无法识别，不能退费");
        }
        String txnNo = redisSequenceService.generateRefundTxnNo();
        RefundMethodEnum refundMethod = RefundMethodEnum.ofPayMethod(orig.getPayMethod());

        // 渠道请求放在落库之前：失败就整笔回滚，不允许出现"台账冲了、钱没退出去"
        String channelRefundNo = null;
        BizFundAccountTxn accountTxn = null;
        if (RefundMethodEnum.viaChannel(orig.getPayMethod())) {
            // 渠道认的是原收款流水上的渠道交易号，账单号只在院内有效
            PayRefundService.RefundReceipt receipt = payRefundService.refund(new PayRefundService.RefundRequest(
                    orig.getPayMethod(), bill.getBillNo(), orig.getChannelTxnNo(), txnNo, amount, dto.getReason()));
            if (receipt == null || !receipt.success()) {
                String err = receipt == null ? "渠道无响应" : receipt.errMsg();
                throw new BusinessException("渠道原路退回失败，本次退费已撤销：" + TextUtil.cut(err, 200));
            }
            channelRefundNo = receipt.channelRefundNo();
        } else if (payMethod == PaymentMethodEnum.BALANCE) {
            // 余额付的钱退回患者账户（不是柜面点钞）：账户必须同一时刻收到这笔入账，否则患者余额对不上
            accountTxn = refundBalance(bill, amount, txnNo);
            channelRefundNo = accountTxn.getTxnNo();
        }

        BizPaymentTxn txn = newTxn();
        txn.setTxnNo(txnNo);
        txn.setBillId(bill.getId());
        txn.setBillNo(bill.getBillNo());
        txn.setPatientId(bill.getPatientId());
        txn.setPatientNo(bill.getPatientNo());
        txn.setPatientName(bill.getPatientName());
        txn.setEncounterType(bill.getEncounterType());
        txn.setEncounterId(bill.getEncounterId());
        txn.setDirection(PayDirectionEnum.REFUND.getCode());
        txn.setPayMethod(orig.getPayMethod());
        txn.setAmount(amount.negate());
        txn.setTxnStatus(PayTxnStatusEnum.SUCCESS.getCode());
        txn.setOrigTxnId(orig.getId());
        txn.setSourceType(source.getCode());
        txn.setRefundMethod(refundMethod.getCode());
        txn.setChannelTxnNo(TextUtil.cut(channelRefundNo, W_CHANNEL_TXN_NO));
        txn.setCashierId(currentCashier());
        txn.setCashierName(UserUtils.getCurrentUser().getRealName());
        txn.setTxnTime(LocalDateTime.now());
        txn.setTxnDate(LocalDate.now());
        txn.setReason(dto.getReason());
        txn.setApplyId(dto.getApplyId());
        txn.setApplyNo(dto.getApplyNo());
        this.save(txn);
        if (accountTxn != null) {
            accountTxn.setPaymentTxnId(txn.getId());
            bizFundAccountTxnMapper.updateById(accountTxn);
        }
        return txn;
    }

    /**
     * 退费回补账户余额：门诊挂患者、住院挂入院，与扣用时同一个主体。
     */
    private BizFundAccountTxn refundBalance(BizSettlementBill bill, BigDecimal amount, String payTxnNo) {
        boolean inpatient = EncounterTypeEnum.INPATIENT.getCode().equals(bill.getEncounterType());
        return fundAccountService.apply(new FundAccountService.FundTxnSpec(
                inpatient ? AccountOwnerTypeEnum.ADMISSION.getCode() : AccountOwnerTypeEnum.PATIENT.getCode(),
                inpatient ? bill.getEncounterId() : bill.getPatientId(),
                bill.getPatientId(), bill.getPatientNo(), bill.getPatientName(),
                AccountTxnTypeEnum.BALANCE_REFUND.getCode(), amount,
                inpatient ? bill.getEncounterId() : null, bill.getId(), null,
                PaymentMethodEnum.BALANCE.getCode(), payTxnNo, "账单 " + bill.getBillNo() + " 退费回补余额"));
    }

    /**
     * 本次要冲减哪些记账行：给了ID按ID取（必须属于本账单），没给则整单全退。
     *
     * <p>账单行由调用方查一次传进来：判断「是不是整单退」要用同一份行数，查两次就可能得出两个答案。
     */
    private Map<Long, BizSettlementBillItem> itemByFeeId(List<BizSettlementBillItem> items) {
        Map<Long, BizSettlementBillItem> map = new HashMap<>();
        for (BizSettlementBillItem item : items) {
            map.put(item.getFeeRecordId(), item);
        }
        return map;
    }

    /**
     * 记账行金额里属于「患者自己掏的那部分」：行金额 − 行优惠 − 行统筹。
     *
     * <p>统筹不进柜面的钱箱，退款也不能从柜面退 —— 它由医保局后付，冲正在 4102 报盘侧。
     * 部分红冲（一行退过再退）时按本次冲减额占行原金额的比例摊，保证 Σ摊值 = 行患者实付。
     */
    private BigDecimal patientShare(BizSettlementBillItem item, BigDecimal reversed) {
        if (item == null) {
            return NumUtil.scale(NumUtil.orZero(reversed), AMOUNT_SCALE);
        }
        BigDecimal amount = NumUtil.orZero(item.getAmount());
        if (amount.signum() == 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal gross = NumUtil.orZero(reversed);
        BigDecimal discount = gross.multiply(NumUtil.orZero(item.getDiscountAmount())).divide(amount, AMOUNT_SCALE, RoundingMode.HALF_UP);
        BigDecimal pool = gross.multiply(NumUtil.orZero(item.getPoolAmount())).divide(amount, AMOUNT_SCALE, RoundingMode.HALF_UP);
        return NumUtil.scale(gross.subtract(discount).subtract(pool), AMOUNT_SCALE);
    }

    /**
     * 退费行解析：行级明细（{@code lines}，可带数量）优先，旧 {@code feeIds}（整行）次之，都空 = 整单全退。
     *
     * <p>每行都必须属于本账单："退别家的账"这种错，解析时拦下来比红冲写完再发现便宜。
     */
    private List<BillRefundDTO.RefundLine> resolveRefundLines(List<BizSettlementBillItem> items, BillRefundDTO dto) {
        List<Long> allowed = new ArrayList<>();
        for (BizSettlementBillItem item : items) {
            allowed.add(item.getFeeRecordId());
        }
        if (CollectionUtils.isEmpty(dto.getLines()) && CollectionUtils.isEmpty(dto.getFeeIds())) {
            if (allowed.isEmpty()) {
                throw new BusinessException("该账单没有账单行，无法退费");
            }
            return allowed.stream().map(id -> refundLineOf(id, null)).collect(Collectors.toList());
        }
        List<BillRefundDTO.RefundLine> lines = new ArrayList<>();
        if (!CollectionUtils.isEmpty(dto.getLines())) {
            for (BillRefundDTO.RefundLine line : dto.getLines()) {
                if (!allowed.contains(line.getFeeId())) {
                    throw new BusinessException("记账行 " + line.getFeeId() + " 不属于该账单，不能退");
                }
                lines.add(line);
            }
            return lines;
        }
        for (Long feeId : dto.getFeeIds()) {
            if (!allowed.contains(feeId)) {
                throw new BusinessException("记账行 " + feeId + " 不属于该账单，不能退");
            }
            lines.add(refundLineOf(feeId, null));
        }
        return lines;
    }

    private BizSettlementBill requirePayableBill(Long billId) {
        // FOR UPDATE 锁账单行：并发收款时后到的事务阻塞到前一个提交再重读，
        // 「收款合计 > 尚需缴纳」的校验才真正生效（等价于按账单加锁，不引入分布式锁）
        BizSettlementBill bill = settlementBillService.getByIdForUpdate(billId);
        BillStatusEnum status = BillStatusEnum.fromCode(bill.getBillStatus());
        if (status == null || !status.payable()) {
            throw new BusinessException("该账单" + BillStatusEnum.getLabel(bill.getBillStatus()) + "，不能收款");
        }
        assertRegistStillOpen(bill);
        return bill;
    }

    /**
     * 门诊账单回查挂号状态：已就诊/已退号/已过号/爽约/未就诊等终态号不再收<b>挂号费</b>。
     *
     * <p>这条闸只对挂号费结算单成立。诊间结算单（检查/检验/药品/治疗）本来就是
     * 「医生结诊出账 → 患者到收费窗口或自助机补缴」，结诊那一刻挂号已经置为已就诊，
     * 若照挂号费的规则一并拦下，患者全部费用都收不进来，收费台只剩一句
     * 「该挂号已已就诊，不能收款」——欠费补收在真实医院是常规动作，不能被拦。
     *
     * <p>住院账单与查不到挂号记录的历史单降级放行，不拦正常收款。
     */
    private void assertRegistStillOpen(BizSettlementBill bill) {
        if (!EncounterTypeEnum.OUTPATIENT.getCode().equals(bill.getEncounterType())
                || bill.getEncounterId() == null) {
            return;
        }
        if (!BillTypeEnum.REGISTRATION.getCode().equals(bill.getBillType())) {
            return;
        }
        RegistBriefVO regist = registFacadeService.findRegist(bill.getEncounterId());
        if (regist == null) {
            return;
        }
        if (AppointStatusEnum.isFinal(regist.getRegistStatus())) {
            throw new BusinessException("该挂号已" + AppointStatusEnum.getLabel(regist.getRegistStatus())
                    + "，不能收款；如需退费请到收费处办理");
        }
    }

    private Long currentCashier() {
        Long employeeId = UserUtils.getCurrentUser().getEmployeeId();
        return employeeId == null ? CASHIER_SYSTEM : employeeId;
    }

    private LambdaQueryWrapper<BizPaymentTxn> buildWrapper(PaymentTxnPageQueryDTO query) {
        String keyword = query.getKeyword();
        return new LambdaQueryWrapper<BizPaymentTxn>()
                .eq(query.getBillId() != null, BizPaymentTxn::getBillId, query.getBillId())
                .eq(query.getPatientId() != null, BizPaymentTxn::getPatientId, query.getPatientId())
                .eq(query.getDirection() != null, BizPaymentTxn::getDirection, query.getDirection())
                .eq(query.getPayMethod() != null, BizPaymentTxn::getPayMethod, query.getPayMethod())
                .eq(query.getTxnStatus() != null, BizPaymentTxn::getTxnStatus, query.getTxnStatus())
                .eq(query.getSourceType() != null, BizPaymentTxn::getSourceType, query.getSourceType())
                .eq(query.getCashierId() != null, BizPaymentTxn::getCashierId, query.getCashierId())
                .ge(query.getBeginDate() != null, BizPaymentTxn::getTxnDate, query.getBeginDate())
                .le(query.getEndDate() != null, BizPaymentTxn::getTxnDate, query.getEndDate())
                // 备注也参与检索：押金类流水（source_type=3 住院预交金）不区分渠道，
                // 「小程序微信充值（支付单 PAY…）」只在备注里 —— 不搜备注，财务就查不出今天小程序收了几笔押金
                .and(TextUtil.hasText(keyword), w -> w.like(BizPaymentTxn::getTxnNo, keyword)
                        .or().like(BizPaymentTxn::getBillNo, keyword)
                        .or().like(BizPaymentTxn::getPatientName, keyword)
                        .or().like(BizPaymentTxn::getChannelTxnNo, keyword)
                        .or().like(BizPaymentTxn::getRemark, keyword))
                .orderByDesc(BizPaymentTxn::getTxnTime)
                .orderByDesc(BizPaymentTxn::getId);
    }
}
