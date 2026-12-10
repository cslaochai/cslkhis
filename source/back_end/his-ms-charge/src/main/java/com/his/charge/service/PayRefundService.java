package com.his.charge.service;

import java.io.Serializable;
import java.math.BigDecimal;

public interface PayRefundService {

    RefundReceipt refund(RefundRequest request);


    /**
     * 退费请求。
     *
     * @param payMethod      原收款方式（决定这笔钱从哪个口子出去）
     * @param chargeNo       院内业务单号（账单号/预交流水号），仅用于日志与排障
     * @param channelTradeNo 原收款的<b>渠道交易号</b>：渠道退款按它找原交易，
     *                       拿业务单号去退必然「交易不存在」——这是原路退回最容易错的一处
     * @param refundNo       院内退费单号，渠道按它幂等
     */
    public record RefundRequest(Integer payMethod, String chargeNo, String channelTradeNo, String refundNo,
                                BigDecimal amount, String reason) implements Serializable {
    }


    public record RefundReceipt(boolean success, String channelRefundNo, String errMsg) implements Serializable {

        public static RefundReceipt ok(String channelRefundNo) {
            return new RefundReceipt(true, channelRefundNo, null);
        }

        public static RefundReceipt fail(String errMsg) {
            return new RefundReceipt(false, null, errMsg);
        }
    }
}
