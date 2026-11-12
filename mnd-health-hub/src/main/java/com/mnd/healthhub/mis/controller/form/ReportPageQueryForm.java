package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import org.hibernate.validator.constraints.Range;

@Data
@Schema(description = "MIS端体检报告分页查询请求参数")
public class ReportPageQueryForm {

    @Schema(description = "体检人姓名（支持空字符串表示不筛选）", example = "张三", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @Pattern(regexp = "^$|^[\\u4e00-\\u9fa5]{1,10}$", message = "patientName内容不正确")
    private String patientName;

    @Schema(description = "体检人手机号（支持空字符串表示不筛选）", example = "13800138000", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @Pattern(regexp = "^$|^1[1-9]\\d{9}$", message = "phone内容不正确")
    private String phone;

    @Schema(description = "报告状态（1=未出报告，2=报告已出，3=已邮寄）", example = "2", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @Range(min = 1, max = 3, message = "status内容不正确")
    private Integer status;

    @Schema(description = "快递单号（支持空字符串表示不筛选）", example = "SF1234567890", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @Pattern(regexp = "^$|^[a-zA-Z0-9]{6,30}$", message = "expressNo内容不正确")
    private String expressNo;

    @Schema(description = "生成报告开始日期", example = "2024-01-01", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @Pattern(regexp = "^$|^\\d{4}-\\d{2}-\\d{2}$", message = "startDate内容不正确")
    private String startDate;

    @Schema(description = "生成报告结束日期", example = "2024-12-31", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @Pattern(regexp = "^$|^\\d{4}-\\d{2}-\\d{2}$", message = "endDate内容不正确")
    private String endDate;

    @Schema(description = "当前页码", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "pageNo不能为空")
    @Min(value = 1, message = "pageNo不能小于1")
    private Integer pageNo;

    @Schema(description = "每页条数（10~50）", example = "10", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "pageSize不能为空")
    @Range(min = 10, max = 50, message = "pageSize必须为10~50之间")
    private Integer pageSize;
}