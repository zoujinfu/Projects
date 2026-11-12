package com.mnd.healthhub.pay;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 退款申请结果（{@link PayGateway#refund(RefundRequest)} 的返回值）。
 *
 * <p>注意「申请成功」不等于「退款到账」：微信同步返回的可能只是
 * {@code PROCESSING}（处理中），最终结果要靠退款回调 {@code REFUND.SUCCESS} 来确认。
 * mock 模式为了演示方便直接返回 {@code SUCCESS}。</p>
 */
@Data
@AllArgsConstructor
public class RefundResult {

    /** 商户退款单号 */
    private String outRefundNo;

    /** 微信退款单号（mock 模式由模拟平台生成） */
    private String refundId;

    /** 退款状态：SUCCESS / PROCESSING / CLOSED / ABNORMAL */
    private String refundStatus;

    /** 是否已退款成功（PROCESSING 时为 false，等回调） */
    public boolean isSuccess() {
        return "SUCCESS".equalsIgnoreCase(refundStatus);
    }
}
