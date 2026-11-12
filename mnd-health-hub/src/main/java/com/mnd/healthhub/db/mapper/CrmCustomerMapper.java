package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.CrmCustomerEntity;

import java.util.Map;

/**
* @author sky
* @description 针对表【crm_customer(客户信息表)】的数据库操作Mapper
* @createDate 2026-09-10 17:02:55
* @Entity com.mnd.healthhub.db.entity.CrmCustomerEntity
*/
public interface CrmCustomerMapper {

    Integer findIdByPhone(String phone);

    int insert(CrmCustomerEntity customer);

    Map<String, Object> selectById(Integer id);

    int update(Map<String, Object> param);
}




