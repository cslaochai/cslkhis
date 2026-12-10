package com.his.charge.service.impl;

import com.his.charge.service.ChaipayChannelService;
import com.his.charge.service.PayRefundService;
import com.his.common.enums.PaymentMethodEnum;
import com.his.common.util.TextUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 支付渠道「原路退回」出口：收费侧退费的统一外发口。
 *
 * <p>财付宝已经接通真实退款（{@code /openapi/chaipay/trade/refund}）：按<b>渠道交易号</b>找回原交易，
 * 退多少由平台校验，失败就整笔回滚 —— 台账写了而钱没退出去，是退费里最不能接受的一种错。
 * 微信、支付宝、银行卡三条仍是本机桩（没有商户号/沙箱），只在日志里留痕，接线时同样替换这一段。
 */
@Slf4j
@Service
public class PayRefundServiceImpl implements PayRefundService {

    /**
     * 幂等表：院内退费单号 → 渠道退费流水号（仅桩渠道用；财付宝的幂等由平台按 out_refund_no 兜住）
     */
    private final Map<String, String> issued = new ConcurrentHashMap<>();

    private final ChaipayChannelService chaipayChannelService;

    public PayRefundServiceImpl(ChaipayChannelService chaipayChannelService) {
        this.chaipayChannelService = chaipayChannelService;
    }

    /**
     * 向渠道发起一笔退款。返回失败即视为"钱没退出去"，调用方必须回滚整笔退费，
     * 不能只把台账留着 —— 台账写出去就意味着账已经冲了。
     */
    public RefundReceipt refund(RefundRequest request) {
        if (request == null || !TextUtil.hasText(request.refundNo())) {
            return RefundReceipt.fail("缺少院内退费单号，渠道无法按单号幂等退款");
        }
        BigDecimal amount = request.amount();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return RefundReceipt.fail("退款金额必须大于 0，当前 " + amount);
        }
        PaymentMethodEnum payMethod = PaymentMethodEnum.fromCode(request.payMethod());
        boolean channelBacked = payMethod != null && payMethod.channelBacked();
        if (!channelBacked) {
            // 走到这里说明调用方绕过了 RefundMethodEnum.viaChannel：现金/余额/医保不该出现在商户平台。
            // 渠道三兄弟（微信/支付宝/银行卡）一律受理——银行卡是 POS 刷卡收款，退款走 POS 冲正，
            // 同样必须经过渠道口子；在这里拒掉它，等于让"原路退回"的口径三处打架（枚举说退、渠道说不退）。
            return RefundReceipt.fail("支付方式「" + (payMethod == null ? request.payMethod() : payMethod.getDesc())
                    + "」不走商户平台原路退回");
        }

        if (payMethod == PaymentMethodEnum.CHAIPAY) {
            return refundChaipay(request, amount);
        }

        String existing = issued.get(request.refundNo());
        if (existing != null) {
            log.info("[渠道退费口子] 幂等命中：退费单号 {} 已受理过，沿用渠道流水号 {}，不重复退款",
                    request.refundNo(), existing);
            return RefundReceipt.ok(existing);
        }

        // —— 其余渠道仍是桩：这一段打印就是"调商户平台退款接口"的占位，接了商户号后整块替换 ——
        String channelRefundNo = "SIMR-" + payMethod.getCode() + "-" + request.refundNo();
        issued.put(request.refundNo(), channelRefundNo);
        log.info("[渠道退费口子] ===== 模拟调商户平台原路退回 ===== 渠道={} 渠道原交易号={} 院内单号={} 退费单号={} 金额={} 原因={} → 渠道退费流水号={}",
                payMethod.getDesc(), TextUtil.trimToEmpty(request.channelTradeNo()), request.chargeNo(),
                request.refundNo(), amount, TextUtil.hasText(request.reason()) ? request.reason() : "收费处退费",
                channelRefundNo);
        return RefundReceipt.ok(channelRefundNo);
    }

    /**
     * 财付宝退款：真的发出去，失败就是失败。
     *
     * <p>不在这里做幂等缓存：平台按 out_refund_no 幂等，重试拿回的是同一笔退款结果；
     * 本地再记一层反而会在「第一次其实没退成」时把重试挡住。
     */
    private RefundReceipt refundChaipay(RefundRequest request, BigDecimal amount) {
        if (!TextUtil.hasText(request.channelTradeNo())) {
            return RefundReceipt.fail("该笔收款没有渠道交易号，无法原路退回（"
                    + TextUtil.trimToEmpty(request.chargeNo()) + "）");
        }
        try {
            String refundNo = chaipayChannelService.refund(
                    request.channelTradeNo(), request.refundNo(), amount, request.reason());
            return RefundReceipt.ok(refundNo);
        } catch (RuntimeException e) {
            log.error("[财付宝退款] 渠道退回失败 渠道原交易号={} 退费单号={} 金额={} err={}",
                    request.channelTradeNo(), request.refundNo(), amount, e.getMessage());
            return RefundReceipt.fail(TextUtil.trimToEmpty(e.getMessage()));
        }
    }
}