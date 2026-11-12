package com.mnd.healthhub.mis.service;

import java.util.Map;

public interface CustomerService {

    /**
     * 根据id获取客户摘要信息
     *
     * @param customerId 客户id
     * @return 客户摘要信息
     */
    Map<String, Object> getSummaryById(Integer customerId);
}
