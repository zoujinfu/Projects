package com.mnd.healthhub.schedule;


import cn.hutool.core.date.DateTime;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.map.MapUtil;
import com.mnd.healthhub.common.constant.RedisKeyConstant;
import com.mnd.healthhub.db.mapper.MedAppointmentLimitMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class AppointmentSchedule {

    private final StringRedisTemplate stringRedisTemplate;

    private final MedAppointmentLimitMapper medAppointmentLimitMapper;

    @Scheduled(cron = "0 55 23 * * ?")
    public void keep60d() {
        String dateStr = DateUtil.offsetDay(new DateTime(),61).toDateStr();
        log.info("开始生成{}的限流缓存",dateStr);

        String defaultLimitStr = stringRedisTemplate.opsForValue()
                .get(RedisKeyConstant.settingKey(RedisKeyConstant.CONFIG_APPOINTMENT_NUMBER));
        if (defaultLimitStr == null) {
            log.warn("默认预约人数配置不存在");
            return;
        }
        int actualLimit = Integer.parseInt(defaultLimitStr);
        int actualCount = 0;

        Map<String,Object> rule = medAppointmentLimitMapper.selectByAppointmentDate(dateStr);
        if (rule!=null) {
            actualLimit = MapUtil.getInt(rule,"actualLimit");
            actualCount = MapUtil.getInt(rule,"actualCount");
            log.debug("预约人数配置: {}, 已预约人数: {}", actualLimit, actualCount);
        }

        String key = RedisKeyConstant.appointmentKey(dateStr);
        Map<String,String> cache = new HashMap<>();
        cache.put(RedisKeyConstant.APPOINTMENT_FIELD_ACTUAL_LIMIT, String.valueOf(actualLimit));
        cache.put(RedisKeyConstant.APPOINTMENT_FIELD_ACTUAL_COUNT, String.valueOf(actualCount));
        stringRedisTemplate.opsForHash().putAll(key,cache);
        stringRedisTemplate.expireAt(key,DateUtil.offsetDay(new DateTime(),1));
        log.info("{}的限流缓存已生成",dateStr);

    }
}
