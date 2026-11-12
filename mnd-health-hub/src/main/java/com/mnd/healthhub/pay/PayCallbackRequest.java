package com.mnd.healthhub.pay;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Map;

/**
 * 一次「回调请求」的完整内容（body + headers），mock 模式下由模拟平台产出，
 * 既可以进程内直接交给业务处理，也可以用 curl 回放到真实的 {@code POST /front/pay/notify} 接口做端到端验证。
 */
@Data
@AllArgsConstructor
public class PayCallbackRequest {

    /** 回调报文 body（JSON 字符串，已按微信 v3 格式加密） */
    private String body;

    /** 回调请求头（Wechatpay-Serial/Timestamp/Nonce/Signature/SignType） */
    private Map<String, String> headers;
}
