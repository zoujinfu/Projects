package com.mnd.healthhub.app.service;


import cn.hutool.json.JSONObject;

import java.util.List;

public interface FlowRegulationService {
    /**
     * 获取推荐列表
     *
     * @return 推荐列表
     */
    List<JSONObject> getRecommendations();
}
