package com.mnd.healthhub.pay;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 支付相关配置。
 *
 * <p>配置项与教程（笔记 05「开通微信支付」）里的 wechat.pay.v3 对应，额外抽出一个「模式」开关：</p>
 * <ul>
 *     <li>{@code pay.mode=mock}（默认）：走本地模拟支付网关，不需要商户号就能跑通
 *     「下单 → 出二维码 → 支付回调 → 订单变已支付 → 到点关单」全链路；</li>
 *     <li>{@code pay.mode=wechat}：走真实微信支付（需要商户号、商户私钥、证书序列号、APIv3 密钥），
 *     业务代码一行都不用改。</li>
 * </ul>
 */
@Data
@Component
@ConfigurationProperties(prefix = "pay")
public class PayProperties {

    /** 支付模式：mock=本地模拟（默认）；wechat=真实微信支付 */
    private String mode = "mock";

    /** 支付结果回调地址：微信服务器（或模拟平台）支付成功后往这里 POST 通知 */
    private String notifyUrl;

    /** 退款结果回调地址：微信退款到账后往这里 POST 通知（真实微信支付申请退款时必填） */
    private String refundNotifyUrl;

    /** APIv3 密钥（必须 32 位字符），用于 AES-256-GCM 解密回调报文里的 resource 字段 */
    private String apiV3Key;

    /** 支付单有效期（秒），默认 20 分钟，超时由定时任务关单 */
    private int payTimeoutSeconds = 1200;

    /** 模拟支付相关配置 */
    private Mock mock = new Mock();

    /** 真实微信支付相关配置 */
    private Wechat wechat = new Wechat();

    @Data
    public static class Mock {
        /** 模拟「扫码」打开的页面地址：mock 模式下把微信返回的 code_url 指向它 */
        private String payPageUrl = "https://127.0.0.1:8080/api/mock-pay.html";
    }

    @Data
    public static class Wechat {
        /** 商户号 */
        private String mchId;
        /** 商户证书序列号 */
        private String merchantSerialNo;
        /** 商户私钥文件路径（apiclient_key.pem，PKCS#8） */
        private String privateKeyPath;
        /** 关联的小程序/公众号 AppID */
        private String appId;
    }
}
