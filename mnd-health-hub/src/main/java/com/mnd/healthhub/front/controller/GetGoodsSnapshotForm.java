package com.mnd.healthhub.front.controller;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
@Schema(description = "查询商品快照表单")
public class GetGoodsSnapshotForm {

    @Schema(description = "商品快照id", example = "1234567890abcdef1234567890abcdef", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "商品快照id不能为空")
    @Pattern(regexp = "^[0-9a-z]{24}$",message = "商品快照id内容错误")
    private String snapshotId;
}
