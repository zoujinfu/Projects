package com.mnd.healthhub.mis.service;

import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.mis.controller.form.PageQueryAppointmentForm;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;
import java.util.Map;

public interface AppointmentService {

    List<Map<String, Object>> getByOrderId(@NotNull(message = "订单ID不能为空") @Min(value = 1, message = "订单ID必须大于等于1") Integer orderId);

    PageResult<Map<String, Object>> queryPage(@Valid PageQueryAppointmentForm form);

    void removeByIds(@NotEmpty(message = "ids不能为空") List<Integer> ids);

    /**
     * 核验体检人当天是否有预约（体检签到前的身份核验）。
     *
     * @param param idCardNo、patientName、gender
     * @return 0=今日无预约（核验失败）；1=今日有预约且未签到；-1=今日有预约但已签到/已结束
     */
    int hasAppointmentInToday(Map<String, Object> param);

    boolean checkin(Map<String, Object> params);

    Map<String, Object> loadGuidanceInfo(@NotNull(message = "id不能为null") @Min(value = 1, message = "id不能小于1") Integer id);



    boolean updateAppointmentStatus(Map<String, Object> param);

    Map<String, Object> getAppointmentInfo(@NotBlank(message = "预约ID不能为空") @Pattern(regexp = "^[0-9A-Za-z]{32}$", message = "预约ID格式不正确") String appointmentNo);
}