package com.mnd.healthhub.mis.service;

import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.mis.controller.form.OrderPageQueryForm;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * TradeOrder 业务接口
 */
public interface TradeOrderService {

    PageResult<Map<String, Object>> queryPage(@Valid OrderPageQueryForm form);

    int syncPaymentResults(String[] outTradeNos);

    void deleteByOrderId(Long id);

    void refundOffline(@NotBlank(message = "订单号不能为空") @Size(min = 16,max = 32,message = "订单号长度必须在16到32之间") @Pattern(regexp = "^[0-9A-Za-z]{16,32}$",message = "订单号只能包含字母和数字") String outTradeNo);
}