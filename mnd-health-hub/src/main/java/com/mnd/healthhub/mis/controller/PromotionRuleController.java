package com.mnd.healthhub.mis.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.bean.BeanUtil;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.R;
import com.mnd.healthhub.db.entity.PromotionRuleEntity;
import com.mnd.healthhub.mis.controller.form.*;
import com.mnd.healthhub.mis.service.PromotionRuleService;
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
@RequestMapping("/mis/rule")
@Slf4j
@RestController("misRuleControllerRest")
@Tag(name = "促销规则管理")
public class PromotionRuleController {

    private final PromotionRuleService promotionRuleService;


    @GetMapping("/list")
    @Operation(summary = "查询促销规则下拉列表")
    @SaCheckPermission(value = {"ROOT", "RULE:SELECT"},mode = SaMode.OR)
    public R list() {
        List<Map<String, Object>> ruleList = promotionRuleService.listAll();
        return R.ok().put("ruleList", ruleList);
    }

    @GetMapping("/page")
    @SaCheckPermission(value = {"ROOT", "RULE:SELECT"},mode = SaMode.OR)
    @Operation(summary = "查询促销规则分页列表")
    public R pageQuery(@ParameterObject @Valid RulePageQueryForm form) {

        PageResult<Map<String, Object>> pageResult = promotionRuleService.pageQuery(form);
        return R.ok().put("pageResult", pageResult);
    }

    @PostMapping
    @Operation(summary = "新增促销规则")
    @SaCheckPermission(value = {"ROOT", "RULE:INSERT"},mode = SaMode.OR)
    public R save(@Valid @RequestBody SavePromotionRuleForm form) {
        PromotionRuleEntity rule = BeanUtil.toBean(form, PromotionRuleEntity.class);
        promotionRuleService.insert(rule);
        return R.ok("新增成功");
    }

    @GetMapping
    @SaCheckPermission(value = {"ROOT", "RULE:SELECT"}, mode = SaMode.OR)
    @Operation(summary = "查询规则详情", description = "根据规则ID查询规则详细信息")
    public R getById(@ParameterObject @Valid GetRuleByIdForm form) {
        PromotionRuleEntity rule = promotionRuleService.getById(form.getRuleId());
        return R.ok().put("result", rule);
    }

    @PutMapping
    @SaCheckPermission(value = {"ROOT", "RULE:UPDATE"}, mode = SaMode.OR)
    @Operation(summary = "修改规则", description = "修改已存在的促销规则")
    public R update(@RequestBody @Valid UpdateRuleForm form) {
        PromotionRuleEntity rule = BeanUtil.toBean(form, PromotionRuleEntity.class);
        promotionRuleService.updateById(rule);
        return R.ok("规则更新成功");
    }

   @DeleteMapping
   @SaCheckPermission(value = {"ROOT", "RULE:DELETE"}, mode = SaMode.OR)
   @Operation(summary = "删除规则", description = "根据规则ID删除促销规则")
   public R delete(@ParameterObject @Valid RemoveRuleByIdForm form) {
        promotionRuleService.removeById(form.getRuleId());
        return R.ok("删除成功");
    }
}
