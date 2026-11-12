package com.mnd.healthhub.mis.service;

import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.db.entity.PromotionRuleEntity;
import com.mnd.healthhub.mis.controller.form.RulePageQueryForm;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

public interface PromotionRuleService {


    List<Map<String, Object>> listAll();

    PageResult<Map<String, Object>> pageQuery(@Valid RulePageQueryForm form);

    void insert(PromotionRuleEntity rule);

    PromotionRuleEntity getById(@NotNull(message = "ruleId不能为空") @Min(value = 1, message = "ruleId不能小于1") int ruleId);

    void updateById(PromotionRuleEntity rule);

    void removeById(@NotNull(message = "ruleId不能为空") @Min(value = 1, message = "ruleId不能小于1") Integer ruleId);
}
