package com.mnd.healthhub.front.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import org.hibernate.validator.constraints.Range;

@Data
@Schema(description = "分页查询商品列表")
public class PageQueryGoodsForm {

    @Schema(description = "搜索关键词")
    @Pattern(regexp = "^\\S{1,50}$", message = "搜索关键词不能包含空格")
    private String keyword;

    @Pattern(regexp = "^父母体检$|^入职体检$|^职场白领$|^个人高端$|^中青年体检$", message = "packageType内容不正确")
    @Schema(description = "套餐类型", allowableValues = {"父母体检", "入职体检", "职场白领", "个人高端", "中青年体检"})
    private String packageType;

    @Pattern(regexp = "^男性$|^女性$", message = "sex内容不正确")
    @Schema(description = "适用性别", allowableValues = {"男性", "女性"})
    private String sex;

    @Range(min = 1, max = 4, message = "priceType只允许为1-4")
    @Schema(description = "价格区间：1=0-100 2=100-500 3=500-1000 4=1000以上", allowableValues = {"1", "2", "3", "4"})
    private Integer priceType;

    @Range(min = 1, max = 4, message = "orderType只允许为1-4")
    @Schema(description = "排序：1=最新 2=销量 3=价格升序 4=价格降序", allowableValues = {"1", "2", "3", "4"})
    private Integer orderType;

    @NotNull(message = "pageNo不能为空")
    @Min(value = 1, message = "pageNo不能小于1")
    @Schema(description = "页码", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer pageNo;

    @NotNull(message = "pageSize不能为空")
    @Range(min = 10, max = 50, message = "pageSize只允许为10-50")
    @Schema(description = "每页条数", example = "10", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer pageSize;
}