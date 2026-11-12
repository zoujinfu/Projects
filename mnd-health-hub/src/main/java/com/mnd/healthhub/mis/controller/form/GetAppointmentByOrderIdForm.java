package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * GetAppointmentByOrderIdForm
 */
@Data
@Schema(description = "根据订单ID查询预约信息表单")
public class GetAppointmentByOrderIdForm {

    @Schema(description = "订单ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1001")
    @NotNull(message = "订单ID不能为空")
    @Min(value = 1, message = "订单ID必须大于等于1")
    private Integer orderId;

}
