package com.mnd.healthhub.mis.service;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

import java.util.List;
import java.util.Map;

/**
 * checkup 业务接口
 */
public interface CheckupService {

    Map<String, Object> getCheckupByPlace(@NotBlank(message = "appointmentNo不能为空") @Pattern(regexp = "^[0-9a-zA-Z]{32}$", message = "appointmentNo内容不正确") String appointmentNo, @NotBlank(message = "place不能为空") @Pattern(regexp = "^[0-9a-zA-Z\\u4e00-\\u9fa5]{2,30}$", message = "place内容不正确") String place);

    void addResult(int doctorId, @NotBlank(message = "doctorName不能为空") @Pattern(regexp = "^[\\u4e00-\\u9fa5]{2,10}$", message = "doctorName内容不正确") String doctorName, @NotBlank(message = "appointmentNo不能为空") @Pattern(regexp = "^[0-9A-Za-z]{32}$", message = "appointmentNo内容不正确") String appointmentNo, @NotBlank(message = "place不能为空") @Pattern(regexp = "^[0-9A-Za-z\\u4e00-\\u9fa5]{2,30}$", message = "place内容不正确") String place, @NotEmpty(message = "template不能为空") String template, @NotEmpty(message = "item不能为空") List item);
}
