package com.mnd.healthhub.front.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 客户主动关闭订单表单。
 */
@Data
@Schema(description = "关闭订单表单")
public class CloseOrderForm {

    @Schema(description = "订单ID（trade_order.order_id）", example = "21")
    @NotNull(message = "订单ID不能为空")
    @Min(value = 1, message = "订单ID不合法")
    private Integer orderId;
}
