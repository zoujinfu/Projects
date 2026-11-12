package com.mnd.healthhub.front.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 创建支付订单表单。
 */
@Data
@Schema(description = "创建支付订单表单")
public class CreatePayOrderForm {

    @Schema(description = "体检套餐ID（med_exam_package.id）", example = "1")
    @NotNull(message = "goodsId不能为空")
    @Min(value = 1, message = "goodsId不合法")
    private Integer goodsId;

    @Schema(description = "购买数量，默认 1，最多 10", example = "1")
    @Min(value = 1, message = "购买数量至少为 1")
    @Max(value = 10, message = "单笔最多购买 10 份")
    private Integer quantity = 1;
}
