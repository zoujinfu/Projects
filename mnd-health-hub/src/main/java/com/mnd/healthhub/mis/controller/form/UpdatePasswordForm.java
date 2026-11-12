package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
@Schema(description = "修改密码请求参数")
public class UpdatePasswordForm {

    @Schema(description = "旧密码",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "123456")
    @NotNull(message = "旧密码不能为空")
    @Pattern(regexp = "^[a-zA-Z0-9]{6,20}$",message = "旧密码只能包含字母、数字")
    private String oldPassword;

    @Schema(description = "新密码",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "123456")
    @NotNull(message = "新密码不能为空")
    @Pattern(regexp = "^[a-zA-Z0-9]{6,20}$",message = "新密码只能包含字母、数字")
    private String newPassword;
}
