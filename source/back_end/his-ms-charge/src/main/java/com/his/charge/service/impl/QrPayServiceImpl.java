package com.his.charge.service.impl;

import com.his.charge.dto.QrPayCreateDTO;
import com.his.charge.entity.BizSettlementBill;
import com.his.charge.service.PaymentService;
import com.his.charge.service.QrPayService;
import com.his.charge.service.SettlementBillService;
import com.his.charge.vo.QrPayCreateVO;
import com.his.charge.vo.QrPayResultVO;
import com.his.common.enums.*;
import com.his.common.exception.BusinessException;
import com.his.common.support.SystemOperatorContext;
import com.his.common.util.DateFormats;
import com.his.common.util.NumUtil;
import com.his.common.util.PayQrCodeUtils;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.spi.dto.BillPayDTO;
import com.his.spi.dto.ChannelNotifyRecordDTO;
import com.his.spi.dto.PayOrderCreateDTO;
import com.his.charge.service.AlipayChannelService;
import com.his.charge.service.ChaipayChannelService;
import com.his.charge.config.ChaipayProperties;
import com.his.charge.service.ChargePayChannelService;
import com.his.charge.service.PayNotifyLogService;
import com.his.charge.service.PayOrderService;
import com.his.charge.service.PayRateLimitService;
import com.his.charge.service.WxPayChannelService;
import com.his.charge.service.PayChannelResult.TradeState;
import com.his.charge.support.AggregatedQrSupport;
import com.his.charge.support.PayQrCodeCache;
import com.his.charge.vo.PayOrderVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 收费台扫码收款实现。出码形态由 {@code pay.aggregated.alipay-qr-enabled} 决定：
 * 聚合形态 = 医院自有聚合网关地址 + 支付单号（一张码多平台可扫）；
 * 支付宝原生码形态 = 当面付 {@code alipay.trade.precreate} 返回的码串（只能被支付宝扫）。
 * 两种形态共用同一套「建单 → 轮询/通知 → 入账」链路，差别只在码串来源与建单渠道。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QrPayServiceImpl implements QrPayService {

    /**
     * 渠道协议应答原文（不是本库码值）：支付宝只看 body 是否等于 success，其余一律按失败重试。
     */
    private static final String NOTIFY_ACK = "success";
    private static final String NOTIFY_RETRY = "failure";

    private static final int QR_SIZE = 256;
    private static final int AMOUNT_SCALE = 2;

    /**
     * 同一张账单两次「必须重出码」之间的最小间隔（秒）。
     * 聚合码本身只是把支付单号拼进一个网关 URL，没有渠道网络开销，所以这道闸只防「连点/脚本刷」，
     * 不挡业务：缓存里已经有码的请求走不到这里（见 create 的第 1 道），切现金、点刷新、重开弹层都不会被它拦。
     */
    private static final int QR_ISSUE_INTERVAL_SECONDS = 20;

    /**
     * 单个收银员在一个统计窗口内允许的出码次数上限（防的是「换着账单批量刷」）。
     */
    private static final int QR_ISSUE_QUOTA_PER_WINDOW = 30;

    /**
     * 出码配额的统计窗口（秒）。固定窗口、自第一次出码起算，不滑动。
     */
    private static final int QR_ISSUE_QUOTA_WINDOW_SECONDS = 60;

    /**
     * 同一张支付单两次「真的去查单」之间的最小间隔（秒）。到账主要靠渠道通知，查单只是兜底。
     */
    private static final int CHANNEL_QUERY_INTERVAL_SECONDS = 5;

    /**
     * 出码间隔闸（key = 前缀 + 账单ID）、收银员配额闸、查单节流闸，
     * Redis 口径与 fail-open 策略统一收口在 {@link PayRateLimitFacadeService}，本类只定阈值与 key。
     */
    private static final String ISSUE_GATE_KEY_PREFIX = "his:pay:qr:issue:";
    private static final String ISSUE_QUOTA_KEY_PREFIX = "his:pay:qr:quota:";
    private static final String CHANNEL_QUERY_KEY_PREFIX = "his:pay:qr:query:";

    private final SettlementBillService settlementBillService;

    private final PaymentService paymentService;

    private final PayOrderService payOrderService;

    private final PayRateLimitService payRateLimitService;

    /**
     * 渠道侧动作出口：验签、主动查单、状态判定与通知留痕，收款事实只认这一层的答案
     */
    private final ChargePayChannelService chargePayChannelService;
    private final AlipayChannelService alipayChannelService;
    private final ChaipayChannelService chaipayChannelService;
    private final ChaipayProperties chaipayProperties;
    private final WxPayChannelService wxPayChannelService;
    private final PayNotifyLogService payNotifyLogService;

    /**
     * 聚合码出码与码串缓存出口（码串按支付单号缓存，聚合码一张单一个号，天然一对一）
     */
    private final AggregatedQrSupport aggregatedQrSupport;
    private final PayQrCodeCache payQrCodeCache;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QrPayCreateVO create(QrPayCreateDTO qrPayCreateDTO) {
        BizSettlementBill bill = settlementBillService.getById(qrPayCreateDTO.getBillId());
        if (bill == null) {
            throw new BusinessException("结算账单不存在：" + qrPayCreateDTO.getBillId());
        }
        if (Objects.equals(bill.getBillStatus(), BillStatusEnum.VOIDED.getCode())) {
            throw new BusinessException("账单已作废，不能收款：" + bill.getBillNo());
        }
        BigDecimal unpaid = unpaidOf(bill);
        if (unpaid.signum() <= 0) {
            throw new BusinessException("该账单已无应缴金额");
        }

        // 第 1 道：  位置必须在节流闸之前 —— 收银员点刷新、重开收款弹层、从现金切回扫码，最终都走这里；
        // 任何一次被闸拦下，都是把「码就在手里」说成「你点太快了」（现场看到的就是这句）。
        // 复用判据必须与建单写入的渠道一致：聚合形态渠道为 null，支付宝原生码形态渠道为支付宝，
        // 两边的待支付单靠 channel 列天然隔离，传错就是「明明有码却每次重出」并撞 20 秒间隔闸
        Integer cashierChannel = cashierChannel();
        PayOrderVO reusable = payOrderService.reusablePending(
                PayOrderBizTypeEnum.OUTPATIENT_PAY.getCode(), bill.getId(), cashierChannel, unpaid);
        if (reusable != null) {
            String cachedQrCode = payQrCodeCache.get(reusable.getPayNo());
            if (TextUtil.hasText(cachedQrCode)) {
                return toCreateVO(bill, reusable, cachedQrCode);
            }
        }

        // 第 2 道 间隔闸：只有真要去生成码才需要理由。key 按账单（一张账单只有一张聚合码），
        // 点刷新、重开弹层、现金切回扫码都走第 1 道缓存，走不到这里
        String gateKey = issueGateKey(bill.getId());
        Long retryAfter = payRateLimitService.intervalRetryAfter(gateKey, QR_ISSUE_INTERVAL_SECONDS);
        if (retryAfter != null) {
            throw new BusinessException("收款码正在重新生成，请 " + retryAfter + " 秒后再试");
        }

        // 第 3 道 人员配额：按收银员封顶次数，账单维度的间隔闸管不到「换个账单继续刷」
        payRateLimitService.assertQuota(ISSUE_QUOTA_KEY_PREFIX + UserUtils.getCurrentUser().getEmployeeId(),
                QR_ISSUE_QUOTA_PER_WINDOW, QR_ISSUE_QUOTA_WINDOW_SECONDS, "出码");

        // 本次没真把码出来就得把间隔闸的窗口退回去：建单、出码、画图任一步失败都不能让收银员干等 20 秒
        try {
            PayOrderCreateDTO orderSpec = aggregateOrderSpec(bill, unpaid);
            PayOrderService.CreateResult created = payOrderService.createPending(
                    new PayOrderService.CreateSpec(orderSpec.getBizType(), orderSpec.getBizId(), orderSpec.getPatientId(),
                            orderSpec.getPatientName(), orderSpec.getAmount(), orderSpec.getChannel(), orderSpec.getRemark()));
            PayOrderVO order = created.order();

            // 复用命中的单：码串在缓存里，取回本地画图，不再生成
            String qrCode = created.reused() ? payQrCodeCache.get(order.getPayNo()) : null;
            if (!TextUtil.hasText(qrCode)) {
                qrCode = issueQrCode(order);
                payQrCodeCache.put(order.getPayNo(), qrCode);
            }

            return toCreateVO(bill, order, qrCode);
        } catch (RuntimeException e) {
            payRateLimitService.release(gateKey);
            throw e;
        }
    }

    /**
     * 收费台建单入参：渠道随出码形态走 —— 聚合形态留空（渠道在患者扫码付款时由网关识别），
     * 支付宝原生码形态必须在建单时定为支付宝，否则查单走不到支付宝查单那一支，付了钱也确认不了。
     */
    private PayOrderCreateDTO aggregateOrderSpec(BizSettlementBill bill, BigDecimal unpaid) {
        Integer channel = cashierChannel();
        PayOrderCreateDTO spec = new PayOrderCreateDTO();
        spec.setBizType(PayOrderBizTypeEnum.OUTPATIENT_PAY.getCode());
        spec.setBizId(bill.getId());
        spec.setPatientId(bill.getPatientId());
        spec.setPatientName(bill.getPatientName());
        spec.setAmount(unpaid);
        spec.setChannel(channel);
        spec.setRemark("收费台扫码收款（" + (channel == null ? "聚合码" : PayChannelEnum.getLabelOrUnknown(channel) + "码")
                + "）账单 " + bill.getBillNo());
        return spec;
    }

    /**
     * 收费台出码的渠道口径：聚合形态 null（一码多平台，渠道在支付时确定），
     * 支付宝原生码形态为支付宝。建单、复用判据、查单分支三处必须同源。
     */
    /**
     * 收费台出码的渠道口径：chaipay 形态优先（配置开关），其次支付宝原生码，最后聚合码。
     * 建单、复用判据、查单分支三处必须同源。
     */
    private Integer cashierChannel() {
        if (chaipayProperties.isCashierEnabled()) {
            return PayChannelEnum.CHAIPAY.getCode();
        }
        return aggregatedQrSupport.isAlipayQrEnabled() ? PayChannelEnum.ALIPAY.getCode() : null;
    }

    /**
     * 出一张码：支付宝原生码形态走当面付预下单，码串可被支付宝直接扫；聚合形态仍是
     * 「医院收款页地址 + 支付单号」，不进任何渠道预下单。
     */
    private String issueQrCode(PayOrderVO order) {
        if (chaipayProperties.isCashierEnabled()) {
            return chaipayChannelService.precreate(order);
        }
        if (aggregatedQrSupport.isAlipayQrEnabled()) {
            return alipayChannelService.precreate(order);
        }
        return aggregatedQrSupport.buildQrContent(order.getPayNo());
    }

    /**
     * 关掉这张账单上所有待支付码（收银员切到现金、关掉收款弹层时调）。
     *
     * <p>一并释放出码闸与码串缓存：单都关了，那张码就不存在了，留着闸只会让「收不了现金、切回扫码」
     * 的收银员再干等 20 秒，留着缓存则会重画一张已关掉的码。
     */
    @Override
    public void closePendingByBill(Long billId) {
        if (billId == null) {
            throw new BusinessException("缺少账单");
        }
        int bizType = PayOrderBizTypeEnum.OUTPATIENT_PAY.getCode();
        for (PayOrderVO pending : payOrderService.listPendingByBiz(bizType, billId)) {
            payRateLimitService.release(issueGateKey(billId));
            payQrCodeCache.evict(pending.getPayNo());
        }
        payOrderService.closePendingByBiz(bizType, billId);
    }

    /**
     * 出码间隔闸的 key：按账单（一张账单只有一张聚合码，不需要渠道维度）。
     */
    private static String issueGateKey(Long billId) {
        return ISSUE_GATE_KEY_PREFIX + billId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QrPayResultVO queryResult(String payNo) {
        PayOrderVO order = payOrderService.getByPayNo(payNo);
        if (order == null) {
            throw new BusinessException("支付单不存在：" + payNo);
        }
        if (Objects.equals(order.getPayStatus(), PayOrderStatusEnum.PENDING.getCode())) {
            // 闸3 查单节流：同一张单 5 秒内问第二次纯属重复。被节流就只看本地状态
            if (payRateLimitService.allowsChannelQuery(CHANNEL_QUERY_KEY_PREFIX + payNo, CHANNEL_QUERY_INTERVAL_SECONDS)) {
                settleFromChannel(order);
                order = payOrderService.getByPayNo(payNo);
            }
        }
        if (Objects.equals(order.getPayStatus(), PayOrderStatusEnum.PENDING.getCode())) {
            // 过期未付由服务端关单（含渠道关单），前端据此渲染「已过期 + 刷新」；并发付款优先，关不动按最新状态返回
            payOrderService.closeExpiredIfPending(payNo);
            order = payOrderService.getByPayNo(payNo);
        }
        return toResultVO(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(String payNo) {
        payOrderService.closePending(payNo);
    }

    // ------------------------------------------------------------ 住院预交金扫码

    /**
     * 押金出码：与账单出码同一套闸（复用 → 间隔 → 配额），只是业务单换成「一次住院」。
     *
     * <p>必须走财付宝：押金没有账单可挂，聚合码形态（网关 URL + 支付单号）的入账侧
     * 只认账单收款，出成聚合码就等于钱收进来了、账落不下去。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public QrPayCreateVO createDeposit(DepositCreateSpec spec) {
        if (spec == null || spec.admissionId() == null) {
            throw new BusinessException("缺少入院记录");
        }
        if (!chaipayProperties.isCashierEnabled()) {
            throw new BusinessException("住院预交金扫码依赖财付宝收款（pay.chaipay.cashier-enabled=true），当前未启用");
        }
        BigDecimal amount = NumUtil.scale(spec.amount(), AMOUNT_SCALE);
        if (amount.signum() <= 0) {
            throw new BusinessException("充值金额必须大于 0");
        }
        int bizType = PayOrderBizTypeEnum.INPATIENT_DEPOSIT.getCode();
        Integer channel = PayChannelEnum.CHAIPAY.getCode();

        // 第 1 道 复用：同一次住院、同金额、未过期的码直接回原码（点刷新、关弹层重开都会走这里）
        PayOrderVO reusable = payOrderService.reusablePending(bizType, spec.admissionId(), channel, amount);
        if (reusable != null) {
            String cached = payQrCodeCache.get(reusable.getPayNo());
            if (TextUtil.hasText(cached)) {
                return toDepositCreateVO(spec, reusable, cached);
            }
        }

        // 第 2 道 间隔闸：按入院（一次住院同时只该挂一张押金码）
        String gateKey = ISSUE_GATE_KEY_PREFIX + "dep:" + spec.admissionId();
        Long retryAfter = payRateLimitService.intervalRetryAfter(gateKey, QR_ISSUE_INTERVAL_SECONDS);
        if (retryAfter != null) {
            throw new BusinessException("收款码正在重新生成，请 " + retryAfter + " 秒后再试");
        }

        // 第 3 道 人员配额
        payRateLimitService.assertQuota(ISSUE_QUOTA_KEY_PREFIX + UserUtils.getCurrentUser().getEmployeeId(),
                QR_ISSUE_QUOTA_PER_WINDOW, QR_ISSUE_QUOTA_WINDOW_SECONDS, "出码");

        try {
            PayOrderService.CreateResult created = payOrderService.createPending(
                    new PayOrderService.CreateSpec(bizType, spec.admissionId(), spec.patientId(), spec.patientName(),
                            amount, channel, "住院预交金扫码充值（入院 " + spec.admissionId() + "）"));
            PayOrderVO order = created.order();
            String qrCode = created.reused() ? payQrCodeCache.get(order.getPayNo()) : null;
            if (!TextUtil.hasText(qrCode)) {
                qrCode = chaipayChannelService.precreate(order);
                payQrCodeCache.put(order.getPayNo(), qrCode);
            }
            return toDepositCreateVO(spec, order, qrCode);
        } catch (RuntimeException e) {
            payRateLimitService.release(gateKey);
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QrPayResultVO queryDepositResult(String payNo) {
        PayOrderVO order = payOrderService.getByPayNo(payNo);
        if (order == null) {
            throw new BusinessException("支付单不存在：" + payNo);
        }
        if (!Objects.equals(order.getBizType(), PayOrderBizTypeEnum.INPATIENT_DEPOSIT.getCode())) {
            throw new BusinessException("该支付单不是住院预交金充值单：" + payNo);
        }
        if (Objects.equals(order.getPayStatus(), PayOrderStatusEnum.PENDING.getCode())) {
            if (payRateLimitService.allowsChannelQuery(CHANNEL_QUERY_KEY_PREFIX + payNo, CHANNEL_QUERY_INTERVAL_SECONDS)) {
                settleFromChannel(order);
                order = payOrderService.getByPayNo(payNo);
            }
        }
        if (Objects.equals(order.getPayStatus(), PayOrderStatusEnum.PENDING.getCode())) {
            payOrderService.closeExpiredIfPending(payNo);
            order = payOrderService.getByPayNo(payNo);
        }
        return toDepositResultVO(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeDeposit(String payNo) {
        payOrderService.closePending(payNo);
    }

    /**
     * 押金出码应答：billNo 留空（押金没有账单），余额由前端在成功后重新拉账户卡片。
     */
    private QrPayCreateVO toDepositCreateVO(DepositCreateSpec spec, PayOrderVO order, String qrCode) {
        String qrImage = PayQrCodeUtils.generateDataUri(qrCode, QR_SIZE);
        if (!TextUtil.hasText(qrImage)) {
            throw new BusinessException("二维码生成失败，请重试");
        }
        log.info("[预交金扫码] 出码 payNo={} 入院ID={} 患者={} 金额={} 操作人={}",
                order.getPayNo(), spec.admissionId(), spec.patientName(),
                order.getAmount().toPlainString(), UserUtils.getCurrentUser().getRealName());
        QrPayCreateVO vo = new QrPayCreateVO();
        vo.setPayNo(order.getPayNo());
        vo.setChannel(order.getChannel());
        vo.setAmount(order.getAmount());
        vo.setPatientName(spec.patientName());
        vo.setPayStatus(order.getPayStatus());
        vo.setQrImage(qrImage);
        vo.setExpireTime(order.getExpireTime());
        vo.setServerTime(LocalDateTime.now());
        return vo;
    }

    /**
     * 押金轮询应答：不复用账单那份 toResultVO —— 它按 bizId 去查结算账单，
     * 而押金单的 bizId 是入院ID，查出来会是一张风马牛不相及的账单。
     */
    private QrPayResultVO toDepositResultVO(PayOrderVO order) {
        QrPayResultVO vo = new QrPayResultVO();
        vo.setPayNo(order.getPayNo());
        vo.setPayStatus(order.getPayStatus());
        vo.setAmount(order.getAmount());
        vo.setPayTime(order.getPayTime());
        vo.setExpireTime(order.getExpireTime());
        vo.setServerTime(LocalDateTime.now());
        return vo;
    }

    @Override
    public void mockMarkPaid(String payNo, Integer channel) {
        PayOrderVO order = payOrderService.getByPayNo(payNo);
        if (order == null) {
            throw new BusinessException("支付单不存在：" + payNo);
        }
        if (!aggregatedQrSupport.isMockEnabled()) {
            throw new BusinessException(
                    "聚合收款处于真实模式（pay.aggregated.mock-enabled=false），拒绝模拟收款：" + payNo);
        }
        // 不传渠道默认支付宝：收费台现在出的是支付宝原生码，模拟收款默认就该落在支付宝，
        // 落成微信会让资金流水与患者实际付款渠道对不上（对账时这条要单独解释）
        Integer ch = channel != null ? channel : PayChannelEnum.ALIPAY.getCode();
        aggregatedQrSupport.markMockPaid(payNo, ch, order.getAmount());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String confirmByAlipayNotify(Map<String, String> params) {
        // 留痕必须拍在验签之前：渠道 SDK 拼签名串时会把传入 Map 里的 sign/sign_type 就地摘掉，
        // 验签之后再序列化，恰好丢掉「它到底拿什么签的」这两个排查伪造通知时最要紧的键
        Map<String, String> rawNotify = params == null ? Map.of() : new LinkedHashMap<>(params);
        String payNo = params == null ? null : params.get("out_trade_no");

        // 闸1 身份：签名由支付宝私钥产出，改一个字节签名就断；再认 app_id，别人的应用签得再对也不是本应用的收款
        if (!alipayChannelService.verifyNotify(params)) {
            log.warn("[支付宝回调·收费侧] 验签未通过，不入账 payNo={}", payNo);
            recordChargeNotify(PayNotifyResultEnum.SIGN_INVALID, NOTIFY_RETRY, false,
                    "验签未通过（签名或 app_id 不符）", rawNotify);
            return NOTIFY_RETRY;
        }
        // 「未付款」的通知（用户取消、交易超时关闭）是合法通知：确认收到即可
        if (!alipayChannelService.isPaidStatus(params.get("trade_status"))) {
            log.info("[支付宝回调·收费侧] 交易未处于已付款状态 payNo={} tradeStatus={}", payNo, params.get("trade_status"));
            recordChargeNotify(PayNotifyResultEnum.NOT_PAID, NOTIFY_ACK, true,
                    "交易状态未达实收：" + TextUtil.trimToEmpty(params.get("trade_status")), rawNotify);
            return NOTIFY_ACK;
        }

        // 闸2 归属：单号必须是我方生成的。
        // 聚合码单出码时渠道为 null（渠道在支付时才定），只要是本应用的通知就认，
        // 已明确登记过渠道（小程序等）的单则必须渠道一致
        PayOrderVO order = payOrderService.getByPayNo(payNo);
        if (order == null) {
            log.error("[支付宝回调·收费侧] 通知里的支付单不存在，疑似跨系统串单 payNo={} tradeNo={}", payNo, params.get("trade_no"));
            recordChargeNotify(PayNotifyResultEnum.ORDER_MISSING, NOTIFY_RETRY, true,
                    "支付单不存在，疑似跨系统串单", rawNotify);
            return NOTIFY_RETRY;
        }
        if (order.getChannel() != null && !Objects.equals(order.getChannel(), PayChannelEnum.ALIPAY.getCode())) {
            // 支付宝通知了一张登记为别的渠道的单：配错回调地址或报文串单，绝不能用支付宝的钱去销微信的账
            log.error("[支付宝回调·收费侧] 支付单渠道不是支付宝，拒入账 payNo={} orderChannel={}",
                    payNo, PayChannelEnum.getLabelOrUnknown(order.getChannel()));
            recordChargeNotify(PayNotifyResultEnum.CHANNEL_MISMATCH, NOTIFY_RETRY, true,
                    "支付单渠道不是支付宝：" + PayChannelEnum.getLabelOrUnknown(order.getChannel()), rawNotify);
            return NOTIFY_RETRY;
        }

        // 闸3 金额格式：total_amount 必须是合法数字
        BigDecimal notifyAmount;
        try {
            notifyAmount = new BigDecimal(TextUtil.trimToEmpty(params.get("total_amount")))
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            log.error("[支付宝回调·收费侧] total_amount 不是合法金额，不入账 payNo={} raw={}",
                    payNo, params.get("total_amount"));
            recordChargeNotify(PayNotifyResultEnum.AMOUNT_INVALID, NOTIFY_RETRY, true,
                    "total_amount 不是合法金额：" + TextUtil.trimToEmpty(params.get("total_amount")), rawNotify);
            return NOTIFY_RETRY;
        }

        // 回调这一侧没有登录态，收款流水必须写清是谁收的：唯一可归因的事实是「这张码是谁开出来的」
        SystemOperatorContext.bindEmployee(order.getCashierId(), TextUtil.trimToEmpty(order.getCashierName()));
        try {
            // 闸4 幂等翻转 + 金额逐字比对在支付单服务里，与患者端回调共用同一套口径
            PayOrderVO paid = payOrderService.confirmPaid(payNo, PayChannelEnum.ALIPAY.getCode(),
                    notifyAmount, params.get("trade_no"));
            if (paid == null) {
                log.info("[支付宝回调·收费侧] 支付单已入账，重复通知直接应答 payNo={}", payNo);
                recordChargeNotify(PayNotifyResultEnum.DUPLICATED, NOTIFY_ACK, true,
                        "支付单早已入账，本次为重复通知", rawNotify);
                return NOTIFY_ACK;
            }
            bookBill(paid);
            log.info("[支付宝回调·收费侧] 已入账 payNo={} tradeNo={}", payNo, params.get("trade_no"));
            recordChargeNotify(PayNotifyResultEnum.BOOKED, NOTIFY_ACK, true, null, rawNotify);
            return NOTIFY_ACK;
        } catch (RuntimeException e) {
            recordChargeNotify(PayNotifyResultEnum.BOOK_FAILED, NOTIFY_RETRY, true,
                    "入账失败：" + TextUtil.trimToEmpty(e.getMessage()), rawNotify);
            throw e;
        } finally {
            SystemOperatorContext.clear();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String confirmByChaipayNotify(Map<String, String> params) {
        Map<String, String> rawNotify = params == null ? Map.of() : new LinkedHashMap<>(params);
        String payNo = params == null ? null : params.get("out_trade_no");

        // 闸1 身份：验签 + app_id 归属。验签前先把原始报文留痕（SDK 类工具会就地摘掉 sign）
        if (!chaipayChannelService.verifyNotify(params)) {
            log.warn("[chaipay回调·收费侧] 验签未通过，不入账 payNo={}", payNo);
            recordChargeNotify(PayNotifyResultEnum.SIGN_INVALID, NOTIFY_RETRY, false,
                    "验签未通过（签名或 app_id 不符）", rawNotify);
            return NOTIFY_RETRY;
        }
        if (!chaipayChannelService.isPaidStatus(params.get("trade_status"))) {
            log.info("[chaipay回调·收费侧] 交易未处于已付款状态 payNo={} tradeStatus={}", payNo, params.get("trade_status"));
            recordChargeNotify(PayNotifyResultEnum.NOT_PAID, NOTIFY_ACK, true,
                    "交易状态未达实收：" + TextUtil.trimToEmpty(params.get("trade_status")), rawNotify);
            return NOTIFY_ACK;
        }

        // 闸2 归属：单必须是我方开的，且登记渠道不能是别家
        PayOrderVO order = payOrderService.getByPayNo(payNo);
        if (order == null) {
            log.error("[chaipay回调·收费侧] 支付单不存在，疑似跨系统串单 payNo={} tradeNo={}", payNo, params.get("trade_no"));
            recordChargeNotify(PayNotifyResultEnum.ORDER_MISSING, NOTIFY_RETRY, true,
                    "支付单不存在，疑似跨系统串单", rawNotify);
            return NOTIFY_RETRY;
        }
        if (order.getChannel() != null && !Objects.equals(order.getChannel(), PayChannelEnum.CHAIPAY.getCode())) {
            log.error("[chaipay回调·收费侧] 支付单渠道不是 chaipay，拒入账 payNo={} orderChannel={}",
                    payNo, PayChannelEnum.getLabelOrUnknown(order.getChannel()));
            recordChargeNotify(PayNotifyResultEnum.CHANNEL_MISMATCH, NOTIFY_RETRY, true,
                    "支付单渠道不是 chaipay：" + PayChannelEnum.getLabelOrUnknown(order.getChannel()), rawNotify);
            return NOTIFY_RETRY;
        }

        // 闸3 金额格式
        BigDecimal notifyAmount;
        try {
            notifyAmount = new BigDecimal(TextUtil.trimToEmpty(params.get("total_amount")))
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            log.error("[chaipay回调·收费侧] total_amount 不是合法金额，不入账 payNo={} raw={}",
                    payNo, params.get("total_amount"));
            recordChargeNotify(PayNotifyResultEnum.AMOUNT_INVALID, NOTIFY_RETRY, true,
                    "total_amount 不是合法金额：" + TextUtil.trimToEmpty(params.get("total_amount")), rawNotify);
            return NOTIFY_RETRY;
        }

        SystemOperatorContext.bindEmployee(order.getCashierId(), TextUtil.trimToEmpty(order.getCashierName()));
        try {
            // 闸4 幂等翻转 + 金额逐分比对，全部复用支付单服务的统一口径
            PayOrderVO paid = payOrderService.confirmPaid(payNo, PayChannelEnum.CHAIPAY.getCode(),
                    notifyAmount, params.get("trade_no"));
            if (paid == null) {
                log.info("[chaipay回调·收费侧] 支付单已入账，重复通知直接应答 payNo={}", payNo);
                recordChargeNotify(PayNotifyResultEnum.DUPLICATED, NOTIFY_ACK, true,
                        "支付单早已入账，本次为重复通知", rawNotify);
                return NOTIFY_ACK;
            }
            bookBill(paid);
            log.info("[chaipay回调·收费侧] 已入账 payNo={} tradeNo={}", payNo, params.get("trade_no"));
            recordChargeNotify(PayNotifyResultEnum.BOOKED, NOTIFY_ACK, true, null, rawNotify);
            return NOTIFY_ACK;
        } catch (RuntimeException e) {
            recordChargeNotify(PayNotifyResultEnum.BOOK_FAILED, NOTIFY_RETRY, true,
                    "入账失败：" + TextUtil.trimToEmpty(e.getMessage()), rawNotify);
            throw e;
        } finally {
            SystemOperatorContext.clear();
        }
    }

    /**
     * 收费台通知出口的留痕收口：报文里能自取的字段全交给实现方提取，本方只声明「怎么处理到哪一步」。
     */
    private void recordChargeNotify(PayNotifyResultEnum result, String ackBody, boolean signVerified,
                                    String errorMsg, Map<String, String> params) {
        ChannelNotifyRecordDTO dto = new ChannelNotifyRecordDTO();
        dto.setNotifyScene(PayNotifySceneEnum.CASHIER_QR.getCode());
        dto.setNotifyResult(result.getCode());
        dto.setAckBody(ackBody);
        dto.setSignVerified(signVerified);
        dto.setErrorMsg(errorMsg);
        dto.setNotifyParams(params);
        payNotifyLogService.recordChannelNotify(dto);
    }

    @Override
    public String confirmByWxNotify(String body) {
        log.error("[微信回调·收费侧] 微信通知通道未接通（Native 出码与 V3 验签解密均未实现），本次通知不受理");
        // 微信 V3 是加密报文，解密前取不出任何字段，原文整体留痕
        ChannelNotifyRecordDTO dto = new ChannelNotifyRecordDTO();
        dto.setNotifyScene(PayNotifySceneEnum.CASHIER_QR.getCode());
        dto.setNotifyResult(PayNotifyResultEnum.REJECTED.getCode());
        dto.setAckBody(NOTIFY_RETRY);
        dto.setChannel(PayChannelEnum.WECHAT.getCode());
        dto.setSignVerified(false);
        dto.setErrorMsg("微信通知通道未接通，不受理");
        dto.setRawBody(body);
        payNotifyLogService.recordChannelNotify(dto);
        return NOTIFY_RETRY;
    }

    /**
     * 渠道查单兜底入账：公网回调断了也要把患者已付的钱记上账。
     */
    private void settleFromChannel(PayOrderVO order) {
        if (order.getChannel() == null) {
            // 聚合码单：渠道在支付时才定，查单走聚合模拟存储（真实模式返回 null，靠网关通知入账）
            AggregatedQrSupport.AggPaidInfo info = aggregatedQrSupport.queryMockPaid(order.getPayNo());
            if (info == null) {
                return;
            }
            confirmAndBook(order, info.channel(), mockTradeNo(order.getPayNo(), info.channel()), info.amount());
            return;
        }
        if (Objects.equals(order.getChannel(), PayChannelEnum.CHAIPAY.getCode())) {
            // chaipay 形态：码只可能被 chaipay 扫，查单直接问 chaipay；联调期仍允许 mock 顶替
            if (aggregatedQrSupport.isMockEnabled()) {
                AggregatedQrSupport.AggPaidInfo mockInfo = aggregatedQrSupport.queryMockPaid(order.getPayNo());
                if (mockInfo != null) {
                    confirmAndBook(order, PayChannelEnum.CHAIPAY.getCode(),
                            mockTradeNo(order.getPayNo(), PayChannelEnum.CHAIPAY.getCode()), mockInfo.amount());
                    return;
                }
            }
            TradeState state = chaipayChannelService.queryTrade(order.getPayNo());
            if (state == null || !chaipayChannelService.isPaidStatus(state.tradeStatus())) {
                return;
            }
            confirmAndBook(order, PayChannelEnum.CHAIPAY.getCode(), state.tradeNo(), state.totalAmount());
            return;
        }
        if (Objects.equals(order.getChannel(), PayChannelEnum.ALIPAY.getCode())) {
            // 支付宝原生码形态下这张单渠道已定死，不再走上面那支聚合模拟存储；
            // 但联调期仍要能用 mock 标记顶替一次真实付款（没有沙箱钱包/安卓机时唯一的验收手段）。
            // 真实模式（mock-enabled=false）这段整体不生效，只认渠道查单。
            if (aggregatedQrSupport.isMockEnabled()) {
                AggregatedQrSupport.AggPaidInfo mockInfo = aggregatedQrSupport.queryMockPaid(order.getPayNo());
                if (mockInfo != null) {
                    confirmAndBook(order, PayChannelEnum.ALIPAY.getCode(),
                            mockTradeNo(order.getPayNo(), PayChannelEnum.ALIPAY.getCode()), mockInfo.amount());
                    return;
                }
            }
            // 查单是网络调用，留在本事务里是为了让「翻转 + 记账」保持原子
            TradeState state = alipayChannelService.queryTrade(order.getPayNo());
            if (state == null || !alipayChannelService.isPaidStatus(state.tradeStatus())) {
                return;
            }
            confirmAndBook(order, PayChannelEnum.ALIPAY.getCode(), state.tradeNo(), state.totalAmount());
            return;
        }
        if (Objects.equals(order.getChannel(), PayChannelEnum.WECHAT.getCode())) {
            TradeState state = wxPayChannelService.queryTrade(order.getPayNo());
            if (state == null || !wxPayChannelService.isPaidStatus(state.tradeStatus())) {
                return;
            }
            confirmAndBook(order, PayChannelEnum.WECHAT.getCode(), state.tradeNo(), state.totalAmount());
            return;
        }
        throw new BusinessException("该渠道暂不支持主动查单，请等待渠道回调："
                + PayChannelEnum.getLabelOrUnknown(order.getChannel()));
    }

    private void confirmAndBook(PayOrderVO order, Integer channel, String channelTxnNo, BigDecimal channelAmount) {
        PayOrderVO paid = payOrderService.confirmPaid(order.getPayNo(), channel, channelAmount, channelTxnNo);
        if (paid != null) {
            bookBill(paid);
        }
        log.info("[扫码收款] 查单兜底入账 payNo={} channel={}", order.getPayNo(), channel);
    }

    /**
     * 到账入账：给账单记一笔渠道收款流水（与柜面现金同一个入口，只是来源写「收费台收款」、带上渠道交易号）。
     */
    private void bookBill(PayOrderVO order) {
        if (Objects.equals(order.getBizType(), PayOrderBizTypeEnum.INPATIENT_DEPOSIT.getCode())) {
            bookDeposit(order);
            return;
        }
        if (!Objects.equals(order.getBizType(), PayOrderBizTypeEnum.OUTPATIENT_PAY.getCode())) {
            throw new BusinessException("该支付单不是账单收款单，无法入账：" + order.getPayNo());
        }
        BizSettlementBill bill = settlementBillService.getById(order.getBizId());
        if (bill == null) {
            throw new BusinessException("账单收款推进失败：结算账单不存在（" + order.getBizId() + "）");
        }
        PaymentMethodEnum payMethod = PayChannelEnum.payMethodOf(order.getChannel());
        if (payMethod == null) {
            // 兜成现金等于把渠道收的钱塞进抽屉，当天清点必然多出一笔说不清的差额
            throw new BusinessException("渠道无对应收款方式，不入账："
                    + PayChannelEnum.getLabelOrUnknown(order.getChannel()));
        }
        BigDecimal amount = unpaidOf(bill).min(order.getAmount());
        if (amount.signum() <= 0) {
            log.error("[扫码收款] 账单 {} 已无应缴但渠道实收 ￥{}（支付单 {}），钱已进渠道、本地未销账，请走退费或日结勾对",
                    bill.getId(), order.getAmount().toPlainString(), order.getPayNo());
            return;
        }

        BillPayDTO dto = new BillPayDTO();
        dto.setBillId(bill.getId());
        dto.setSourceType(TxnSourceEnum.CASHIER.getCode());
        BillPayDTO.PayItem item = new BillPayDTO.PayItem();
        item.setPayMethod(payMethod.getCode());
        item.setAmount(amount);
        item.setChannelTxnNo(order.getOutTradeNo());
        item.setRemark("收费台扫码收款 支付单 " + order.getPayNo());
        dto.setItems(List.of(item));
        paymentService.pay(dto);
        log.info("[扫码收款] 已入账 payNo={} billId={} amount=￥{}",
                order.getPayNo(), bill.getId(), amount.toPlainString());
    }

    /**
     * 押金入账：走预交金充值入口（与柜面现金充值同一套流水、同一个住院账户），
     * 只是来源写「收费台扫码」并带上渠道交易号。
     *
     * <p>渠道交易号必须落：押金退款要原路退回，靠它找渠道那笔钱；
     * 不带的话退费只能退现金，收银台当天抽屉里就多出一笔说不清的现金。
     */
    private void bookDeposit(PayOrderVO order) {
        PaymentMethodEnum payMethod = PayChannelEnum.payMethodOf(order.getChannel());
        if (payMethod == null) {
            throw new BusinessException("渠道无对应收款方式，不入账："
                    + PayChannelEnum.getLabelOrUnknown(order.getChannel()));
        }
        if (!TextUtil.hasText(order.getOutTradeNo())) {
            // 没有渠道交易号意味着这笔钱无法原路退回，宁可入账失败让渠道重试，也不制造一笔退不回去的钱
            throw new BusinessException("押金入账缺少渠道交易号：" + order.getPayNo());
        }
        PaymentService.PrepaySpec spec = new PaymentService.PrepaySpec(
                order.getBizId(), order.getPatientId(), null, order.getPatientName(),
                order.getAmount(), payMethod.getCode(), null, order.getOutTradeNo(),
                order.getPayTime(), "收费台扫码预交金（支付单 " + order.getPayNo() + "）");
        paymentService.prepayDeposit(spec);
        log.info("[预交金扫码] 已入账 payNo={} 入院ID={} 金额=￥{} 渠道交易号={}",
                order.getPayNo(), order.getBizId(), order.getAmount().toPlainString(), order.getOutTradeNo());
    }

    /**
     * 模拟交易号：与柜面扫码在本地流水上用的拼法一致，便于「渠道账单 ↔ 本地流水」勾对；
     * SIMU- 前缀一眼表明它不是商户平台给出的号。
     */
    private String mockTradeNo(String payNo, Integer channel) {
        return "SIMU-" + channel + "-" + LocalDate.now().format(DateFormats.COMPACT_DATE) + "-" + payNo;
    }

    /**
     * 出码应答：码串本地画成图片。画图是本机 CPU 的活，复用路径到此为止，不再出网。
     *
     * <p>billNo/patientName 是核对基准：前端弹层头部必须改用这两个返回值渲染，
     * 不许继续显示列表行的 props 旧值——否则前端传错 billId 时，
     * 界面显示 A 患者、手里是 B 患者的码，全程静默。
     */
    private QrPayCreateVO toCreateVO(BizSettlementBill bill, PayOrderVO order, String qrCode) {
        String qrImage = PayQrCodeUtils.generateDataUri(qrCode, QR_SIZE);
        if (!TextUtil.hasText(qrImage)) {
            throw new BusinessException("二维码生成失败，请重试");
        }
        log.info("[扫码收款] 出码 payNo={} 账单={} 患者={} 应缴={} 操作人={}",
                order.getPayNo(), bill.getBillNo(), bill.getPatientName(),
                order.getAmount().toPlainString(), UserUtils.getCurrentUser().getRealName());
        QrPayCreateVO vo = new QrPayCreateVO();
        vo.setPayNo(order.getPayNo());
        vo.setChannel(order.getChannel());
        vo.setAmount(order.getAmount());
        vo.setBillNo(bill.getBillNo());
        vo.setPatientName(bill.getPatientName());
        vo.setPayStatus(order.getPayStatus());
        vo.setQrImage(qrImage);
        vo.setExpireTime(order.getExpireTime());
        vo.setServerTime(LocalDateTime.now());
        return vo;
    }

    private BigDecimal unpaidOf(BizSettlementBill bill) {
        return NumUtil.scale(NumUtil.orZero(bill.getPayableAmount()).subtract(NumUtil.orZero(bill.getPaidAmount())),
                AMOUNT_SCALE);
    }

    private QrPayResultVO toResultVO(PayOrderVO order) {
        QrPayResultVO vo = new QrPayResultVO();
        vo.setPayNo(order.getPayNo());
        vo.setPayStatus(order.getPayStatus());
        vo.setAmount(order.getAmount());
        vo.setPayTime(order.getPayTime());
        vo.setExpireTime(order.getExpireTime());
        vo.setServerTime(LocalDateTime.now());
        vo.setBillId(order.getBizId());
        BizSettlementBill bill = settlementBillService.getById(order.getBizId());
        vo.setUnpaidAmount(bill == null ? null : unpaidOf(bill));
        return vo;
    }
}
