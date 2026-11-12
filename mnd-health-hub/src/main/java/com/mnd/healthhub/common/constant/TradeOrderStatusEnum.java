package com.mnd.healthhub.common.constant;

import lombok.Getter;

/**
 * 交易订单状态（对应 trade_order.order_status）。
 *
 * <p>取值以数据库列注释为准：
 * {@code order_status tinyint COMMENT '订单状态(1:未付款,2:已关闭,3:已付款,4:已退款,5:已预约,6:已完成)'}。</p>
 *
 * <p>注意：4 同时被「当日退款次数风控」使用（见 trade_order 的 refund_date 统计），
 * 所以退款成功才把状态改成 4，申请中（PROCESSING）仍保持 3，避免用户卡在中间态。</p>
 *
 * <p>当前代码只会写入 1、2、3、4；5（已预约）与 6（已完成）由后续预约/履约流程写入，
 * 目前仅有状态定义，暂无写入点。</p>
 */
@Getter
public enum TradeOrderStatusEnum {

    /** 未付款 */
    UNPAID(1, "未付款"),

    /** 已关闭（超时未付款自动关单，或用户主动取消） */
    CLOSED(2, "已关闭"),

    /** 已付款 */
    PAID(3, "已付款"),

    /** 已退款 */
    REFUNDED(4, "已退款"),

    /** 已预约 */
    APPOINTED(5, "已预约"),

    /** 已完成 */
    COMPLETED(6, "已完成");

    private final Integer code;

    private final String desc;

    TradeOrderStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    /**
     * 根据状态码取中文描述。
     *
     * @param code 状态码
     * @return 中文描述，未知状态返回「未知状态」
     */
    public static String descOf(Integer code) {
        if (code == null) {
            return "未知状态";
        }
        for (TradeOrderStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "未知状态";
    }
}
