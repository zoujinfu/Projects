package com.mnd.healthhub.front.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class CustomerLoginForm {

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[1-9]\\d{9}$", message = "手机号内容错误")
    @Schema(description = "手机号码", required = true, example = "13800138000", pattern = "^1[1-9]\\d{9}$")
    private String phone;

    @NotBlank(message = "短信验证码不能为空")
    @Pattern(regexp = "^\\d{6}$", message = "短信验证码内容错误")
    @Schema(description = "短信验证码", required = true, example = "123456", pattern = "^\\d{6}$")
    private String code;


}
