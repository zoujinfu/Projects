package com.mnd.healthhub.app.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.mnd.healthhub.app.service.FlowRegulationService;
import com.mnd.healthhub.common.constant.RedisKeyConstant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service("appFlowRegulationService")
@Slf4j
@RequiredArgsConstructor
public class FlowRegulationServiceImpl implements FlowRegulationService {

    private final StringRedisTemplate stringRedisTemplate;


    @Override
    public List<JSONObject> getRecommendations() {

        List<String> list = stringRedisTemplate.opsForList().range(RedisKeyConstant.FLOW_REGULATION_KEY, 0, -1);

        if (CollUtil.isEmpty(list)) {
            log.warn("调流缓存为空");
            return new ArrayList<>();
        }

        List<JSONObject> result = new ArrayList<>(list.size());
        for (String item : list) {
            JSONObject json = JSONUtil.parseObj(item);
            result.add(json);
        }
        log.info("获取调流缓存成功，共{}条数据", result.size());
        return result;
    }
}