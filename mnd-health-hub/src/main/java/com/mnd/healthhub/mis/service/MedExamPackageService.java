package com.mnd.healthhub.mis.service;

import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.mis.controller.form.SaveMedExamPackageForm;
import com.mnd.healthhub.mis.controller.form.UpdateMedExamPackageForm;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.apache.ibatis.annotations.Param;
import org.hibernate.validator.constraints.Range;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

public interface MedExamPackageService {

    // query page result by params
    PageResult<Map<String, Object>> pageResult(Map<String, Object> params);

    // upload image to minio
    String uploadImage(@Param("file") MultipartFile file);


    void save(SaveMedExamPackageForm form);

    Map<String, Object> getById(@Min(value = 1, message = "体检套餐ID不能小于1") Integer id);


    void update(@Valid UpdateMedExamPackageForm form);

    void uploadExamItems(@NotNull(message = "体检套餐ID不能为空") @Min(value = 1, message = "体检套餐ID不能小于1") Integer id, MultipartFile file);

    void downloadExamItems(@NotNull(message = "体检套餐ID不能为空") @Min(value = 1, message = "小于1") Integer id, HttpServletResponse response);

    void updateStatus(@NotNull(message = "体检套餐ID不能为空") @Min(value = 1, message = "小于1") Integer id, @NotNull(message = "状态不能为空") @Range(min = 0, max = 1, message = "状态只能为0或1") Integer status);

    void deleteBatch(@NotEmpty(message = "ids不能为空") Integer[] ids);
}
