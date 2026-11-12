package com.mnd.healthhub.mis.controller;


import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.bean.BeanUtil;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.R;
import com.mnd.healthhub.mis.controller.form.ExamPackagePageQueryForm;
import com.mnd.healthhub.mis.controller.form.RemoveExamPackageByIdsForm;
import com.mnd.healthhub.mis.controller.form.SaveMedExamPackageForm;
import com.mnd.healthhub.mis.controller.form.UpdateMedExamPackageForm;
import com.mnd.healthhub.mis.service.MedExamPackageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.validator.constraints.Range;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController("misMedExamPackageController")
@RequestMapping("/mis/goods")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "套餐管理")
@Validated
public class MedExamPackageController {

    private final MedExamPackageService medExamPackageService;

    @GetMapping("/list")
    @Operation(summary = "分页查询套餐列表", description = "根据查询参数分页查询套餐列表", operationId = "MisGoodsPageListQuery")
    @SaCheckPermission(value = {"ROOT", "GOODS:SELECT"}, mode = SaMode.OR)
    public R list(@ParameterObject @Valid ExamPackagePageQueryForm form) {
        Integer pageNo = form.getPageNo();
        Integer pageSize = form.getPageSize();
        Integer startIndex = (pageNo - 1) * pageSize;
        Map<String, Object> params = BeanUtil.beanToMap(form);
        params.put("startIndex", startIndex);
        PageResult<Map<String, Object>> pageResult = medExamPackageService.pageResult(params);
        return R.ok().put("pageResult", pageResult);
    }

    @PostMapping("/images")
    @Operation(summary = "上传体检套餐封面图片", description = "图片上传到minio存储")
    @SaCheckPermission(value = {"ROOT", "GOODS:UPDATE", "GOODS:INSERT"}, mode = SaMode.OR)
    public R uploadImage(@RequestParam("file") MultipartFile file) {

        if (file.isEmpty()) {
            return R.error(400, "图片不能为空");
        }

        if (file.getSize() > 1024 * 1024 * 5) {
            return R.error(400, "图片大小不能超过5MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || !(contentType.equals("image/jpeg") ||
                contentType.equals("image/png") || contentType.equals("image/jpg"))) {
            return R.error(400, "图片格式必须为jpg、jpeg、png");
        }

        String path = medExamPackageService.uploadImage(file);
        return R.ok(path);
    }

    @PostMapping
    @SaCheckPermission(value = {"ROOT", "GOODS:INSERT"}, mode = SaMode.OR)
    @Operation(summary = "新增体检套餐", description = "保存体检套餐信息，包含体检项目列表和标签")
    public R save(@RequestBody @Valid SaveMedExamPackageForm form) {
        medExamPackageService.save(form);
        return R.ok("套餐保存成功");
    }

    @GetMapping("{id}")
    @Operation(summary = "根据ID查询体检套餐详情", description = "根据套餐ID查询套餐详情")
    @SaCheckPermission(value = {"ROOT", "GOODS:SELECT"}, mode = SaMode.OR)
    public R getById(
            @PathVariable
            @Parameter(description = "体检套餐ID",example = "1",required = true)
            @Min(value = 1, message = "体检套餐ID不能小于1")
            Integer id) {
        Map<String,Object> goods = medExamPackageService.getById(id);
        return R.ok().put("goods",goods);
    }

    @PutMapping
    @Operation(summary = "更新体检套餐")
    @SaCheckPermission(value = {"ROOT", "GOODS:UPDATE"}, mode = SaMode.OR)
    public R update(@RequestBody @Valid UpdateMedExamPackageForm form) {
        medExamPackageService.update(form);
        return R.ok("套餐更新成功");
    }

    @PostMapping("{id}/examItems")
    @Operation(summary = "上传检查项目数据", description = "根据套餐ID更新项目列表")
    @SaCheckPermission(value = {"ROOT", "GOODS:UPDATE", "GOODS:INSERT"}, mode = SaMode.OR)
    public R uploadExamItems(@PathVariable
            @Parameter(description = "体检套餐ID",example = "1",required = true)
            @NotNull(message = "体检套餐ID不能为空")
            @Min(value = 1, message = "体检套餐ID不能小于1")
            Integer id, @Parameter(description = "上传Execl文件",required = true)
              @RequestParam("file") MultipartFile file) {

        if (file.isEmpty()) {
            return R.error("文件不能为空");
        }

        medExamPackageService.uploadExamItems(id, file);
        return R.ok("体检项目导入成功");
    }

    @GetMapping("/{id}/examItems")
    @Operation(summary = "下载体检项目文档", description = "根据套餐ID下载项目列表")
    @SaCheckPermission(value = {"ROOT", "GOODS:SELECT", "GOODS:UPDATE","GOODS:INSERT"}, mode = SaMode.OR)
    public void downloadExamItems(@PathVariable
            @NotNull(message = "体检套餐ID不能为空")
            @Min(value = 1, message = "体检套餐ID不能小于1")
            Integer id, HttpServletResponse response) {
        medExamPackageService.downloadExamItems(id, response);
    }

    @PutMapping("{id}/status/{status}")
    @Operation(summary = "更新体检套餐状态", description = "上架或下架体检套餐")
    @SaCheckPermission(value = {"ROOT", "GOODS:UPDATE"}, mode = SaMode.OR)
    public R updateStatus(@PathVariable
            @Parameter(description = "体检套餐ID",example = "1",required = true)
            @NotNull(message = "体检套餐ID不能为空")
            @Min(value = 1, message = "体检套餐ID不能小于1")
            Integer id, @PathVariable
            @Parameter(description = "状态",example = "1",required = true)
            @NotNull(message = "状态不能为空")
            @Range(min = 0, max = 1, message = "状态只能为0或1")
            Integer status) {
        medExamPackageService.updateStatus(id, status);
        return R.ok("状态更新成功");
    }

    @DeleteMapping("/batch")
    @Operation(summary = "批量删除体检套餐", description = "根据ID列表删除体检套餐")
    @SaCheckPermission(value = {"ROOT", "GOODS:DELETE"}, mode = SaMode.OR)
    public R deleteBatch(@RequestBody @Valid RemoveExamPackageByIdsForm form) {
        medExamPackageService.deleteBatch(form.getIds());
        return R.ok("删除成功");
    }
}
