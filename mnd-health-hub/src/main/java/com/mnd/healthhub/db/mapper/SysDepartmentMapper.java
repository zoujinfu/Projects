package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.SysDepartmentEntity;

import java.util.List;
import java.util.Map;

/**
* @author sky
* @description 针对表【sys_department(部门信息表)】的数据库操作Mapper
* @createDate 2026-09-10 17:05:59
* @Entity com.mnd.healthhub.db.entity.SysDepartmentEntity
*/
public interface SysDepartmentMapper {

    List<Map<String, Object>> listAll();
}


