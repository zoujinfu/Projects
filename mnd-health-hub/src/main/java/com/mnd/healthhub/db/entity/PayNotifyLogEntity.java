package com.mnd.healthhub.db.entity;

import lombok.Data;

/**
 * 支付回调通知日志（pay_notify_log）。
 *
 * <p>两个作用：① 审计（每一次回调的原始报文都留档）；② 幂等
 * （{@code uk_trade_transaction(out_trade_no, transaction_id)} 唯一索引，重复通知插不进去）。</p>
 */
@Data
public class PayNotifyLogEntity {

    /** 主键 */
    private Long id;

    /** 商户订单号（验签失败时可能为 null） */
    private String outTradeNo;

    /** 微信支付订单号 */
    private String transactionId;

    /** 交易状态（SUCCESS/...） */
    private String tradeState;

    /** 实付金额（分） */
    private Integer amountFen;

    /** 验签结果：1=通过，0=失败 */
    private Integer verifyResult;

    /** 处理结果：1=已处理，2=重复通知，3=金额不符，4=订单不存在，5=非成功状态，9=验签/解密失败 */
    private Integer processState;

    /** 回调报文原始 body */
    private String rawBody;

    /** 回调请求头（只保留 Wechatpay-* 几个关键头） */
    private String rawHeaders;

    /** 创建时间 */
    private String createTime;
}
