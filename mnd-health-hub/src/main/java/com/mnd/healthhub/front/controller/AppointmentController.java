package com.mnd.healthhub.front.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.DateTime;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.IdcardUtil;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.R;
import com.mnd.healthhub.config.satoken.StpCustomerUtil;
import com.mnd.healthhub.db.entity.MedExamAppointmentEntity;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.front.controller.form.PageQueryAppointmentForm;
import com.mnd.healthhub.front.controller.form.SaveAppointmentForm;
import com.mnd.healthhub.front.service.AppointmentService;
import com.mnd.healthhub.front.service.TradeOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * AppointmentController
 */
@RestController
@RequestMapping("/front/appointment")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "业务端预约管理", description = "业务端预约相关接口")
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final TradeOrderService tradeOrderService;


    @PostMapping
    @Operation(summary = "预约服务")
    @SaCheckLogin(type = StpCustomerUtil.TYPE)
    public R createAppointment(@RequestBody @Valid SaveAppointmentForm form) {

        int customerId = StpCustomerUtil.getLoginIdAsInt();
        //1. 校验订单是否属于当前用户
        tradeOrderService.checkOrderOwnerShip(form.getOrderId(), customerId);
        //2. 获取身份证号,并获取个人性别和生日
        String idCardNo = form.getIdCardNo();
        if (!IdcardUtil.isValidCard18(idCardNo)) {
            throw new HisException("身份证号格式错误", 400);
        }

        String gender = IdcardUtil.getGenderByIdCard(idCardNo) == 1 ? "男" : "女";
        String birthDate = IdcardUtil.getBirthDate(idCardNo).toString();

        //3. 校验预约日期是否在60天内
        DateTime appointmentDate = DateUtil.parseDate(form.getAppointmentDate());
        DateTime startDate = DateUtil.beginOfDay(DateUtil.tomorrow());
        DateTime endDate = DateUtil.offsetDay(startDate, 59);
        if (appointmentDate.isBefore(startDate) || appointmentDate.isAfter(endDate)) {
            throw new HisException("预约日期必须在60天内", 400);
        }

        //4. 保存预约记录
        MedExamAppointmentEntity entity = BeanUtil.toBean(form, MedExamAppointmentEntity.class);
        entity.setGender(gender);
        entity.setAppointmentNo(IdUtil.simpleUUID().toUpperCase());
        entity.setBirthDate(birthDate);
        String result = appointmentService.save(entity);

        return R.ok().put("result", result);

    }

    @GetMapping("/list")
    @Operation(summary = "查询预约列表")
    @SaCheckLogin(type = StpCustomerUtil.TYPE)
    public R getAppointmentList(@ParameterObject @Valid PageQueryAppointmentForm form) {
        int customerId = StpCustomerUtil.getLoginIdAsInt();
        int pageNo = form.getPageNo();
        int pageSize = form.getPageSize();
        int startIndex = (pageNo - 1) * pageSize;
        Map<String,Object> params = BeanUtil.beanToMap(form);
        params.put("customerId", customerId);
        params.put("startIndex", startIndex);
        params.put("pageSize", pageSize);
        PageResult<Map<String, Object>> pageResult = appointmentService.getAppointmentList(params);
        return R.ok().put("pageResult", pageResult);
    }


}
