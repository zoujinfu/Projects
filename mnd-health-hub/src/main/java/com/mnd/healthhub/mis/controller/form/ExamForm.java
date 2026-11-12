package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

@Data
@Schema(description = "体检套餐表单")
public class ExamForm {


    @Schema(description = "体检项目名称", example = "身高体重",requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "体检项目名称不能为空")
    @Length(max = 50, message = "体检项目名称最多50个字符")
    private String title;

    @Schema(description = "体检项目描述", example = "身高体重",requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "体检项目描述不能为空")
    @Length(max = 500, message = "体检项目描述最多500个字符")
    private String content;
}
