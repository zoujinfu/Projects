package com.mnd.healthhub.common.constant;

/**
 * Redis key 常量
 *
 * <p>所有写进 Redis 的 key（含 Spring Cache 的 cacheNames）统一在这里定义。
 * 同一个 key 格式往往被多处读写（写入 + 删除 + 过期监听），散着写容易改漏，
 * 因此业务代码只应引用这里的常量，或用下方的 {@code xxxKey(...)} 方法拼装。</p>
 */
public interface RedisKeyConstant {

    // ==================== 短信验证码 ====================

    /**
     * 发送短信验证码时用于限流（是否已发送过，1 分钟内不允许重复发送），完整格式：sms_code_refresh_{手机号}
     */
    String SMS_CODE_REFRESH = "sms_code_refresh_";

    /**
     * 短信验证码，有效期 5 分钟，完整格式：sms_code_{手机号}
     */
    String SMS_CODE = "sms_code_";

    // ==================== 系统配置 ====================

    /**
     * 系统配置缓存前缀，完整格式：setting#{配置项}
     */
    String SETTING_PREFIX = "setting#";

    /**
     * 配置项：每日默认预约人数上限
     */
    String CONFIG_APPOINTMENT_NUMBER = "appointment_number";

    /**
     * 配置项：流量调控模式（值为 true/false 字符串）
     */
    String CONFIG_AUTO_FLOW_REGULATION = "auto_flow_regulation";

    String FLOW_REGULATION_KEY = "flow_regulation";

    String FLOW_REGULATION_CUSTOMER_KEY = "flow_regulation_customer#*";

    // ==================== 预约号源 ====================

    /**
     * 预约号源缓存（hash）前缀，完整格式：appointment#{预约日期 yyyy-MM-dd}
     */
    String APPOINTMENT_PREFIX = "appointment#";

    /**
     * 预约号源 hash 字段：当天号源上限（需与 updateRedisAppointment.lua / rollbackRedisAppointment.lua 一致）
     */
    String APPOINTMENT_FIELD_ACTUAL_LIMIT = "actualLimit";

    /**
     * 预约号源 hash 字段：当天已预约人数（需与 updateRedisAppointment.lua / rollbackRedisAppointment.lua 一致）
     */
    String APPOINTMENT_FIELD_ACTUAL_COUNT = "actualCount";

    /**
     * 同一订单的预约互斥锁前缀，完整格式：appointment:lock:order:{订单号}
     */
    String APPOINTMENT_ORDER_LOCK_PREFIX = "appointment:lock:order:";

    // ==================== 支付 ====================

    /**
     * 支付二维码链接缓存前缀，完整格式：codeUrl_{客户ID}_{商户订单号}
     *
     * <p>该 key 过期后由 RedisKeyExpirationListener 触发关单，改格式需同步改那边。</p>
     */
    String CODE_URL_PREFIX = "codeUrl_";

    /**
     * 模拟支付会话缓存前缀，完整格式：pay:session:{商户订单号}
     */
    String PAY_SESSION_PREFIX = "pay:session:";

    // ==================== Spring Cache ====================

    /**
     * 商品缓存名（cacheNames），落 Redis 后实际 key 为 goods::{id}
     */
    String CACHE_GOODS = "goods";



    // ==================== key 拼装 ====================

    /**
     * 系统配置 key：setting#{配置项}
     */
    static String settingKey(String configKey) {
        return SETTING_PREFIX + configKey;
    }

    /**
     * 预约号源 key：appointment#{预约日期 yyyy-MM-dd}
     */
    static String appointmentKey(String date) {
        return APPOINTMENT_PREFIX + date;
    }

    /**
     * 订单预约互斥锁 key：appointment:lock:order:{订单号}
     */
    static String appointmentOrderLockKey(Object orderId) {
        return APPOINTMENT_ORDER_LOCK_PREFIX + orderId;
    }

    /**
     * 支付二维码 key：codeUrl_{客户ID}_{商户订单号}
     */
    static String codeUrlKey(Object customerId, String outTradeNo) {
        return CODE_URL_PREFIX + customerId + "_" + outTradeNo;
    }

    /**
     * 模拟支付会话 key：pay:session:{商户订单号}
     */
    static String paySessionKey(String outTradeNo) {
        return PAY_SESSION_PREFIX + outTradeNo;
    }

}
