package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

/**
 * SyncPaymentResultForm
 */
@Data
@Schema(description = "同步支付结果请求参数")
public class SyncPaymentResultForm {

    @Schema(description = "商户订单号列表（trade_order.out_trade_no）",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "[\"F1021DE07DF4406C8F6B59BC6E583FA5\"]")
    @NotEmpty(message = "outTradeNos不能为空")
    private String[] outTradeNos;
}
