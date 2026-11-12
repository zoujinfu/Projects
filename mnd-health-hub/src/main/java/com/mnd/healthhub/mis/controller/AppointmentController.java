package com.mnd.healthhub.mis.controller;


import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.bean.BeanUtil;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.R;
import com.mnd.healthhub.mis.controller.form.*;
import com.mnd.healthhub.mis.service.AppointmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@RequestMapping("/mis/appointment")
@RestController("misAppointmentController")
@Slf4j
@Tag(name = "预约管理", description = "预约管理接口")
public class AppointmentController {

    private final AppointmentService appointmentService;

    @GetMapping
    @Operation(summary = "根据订单ID查询预约信息")
    @SaCheckPermission(value = {"ROOT", "APPOINTMENT:SELECT"}, mode = SaMode.OR)
    public R getByOrderId(@ParameterObject @Valid GetAppointmentByOrderIdForm form) {
        List<Map<String, Object>> list = appointmentService.getByOrderId(form.getOrderId());
        return R.ok().put("result", list);
    }

    @GetMapping("list")
    @Operation(summary = "分页查询预约列表")
    @SaCheckPermission(value = {"ROOT", "APPOINTMENT:SELECT"}, mode = SaMode.OR)
    public R getAppointmentList(@ParameterObject @Valid PageQueryAppointmentForm form) {
        PageResult<Map<String, Object>> pageResult = appointmentService.queryPage(form);
        return R.ok().put("pageResult", pageResult);
    }

    @DeleteMapping
    @Operation(summary = "根据预约ID数组删除预约")
    @SaCheckPermission(value = {"ROOT", "APPOINTMENT:DELETE"}, mode = SaMode.OR)
    public R removeByIds(@RequestBody @Valid RemoveAppointmentByIdsForm form) {
        appointmentService.removeByIds(form.getIds());
        return R.ok("删除成功");
    }

    @GetMapping("/today/status")
    @SaCheckPermission(value = {"ROOT", "APPOINTMENT:SELECT"}, mode = SaMode.OR)
    @Operation(summary = "查询用户今日是否有预约", description = "身份证读卡器读到姓名/性别/身份证号后核验：0=无预约，1=有预约未签到，-1=有预约但已签到/已结束")
    public R hasAppointmentInToday(@ParameterObject @Valid HasAppointmentInTodayForm form) {
        Map<String, Object> param = BeanUtil.beanToMap(form);
        int result = appointmentService.hasAppointmentInToday(param);
        return R.ok().put("result", result);
    }

    @PutMapping("/checkin")
    @Operation(summary = "用户签到")
    @SaCheckPermission(value = {"ROOT", "APPOINTMENT:UPDATE"}, mode = SaMode.OR)
    public R checkin(@RequestBody @Valid CheckinAppointmentForm form) {
        Map<String,Object> params = BeanUtil.beanToMap(form);
        boolean result = appointmentService.checkin(params);
        return R.ok().put("result", result);
    }

    @GetMapping("/guidance-info")
    @Operation(summary = "加载导诊信息")
    @SaCheckPermission(value = {"ROOT", "APPOINTMENT:SELECT"}, mode = SaMode.OR)
    public R loadGuidanceInfo(@ParameterObject @Valid LoadGuidanceInfoForm form) {
        Map<String, Object> result = appointmentService.loadGuidanceInfo(form.getId());
        return R.ok().put("result", result);
    }

    @GetMapping("/info")
    @Operation(summary = "根据预约编号查询预约信息")
    @SaCheckPermission(value = {"ROOT", "APPOINTMENT:SELECT"}, mode = SaMode.OR)
    public R getAppointmentInfo(@ParameterObject @Valid GetAppointmentInfoForm form) {
        Map<String, Object> result = appointmentService.getAppointmentInfo(form.getAppointmentNo());
        return R.ok().put("result", result);
    }
}