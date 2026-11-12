package com.mnd.healthhub.async;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateField;
import cn.hutool.core.date.DateRange;
import cn.hutool.core.date.DateTime;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.map.MapUtil;
import com.mnd.healthhub.common.JsonUtil;
import com.mnd.healthhub.common.constant.RedisKeyConstant;
import com.mnd.healthhub.db.entity.SysConfigEntity;
import com.mnd.healthhub.db.mapper.MedAppointmentLimitMapper;
import com.mnd.healthhub.db.mapper.MedDepartmentFlowMapper;
import com.mnd.healthhub.db.mapper.SysConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class AsyncInitWork {

    private final SysConfigMapper sysConfigMapper;

    private final StringRedisTemplate stringRedisTemplate;

    private final MedAppointmentLimitMapper medAppointmentLimitMapper;

    private final MedDepartmentFlowMapper medDepartmentFlowMapper;


    @Async("taskExecutor")
    public void initWork() {
        log.info("开始异步初始化任务");
        long startTime = System.currentTimeMillis();

        loadSystemConfigs();
        loadAppointmentLimitRules();
        updateFlowRegulationCache();

        log.info("异步初始化任务完成，耗时：{}ms", System.currentTimeMillis() - startTime);
    }

    private void loadAppointmentLimitRules() {
        log.debug("开始写入预约限制规则到Redis");

        DateTime startDate = DateUtil.tomorrow();
        DateTime endDate = startDate.offsetNew(DateField.DAY_OF_MONTH,59);

        log.debug("预约限制规则开始时间：{}，结束时间：{}", startDate, endDate);

        List<Map<String, Object>> dbRules = medAppointmentLimitMapper.selectLimitRulesByDateRange(DateUtil.formatDate(startDate), DateUtil.formatDate(endDate));
        Map<String,Map<String,Object>> ruleMap = new HashMap<>();
        if (CollUtil.isNotEmpty(dbRules)) {
            for (Map<String,Object> rule : dbRules) {
                ruleMap.put(MapUtil.getStr(rule,"appointmentDate"),rule);
            }
        }

        String defaultLimitStr = stringRedisTemplate.opsForValue()
                .get(RedisKeyConstant.settingKey(RedisKeyConstant.CONFIG_APPOINTMENT_NUMBER));
        int defaultLimit = 0;
        if (defaultLimitStr != null) {
            defaultLimit = Integer.parseInt(defaultLimitStr);
        }

        DateRange range = DateUtil.range(startDate,endDate,DateField.DAY_OF_MONTH);
        int successCount = 0;

        for (DateTime date : range) {
            String dateStr = DateUtil.formatDate(date);
            Map<String,Object> rule = ruleMap.get(dateStr);
            int actualLimit = defaultLimit;
            int actualCount = 0;
            if (rule != null) {
                actualLimit = MapUtil.getInt(rule,"actualLimit");
                actualCount = MapUtil.getInt(rule,"actualCount");
            }

            String key = RedisKeyConstant.appointmentKey(dateStr);
            Map<String,String> cache = new HashMap<>();
            cache.put(RedisKeyConstant.APPOINTMENT_FIELD_ACTUAL_LIMIT, String.valueOf(actualLimit));
            cache.put(RedisKeyConstant.APPOINTMENT_FIELD_ACTUAL_COUNT, String.valueOf(actualCount));
            stringRedisTemplate.opsForHash().putAll(key,cache);

            stringRedisTemplate.expireAt(key,DateUtil.beginOfDay(date).offsetNew(DateField.DAY_OF_MONTH,1));
            successCount++;
        }
        log.debug("限流规则已加载到Redis，共{}条", successCount);
    }

    private void loadSystemConfigs() {
       log.debug("开始写入系统配置到Redis");
       List<SysConfigEntity> sysConfigEntities = sysConfigMapper.selectAll();

       if (sysConfigEntities.isEmpty()) {
           log.warn("系统配置为空");
           return;
       }
       for (SysConfigEntity sysConfigEntity : sysConfigEntities) {
           stringRedisTemplate.opsForValue().set(RedisKeyConstant.settingKey(sysConfigEntity.getConfigKey()), sysConfigEntity.getConfigValue());
       }
       log.info("系统配置写入Redis完成, 共写入{}条", sysConfigEntities.size());

    }

    private void updateFlowRegulationCache() {

        int rows = medDepartmentFlowMapper.updateCurrentCount(Map.of("currentCount", 0));
        if (rows <= 0) {
            log.error("更新部门流量 currentCount 失败，受影响行数：{}", rows);
            return;
        }

        log.info("更新部门流量 currentCount 成功，受影响行数：{}", rows);

        String value = stringRedisTemplate.opsForValue().get(RedisKeyConstant.SETTING_PREFIX + RedisKeyConstant.CONFIG_AUTO_FLOW_REGULATION);

        boolean mode = Boolean.parseBoolean(value);
        log.info("当前调流模式是: {}",mode ? "自动调流(按权重)" : "手动调流(按优先级)");
        List<Map<String, Object>> recommendations;
        if (mode) {
            recommendations = medDepartmentFlowMapper.selectRecommendationsWithWeight();
        } else {
            recommendations = medDepartmentFlowMapper.selectRecommendationsWithPriority();
        }

        List<String> result = new ArrayList<>();
        for (Map<String, Object> recommendation : recommendations) {
            result.add(JsonUtil.toJsonStr(recommendation));
        }

        stringRedisTemplate.delete(RedisKeyConstant.FLOW_REGULATION_KEY);
        stringRedisTemplate.opsForList().rightPushAll(RedisKeyConstant.FLOW_REGULATION_KEY, result.toArray(new String[0]));
    }
}
