package com.mnd.healthhub.pay;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 预支付结果。
 */
@Data
@AllArgsConstructor
public class PrepayResult {

    /** 商户订单号 */
    private String outTradeNo;

    /** 金额（分） */
    private int amountFen;

    /** 二维码链接：真实微信支付返回 weixin://wxpay/bizpayurl?pr=xxx；mock 模式返回本地模拟支付页面地址 */
    private String codeUrl;
}
