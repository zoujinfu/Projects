package com.mnd.healthhub.db.mapper;

import java.util.List;
import java.util.Map;

/**
* @author sky
* @description 针对表【med_department_flow(科室流量调控表)】的数据库操作Mapper
* @createDate 2026-09-10 17:05:00
* @Entity com.mnd.healthhub.db.entity.MedDepartmentFlowEntity
*/
public interface MedDepartmentFlowMapper {


    int updateCurrentCount(Map<String, Object> param);

    List<Map<String, Object>> selectRecommendationsWithWeight();

    List<Map<String, Object>> selectRecommendationsWithPriority();


    List<Map<String, Object>> selectAllList();
}




