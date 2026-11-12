package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
@Schema(description = "系统用户表单")
public class SysUserForm {

    @Schema(description = "用户名(1-20字母或数字)",requiredMode = Schema.RequiredMode.REQUIRED,example = "admin")
    @Pattern(regexp = "^[a-zA-Z0-9]{1,20}$",message = "用户名只能包含字母、数字")
    @NotBlank(message = "用户名不能为空")
    private String username;

    @Schema(description = "密码",requiredMode = Schema.RequiredMode.REQUIRED,example = "123456")
    @Pattern(regexp = "^[a-zA-Z0-9]{6,20}$",message = "密码只能包含字母、数字")
    @NotBlank(message = "密码不能为空")
    private String password;

    @Schema(description = "真实姓名",requiredMode = Schema.RequiredMode.REQUIRED,example = "张三")
    @NotBlank(message = "真实姓名不能为空")
    @Pattern(regexp = "^[a-zA-Z\\u4e00-\\u9fa5]{2,10}$",message = "真实姓名只能包含中文、英文")
    private String realName;

    @Schema(description = "性别",requiredMode = Schema.RequiredMode.REQUIRED,allowableValues = {"男","女"},example = "男")
    @NotBlank(message = "性别不能为空")
    @Pattern(regexp = "^[男|女]$",message = "性别只能是男或女")
    private String gender;

    @Schema(description = "手机号",requiredMode = Schema.RequiredMode.REQUIRED,example = "13800000000")
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$",message = "手机号格式错误")
    private String mobile;

    @Schema(description = "邮箱",requiredMode = Schema.RequiredMode.REQUIRED,example = "123@qq.com")
    @NotBlank(message = "邮箱不能为空")
    @Pattern(regexp = "^[a-zA-Z0-9_.-]+@[a-zA-Z0-9-]+\\.[a-zA-Z0-9-]+$",message = "邮箱格式错误")
    private String email;


    @Schema(description = "部门ID",example = "1")
    @Min(value = 1,message = "部门ID不能小于1")
    private Integer deptId;

    @Schema(description = "入职时间",requiredMode = Schema.RequiredMode.REQUIRED,example = "2023-01-01")
    @Pattern(regexp = "^(([0-9]{3}[1-9]|[0-9]{2}[1-9][0-9]{1}|[0-9]{1}[1-9][0-9]{2}|[1-9][0-9]{3})-(((0[13578]|1[02])-(0[1-9]|[12][0-9]|3[01]))|((0[469]|11)-(0[1-9]|[12][0-9]|30))|(02-(0[1-9]|[1][0-9]|2[0-8]))))|((([0-9]{2})(0[48]|[2468][048]|[13579][26])|((0[48]|[2468][048]|[13579][26])00))-02-29)$",message = "入职时间格式错误")
    @NotBlank(message = "入职时间不能为空")
    private String hireDate;

    @Schema(description = "角色ID",requiredMode = Schema.RequiredMode.REQUIRED,example = "[1,2,3]")
    @NotEmpty(message = "角色ID不能为空")
    private Integer[] roleIds;

}
