package com.mnd.healthhub.schedule;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import com.mnd.healthhub.common.JsonUtil;
import com.mnd.healthhub.common.constant.RedisKeyConstant;
import com.mnd.healthhub.db.mapper.MedDepartmentFlowMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * FlowRegulationSchedule
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class FlowRegulationSchedule {

    private final StringRedisTemplate stringRedisTemplate;
    private final MedDepartmentFlowMapper medDepartmentFlowMapper;
    @Scheduled(cron = "0,20,40 * * * * ?")
    @Transactional
    public void refreshFlowRegulation() {
        log.info("开始刷新调流缓存");

        //1.统计当前科室的排队的人数
        updateDeptCurrentCount();

        //2.生成推荐科室列表并更新缓存
        refreshRecommendationsCache();


    }

    private void refreshRecommendationsCache() {
        String key = RedisKeyConstant.SETTING_PREFIX + RedisKeyConstant.CONFIG_AUTO_FLOW_REGULATION;
        String value = stringRedisTemplate.opsForValue().get(key);

        if (value == null) {
            log.warn("未查询到流量调控模式配置项,将不刷新缓存");
            return;
        }
        log.info("当前流量调控模式:{}",Boolean.parseBoolean(value) ? "自动调控(根据权重)" : "手动调控(根据优先级)");

        List<Map<String, Object>> recommendations;
        if (Boolean.parseBoolean(value)) {
            recommendations = medDepartmentFlowMapper.selectRecommendationsWithWeight();
        } else  {
            recommendations = medDepartmentFlowMapper.selectRecommendationsWithPriority();
        }

        if (CollUtil.isEmpty(recommendations)) {
            log.warn("未查询到推荐科室");
            return;
        }

        List<String> result = new ArrayList<>(recommendations.size());
        for (Map<String, Object> recommendation : recommendations) {
            result.add(JsonUtil.toJsonStr(recommendation));
        }

        stringRedisTemplate.delete(RedisKeyConstant.FLOW_REGULATION_KEY);
        stringRedisTemplate.opsForList().rightPushAll(RedisKeyConstant.FLOW_REGULATION_KEY, result.toArray(new String[0]));

        log.info("推荐科室列表刷新完成,共 {} 个科室", recommendations.size());


    }

    @Transactional
    public void updateDeptCurrentCount() {

        List<Map<String, Object>> deptList = medDepartmentFlowMapper.selectAllList();
        if (CollUtil.isEmpty(deptList)) {
            log.warn("未查询到调流科室");
        }

        Set<String> keys = stringRedisTemplate.keys(RedisKeyConstant.FLOW_REGULATION_CUSTOMER_KEY);
        if (CollUtil.isEmpty(keys)) {
            log.warn("未查询到排队缓存,所有科室currentCount将设为0");
        }

        for (Map<String, Object> dept : deptList) {

            int deptId = MapUtil.getInt(dept, "id");
            String deptName = MapUtil.getStr(dept, "departmentName");

            int currentCount = 0;
            for (String key : keys) {
                String value = stringRedisTemplate.opsForValue().get(key);
                if (value != null && deptId == Integer.parseInt(value)) {
                    currentCount++;
                }
            }

            Map<String,Object> param = new HashMap<>();
            param.put("id", deptId);
            param.put("currentCount", currentCount);

            int rows = medDepartmentFlowMapper.updateCurrentCount(param);
            if (rows != 1) {
                log.error("更新科室排队人数失败,科室:{},ID:{}",deptName,deptId);
            }
        }

        log.info("科室排队人数统计完成,共 {} 个科室", deptList.size());
    }

}