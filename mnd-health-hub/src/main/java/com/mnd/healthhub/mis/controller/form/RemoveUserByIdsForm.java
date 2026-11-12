package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(description = "删除用户表单")
public class RemoveUserByIdsForm {

    @NotEmpty(message = "用户ID列表不能为空")
    @Schema(description = "用户ID列表",requiredMode = Schema.RequiredMode.REQUIRED,example = "[1,2,3]")
    private Integer[] userIds;
}
