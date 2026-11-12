package com.mnd.healthhub.front.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
@Schema(description = "客户更新表单")
public class CustomerUpdateForm {

    @Schema(description = "客户姓名",example = "张三")
    @Pattern(regexp = "^[a-zA-Z\\u4e00-\\u9fa5\\u0020-\\u0040]+$", message = "客户姓名内容错误")
    private String customerName;

    @Schema(description = "客户性别",example = "男",allowableValues = {"男","女"})
    @Pattern(regexp = "^男|女$", message = "客户性别内容错误")
    private String gender;

    @Schema(description = "客户手机号",example = "13800000000")
    @NotBlank(message = "客户手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "客户手机号内容错误")
    private String phone;
}
