package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.SysRoleEntity;

import java.util.List;
import java.util.Map;

/**
* @author sky
* @description 针对表【sys_role(系统角色表)】的数据库操作Mapper
* @createDate 2026-09-10 17:06:11
* @Entity com.mnd.healthhub.db.entity.SysRoleEntity
*/
public interface SysRoleMapper {

    // query all roles
    List<Map<String, Object>> listAll();
}




