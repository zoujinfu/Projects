package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.MedDepartmentFlowEntity;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.Map;

/**
 * FlowRegulation Mapper
 */
public interface FlowRegulationMapper {

    List<String> getDepartmentNames();

    /**
     * 根据查询条件查询部门体检调流数据
     *
     * @param params 查询条件
     * @return 部门体检调流列表
     */
    List<MedDepartmentFlowEntity> selectPageList(Map<String, Object> params);

    /**
     * 根据查询条件查询部门体检调流总记录条数
     *
     * @param params 查询条件
     * @return 总记录条数
     */
    Long selectPageCount(Map<String, Object> params);

    int insert(MedDepartmentFlowEntity entity);

    MedDepartmentFlowEntity selectById(Integer id);

    int update(MedDepartmentFlowEntity entity);

    int deleteBatchIds(List<@NotEmpty(message = "ids不能为空") Integer> ids);

    //List<Map<String, Object>> selectAllDept();
}
