package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.PromotionRuleEntity;

import java.util.List;
import java.util.Map;

/**
* @author sky
* @description 针对表【promotion_rule(促销规则表)】的数据库操作Mapper
* @createDate 2026-09-10 17:05:50
* @Entity com.mnd.healthhub.db.entity.PromotionRuleEntity
*/
public interface PromotionRuleMapper {

    List<Map<String, Object>> listAll();

    // Query page list of promotion rules
    List<Map<String, Object>> selectPageList(Map<String, Object> params);

    // Query total count of promotion rules
    Long selectPageCount(Map<String, Object> params);

    int insert(PromotionRuleEntity rule);

    PromotionRuleEntity selectById(int id);

    int updateById(PromotionRuleEntity rule);

    int deleteById(Integer ruleId);
}