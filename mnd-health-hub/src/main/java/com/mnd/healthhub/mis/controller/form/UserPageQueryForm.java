package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import org.hibernate.validator.constraints.Range;

@Data
@Schema(description = "用户分页查询表单")
public class UserPageQueryForm {

    @Schema(description = "页码",example = "1")
    @Min(value = 1,message = "页码不能小于1")
    private Integer pageNo = 1;

    @Schema(description = "每页数量",example = "10")
    @Range(min = 1,max = 50,message = "每页数量必须在1到50之间")
    private Integer pageSize = 10;

    @Schema(description = "姓名",example = "张三")
    @Pattern(regexp = "^[a-zA-Z\\u4e00-\\u9fa5]+$",message = "姓名只能包含字母和中文")
    private String realName;

    @Schema(description = "性别",example = "男")
    @Pattern(regexp = "^[男|女]+$",message = "性别只能是男或女")
    private String gender;

    @Schema(description = "角色ID",example = "1")
    @Min(value = 1,message = "角色ID不能小于1")
    private Integer roleId;

    @Schema(description = "部门ID",example = "1")
    @Min(value = 1,message = "部门ID不能小于1")
    private Integer deptId;

    @Schema(description = "用户状态",example = "1")
    @Range(min = 1,max = 2,message = "用户状态只能是1或2")
    private Integer userStatus;
}
