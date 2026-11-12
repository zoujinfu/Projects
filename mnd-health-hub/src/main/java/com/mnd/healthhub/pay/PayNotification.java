package com.mnd.healthhub.pay;

import lombok.Data;

/**
 * 支付结果通知（已验签、已解密）。
 */
@Data
public class PayNotification {

    /** 商户订单号 */
    private String outTradeNo;

    /** 微信支付订单号 */
    private String transactionId;

    /** 交易状态：SUCCESS=支付成功，其余见微信文档（REFUND/CLOSED/...） */
    private String tradeState;

    /** 实付金额（分） */
    private Integer amountFen;

    /** 支付完成时间 */
    private String successTime;

    /** 回调报文原始 body（入库审计用） */
    private String rawBody;
}
