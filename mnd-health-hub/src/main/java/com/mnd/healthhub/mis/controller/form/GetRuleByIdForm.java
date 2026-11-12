package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * GetRuleByIdForm
 */
@Data
@Schema(description = "根据ID修改促销规则请求参数")
public class GetRuleByIdForm {
    @Schema(description = "促销规则ID", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "ruleId不能为空")
    @Min(value = 1, message = "ruleId不能小于1")
    private int ruleId;
}
