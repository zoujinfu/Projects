package com.mnd.healthhub.front.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * SaveAppointmentForm
 */
@Data
@Schema(description = "创建预约表单")
public class SaveAppointmentForm {

    @Schema(description = "订单号", example = "1001", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "订单号不能为空")
    @Min(value = 1, message = "订单号必须大于等于1")
    private Integer orderId;

    @Schema(description = "预约日期", example = "2026-10-30", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "appointmentDate不能为空")
    @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$", message = "appointmentDate内容不正确")
    private String appointmentDate;

    @Schema(description = "患者姓名", example = "张三", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "patientName不能为空")
    @Pattern(regexp = "^[\u4e00-\u9fa5]{2,10}$", message = "patientName内容不正确")
    private String patientName;

    @Schema(description = "身份证号", example = "110101199001011234", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "idCardNo不能为空")
    @Pattern(regexp = "^[0-9Xx]{18}$", message = "idCardNo内容不正确")
    private String idCardNo;

    @Schema(description = "手机号", example = "13800138000", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "phone不能为空")
    @Pattern(regexp = "^1[1-9]\\d{9}$", message = "phone内容不正确")
    private String phone;

    @Schema(description = "地址", example = "北京市朝阳区xxx路100号", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "address不能为空")
    @Pattern(regexp = "^[0-9A-Za-z\u4e00-\u9fa5\\-_#]{10,100}$", message = "address内容不正确")
    private String address;

    @Schema(description = "公司名称", example = "某某科技有限公司")
    @Pattern(regexp = "^[0-9A-Za-z\u4e00-\u9fa5\\-_#]{2,100}$", message = "company内容不正确")
    private String company;
}