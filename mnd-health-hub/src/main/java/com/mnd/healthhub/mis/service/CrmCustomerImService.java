package com.mnd.healthhub.mis.service;

import java.util.Map;

public interface CrmCustomerImService {

    /**
     * 给大健康客服专员颁发登录凭证。
     *
     * @return 客服专员的登录凭证（sdkAppId / account / userSig）
     */
    Map<String, Object> getServiceAccount();
}
