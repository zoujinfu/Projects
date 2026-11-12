package com.mnd.healthhub.mis.service;

import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.db.entity.MedDepartmentFlowEntity;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

/**
 * FlowRegulation 业务接口
 */
public interface FlowRegulationService {

    List<String> getDepartmentNames();

    /**
     * 分页查询部门体检调流数据
     *
     * @param params 查询条件
     * @return 分页对象
     */
    PageResult<MedDepartmentFlowEntity> queryPage(Map<String, Object> params);


    void save(MedDepartmentFlowEntity entity);

    MedDepartmentFlowEntity findById(@NotNull(message = "id不能为空") @Min(value = 1, message = "id不能小于1") Integer id);

    void update(MedDepartmentFlowEntity entity);

    void removeByIds(@NotEmpty(message = "ids不能为空") Integer[] ids);
}
