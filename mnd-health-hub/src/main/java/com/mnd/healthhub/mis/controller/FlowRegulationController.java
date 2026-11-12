package com.mnd.healthhub.mis.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.bean.BeanUtil;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.R;
import com.mnd.healthhub.common.constant.RedisKeyConstant;
import com.mnd.healthhub.db.entity.MedDepartmentFlowEntity;
import com.mnd.healthhub.mis.controller.form.*;
import com.mnd.healthhub.mis.service.FlowRegulationService;
import com.mnd.healthhub.mis.service.SysConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * FlowRegulation 接口层
 */
@RestController
@RequestMapping("/mis/flow-regulation")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "流量调控管理",description = "流量调控相关接口")
public class FlowRegulationController {

    private final FlowRegulationService flowRegulationService;
    private final SysConfigService sysConfigService;

    @GetMapping("/dept-names")
    @SaCheckLogin
    @Operation(summary = "获取科室名称", description = "获取科室所有名称,用于流量调控下拉选择")
    public R findDepartmentNames() {
        List<String> result = flowRegulationService.getDepartmentNames();
        return R.ok().put("result", result);
    }

    @GetMapping("/list")
    @SaCheckPermission(value = {"ROOT", "FLOW_REGULATION:SELECT"}, mode = SaMode.OR)
    @Operation(summary = "分页查询流量调控列表", description = "根据科室名称、信标UUID等条件分页查询流量调控配置")
    public R pageQuery(@ParameterObject @Valid PageQueryFlowRegulationForm form) {
        Integer pageNo = form.getPageNo();
        Integer pageSize = form.getPageSize();
        Integer startIndex = pageSize * (pageNo - 1);
        Map<String, Object> params = BeanUtil.beanToMap(form);
        params.put("startIndex", startIndex);
        PageResult<MedDepartmentFlowEntity> pageResult = flowRegulationService.queryPage(params);
        return R.ok().put("pageResult", pageResult);
    }

    @GetMapping
    @SaCheckLogin
    @Operation(summary = "获取流量调控模式", description = "通过了Redis缓存来切换流量调控模式")
    public R getFlowRegulationMode() {
        String result = sysConfigService.getFlowRegulationMode(RedisKeyConstant.CONFIG_AUTO_FLOW_REGULATION);
        return R.ok().put("result", Boolean.parseBoolean(result));
    }

    @PostMapping
    @SaCheckPermission(value = {"ROOT", "FLOW_REGULATION:INSERT"}, mode = SaMode.OR)
    @Operation(summary = "更新流量调控配置", description = "新增科室流量调控配置")
    public R updateFlowRegulationMode(@RequestBody @Valid SaveFlowRegulationForm form) {
        MedDepartmentFlowEntity entity = BeanUtil.toBean(form, MedDepartmentFlowEntity.class);
        flowRegulationService.save(entity);
        return R.ok("部门流量调控配置保存成功");
    }

    @GetMapping("/config")
    @SaCheckPermission(value = {"ROOT", "FLOW_REGULATION:SELECT"}, mode = SaMode.OR)
    @Operation(summary = "根据ID查询科室流量配置", description = "根据ID查询科室流量配置")
    public R findById(@Valid @ParameterObject GetDeptFlowByIdForm form) {
        MedDepartmentFlowEntity result = flowRegulationService.findById(form.getId());
        return R.ok().put("result", result);
    }

    @PutMapping
    @SaCheckPermission(value = {"ROOT", "FLOW_REGULATION:UPDATE"}, mode = SaMode.OR)
    @Operation(summary = "更新科室流量配置", description = "更新科室流量配置")
    public R update(@RequestBody @Valid UpdateDeptFlowForm form) {
        MedDepartmentFlowEntity entity = BeanUtil.toBean(form, MedDepartmentFlowEntity.class);
        flowRegulationService.update(entity);
        return R.ok("部门流量调控配置更新成功");
    }

    @DeleteMapping
    @SaCheckPermission(value = {"ROOT", "FLOW_REGULATION:DELETE"}, mode = SaMode.OR)
    @Operation(summary = "删除分流规则", description = "删除科室流量调控配置")
    public R removeByIds(@RequestBody @Valid RemoveDeptFlowByIdsForm form) {
        flowRegulationService.removeByIds(form.getIds());
        return R.ok("部门流量调控配置删除成功");
    }

    @PutMapping("/mode")
    @SaCheckPermission(value = {"ROOT", "FLOW_REGULATION:UPDATE"}, mode = SaMode.OR)
    @Operation(summary = "切换分流模式", description = "切换分流模式")
    public R switchFlowRegulation(@RequestBody @Valid SwitchFlowRegulationModeForm form) {
        boolean result = sysConfigService.setConfigValue(RedisKeyConstant.CONFIG_AUTO_FLOW_REGULATION, form.getMode().toString());
        return R.ok().put("result", result);
    }
}
