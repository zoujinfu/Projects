package com.mnd.healthhub.front.service;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.Map;

/**
 * Customer 业务接口
 */
public interface CustomerService {

    boolean sendSmsCode(@NotBlank(message = "phone不能为空") @Pattern(regexp = "^1[1-9]\\d{9}$", message = "phone内容错误") String phone);

    Map<String, Object> login(String phone, String code);

    Map<String, Object> getSummaryById();

    void update(Map<String, Object> param);
}
