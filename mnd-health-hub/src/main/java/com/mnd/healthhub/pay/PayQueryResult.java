package com.mnd.healthhub.pay;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 主动查单结果（{@link PayGateway#query(String)} 的返回值）。
 *
 * <p>把不同渠道的返回值统一成「交易状态 + 微信支付订单号 + 是否成功」，业务层只认这个对象：
 * mock 模式读模拟平台的内存状态，wechat 模式调 SDK 的查单接口。</p>
 */
@Data
@AllArgsConstructor
public class PayQueryResult {

    /** 商户订单号 */
    private String outTradeNo;

    /** 渠道交易状态：SUCCESS / NOTPAY / CLOSED / REFUND / UNKNOWN */
    private String tradeState;

    /** 微信支付订单号（未支付时可能为空） */
    private String transactionId;

    /** 是否已支付成功（等价于 tradeState == SUCCESS） */
    private boolean success;

    /** 构造「支付成功」的结果 */
    public static PayQueryResult success(String outTradeNo, String transactionId) {
        return new PayQueryResult(outTradeNo, "SUCCESS", transactionId, true);
    }

    /** 构造「尚未支付」的结果 */
    public static PayQueryResult notPaid(String outTradeNo, String tradeState) {
        return new PayQueryResult(outTradeNo, tradeState, null, false);
    }
}
