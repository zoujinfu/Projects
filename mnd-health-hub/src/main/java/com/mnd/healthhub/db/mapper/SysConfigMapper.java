package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.SysConfigEntity;

import java.util.List;
import java.util.Map;

/**
* @author sky
* @description 针对表【sys_config(系统配置表)】的数据库操作Mapper
* @createDate 2026-09-10 17:05:56
* @Entity com.mnd.healthhub.db.entity.SysConfigEntity
*/
public interface SysConfigMapper {

    List<SysConfigEntity> selectAll();

    int updateByConfigKey(Map<String, Object> param);
}




