package com.mnd.healthhub.pay;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 退款申请（{@link PayGateway#refund(RefundRequest)} 的入参）。
 *
 * <p>金额统一用「分」传递，避免浮点误差；本练习项目只支持整单全额退款，
 * 因此 {@code refundFen} 与 {@code totalFen} 相同。真实业务要部分退款时，
 * 只要保证 {@code refundFen <= totalFen}，网关侧不用改。</p>
 */
@Data
public class RefundRequest {

    /** 商户订单号（trade_order.out_trade_no） */
    private String outTradeNo;

    /** 商户退款单号（trade_order.out_refund_no，同一订单重复申请必须是同一个值） */
    private String outRefundNo;

    /** 本次退款金额（分） */
    private int refundFen;

    /** 原订单金额（分） */
    private int totalFen;

    /** 退款原因（展示给用户/微信） */
    private String reason;

    /**
     * 金额换算：元 → 分。
     *
     * @param amount 元
     * @return 分
     */
    public static int toFen(BigDecimal amount) {
        return amount == null ? 0 : amount.movePointRight(2)
                .setScale(0, java.math.RoundingMode.HALF_UP).intValueExact();
    }
}
