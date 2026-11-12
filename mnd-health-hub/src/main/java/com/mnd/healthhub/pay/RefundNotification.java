package com.mnd.healthhub.pay;

import lombok.Data;

/**
 * 退款结果通知（已验签、已解密）。
 *
 * <p>对应微信支付 v3 的 {@code REFUND.SUCCESS / REFUND.ABNORMAL / REFUND.CLOSED} 事件，
 * resource 解密后的明文里带 {@code out_refund_no / refund_id / out_trade_no / refund_status}。</p>
 */
@Data
public class RefundNotification {

    /** 商户退款单号 */
    private String outRefundNo;

    /** 微信退款单号 */
    private String refundId;

    /** 商户订单号 */
    private String outTradeNo;

    /** 退款状态：SUCCESS=退款成功，CLOSED=已关闭，ABNORMAL=异常 */
    private String refundStatus;

    /** 退款金额（分） */
    private Integer refundAmountFen;

    /** 退款成功时间 */
    private String successTime;

    /** 回调报文原始 body（入库审计用） */
    private String rawBody;
}
