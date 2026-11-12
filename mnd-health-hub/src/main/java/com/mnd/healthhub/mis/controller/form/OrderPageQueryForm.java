package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import org.hibernate.validator.constraints.Range;

@Data
@Schema(description = "订单分页查询表单")
public class OrderPageQueryForm {

    @Schema(description = "联系电话", example = "13800138000")
    @Pattern(regexp = "^$|^1[1-9]\\d{9}$", message = "phone内容不正确")
    private String phone;

    @Schema(description = "套餐编码", example = "PKG2024001")
    @Pattern(regexp = "^$|^[a-zA-Z0-9]{6,20}$", message = "packageCode内容不正确")
    private String packageCode;

    @Schema(description = "关键字，支持字母、数字、中文，长度1-50", example = "体检")
    @Pattern(regexp = "^$|^[a-zA-Z0-9\\u4e00-\\u9fa5]{1,50}$", message = "keyword内容不正确")
    private String keyword;

    @Schema(description = "订单状态：1-未付款，2-已关闭，3-已付款，4-已退款，5-已预约，6-已完成", example = "1")
    @Range(min = 1, max = 6, message = "orderStatus内容不正确")
    private Integer orderStatus;

    @Schema(description = "开始日期", example = "2024-01-01")
    @Pattern(regexp = "^$|^\\d{4}-\\d{2}-\\d{2}$", message = "startDate内容不正确")
    private String startDate;

    @Schema(description = "结束日期", example = "2024-12-31")
    @Pattern(regexp = "^$|^\\d{4}-\\d{2}-\\d{2}$", message = "endDate内容不正确")
    private String endDate;

    @Schema(description = "客户ID", example = "1")
    @Min(value = 1, message = "customerId最小值为1")
    private Integer customerId;

    @Schema(description = "当前页码", example = "1")
    @NotNull(message = "pageNo不能为空")
    @Min(value = 1, message = "pageNo不能小于1")
    private Integer pageNo;

    @Schema(description = "每页记录数", example = "10")
    @NotNull(message = "pageSize不能为空")
    @Range(min = 5, max = 50, message = "pageSize必须为10~50之间")
    private Integer pageSize;
}