package com.mnd.healthhub.front.service;

import java.util.Map;

public interface CustomerImService {

    /**
     * 给客户创建IM账户
     *
     * @param customerId 客户id
     * @return 客户的登录凭证
     */
    Map<String, Object> createAccount(int customerId);
}
