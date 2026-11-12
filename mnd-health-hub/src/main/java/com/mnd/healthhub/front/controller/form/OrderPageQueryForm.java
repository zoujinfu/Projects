package com.mnd.healthhub.front.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.hibernate.validator.constraints.Range;

@Data
@Schema(description = "订单分页查询表单")
public class OrderPageQueryForm {

    @Schema(description = "页码",example = "1")
    @NotNull(message = "页码不能为空")
    @Min(value = 1,message = "页码不能小于1")
    private Integer pageNo = 1;

    @Schema(description = "每页数量",example = "10")
    @NotNull(message = "每页数量不能为空")
    @Range(min = 10,max = 50,message = "每页数量必须在10到50之间")
    private Integer pageSize = 10;

    @Schema(description = "关键字",example = "体检")
    @Pattern(regexp = "^.{1,50}$",message = "关键字长度必须在1到50位之间")
    private String keyword;

    @Schema(description = "订单状态：1-未付款，2-已关闭，3-已付款，4-已退款，5-已预约，6-已完成", example = "1")
    @Pattern(regexp = "^[1-6]$", message = "订单状态仅允许1到6")
    private String orderStatus;
}