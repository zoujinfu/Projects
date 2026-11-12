package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * GetAppointmentInfoForm
 */
@Data
@Schema(description = "获取预约信息表单")
public class GetAppointmentInfoForm {

    @Schema(description = "预约ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "AP202610221637510000000000001002")
    @NotBlank(message = "预约ID不能为空")
    @Pattern(regexp = "^[0-9A-Za-z]{32}$", message = "预约ID格式不正确")
    private String appointmentNo;
}
