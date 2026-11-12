package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
@Schema(defaultValue = "登录请求参数")
public class LoginForm {

    @Schema(defaultValue = "用户名(1-50位字母或者参数)",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "admin")
    @NotNull(message = "用户名不能为空")
    @Pattern(regexp = "^[a-zA-Z0-9]{1,50}$", message = "用户名只能包含字母、数字")
    private String username;

    @Schema(defaultValue = "密码(6-50位字母或者参数)",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "abc123456")
    @NotNull(message = "密码不能为空")
    @Pattern(regexp = "^[a-zA-Z0-9]{6,50}$", message = "密码只能包含字母、数字")
    private String password;
}
