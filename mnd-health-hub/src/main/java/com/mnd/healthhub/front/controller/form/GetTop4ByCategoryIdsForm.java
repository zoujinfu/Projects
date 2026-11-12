package com.mnd.healthhub.front.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(description = "查询热门商品表单")
public class GetTop4ByCategoryIdsForm {

    @Schema(description = "分类id列表", requiredMode = Schema.RequiredMode.AUTO, example = "[1,2,3]")
    @NotEmpty(message = "categoryIds不能为空")
    private Integer[] categoryIds;
}
