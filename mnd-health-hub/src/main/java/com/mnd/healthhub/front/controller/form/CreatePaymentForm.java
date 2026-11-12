package com.mnd.healthhub.front.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "创建交易订单表单")
public class CreatePaymentForm {

    @Schema(description = "商品ID",requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "商品ID不能为空")
    @Min(value = 1, message = "商品ID必须大于0")
    private Integer goodsId;

    @Schema(description = "购买数量",requiredMode = Schema.RequiredMode.REQUIRED, example = "2", minimum = "1")
    @Min(value = 1, message = "购买数量至少为 1")
    @NotNull(message = "购买数量不能为空")
    private Integer buyCount = 1;
}
