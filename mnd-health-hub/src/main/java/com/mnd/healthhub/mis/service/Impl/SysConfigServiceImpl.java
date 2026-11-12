package com.mnd.healthhub.mis.service.Impl;

import com.mnd.healthhub.common.constant.RedisKeyConstant;
import com.mnd.healthhub.db.mapper.SysConfigMapper;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.mis.service.SysConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class SysConfigServiceImpl implements SysConfigService {

    private final StringRedisTemplate stringRedisTemplate;
    private final SysConfigMapper sysConfigMapper;

    @Override
    public String getFlowRegulationMode(String configKey) {

        String configValue = stringRedisTemplate.opsForValue().get(RedisKeyConstant.settingKey(configKey));
        log.info("configValue: {}", configValue);
        if (configValue == null) {
            log.error("Config key {} not found", configKey);
            throw new HisException("Redis没有缓存该配置");
        }

        return configValue;

    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setConfigValue(String configKey, String configValue) {

        Map<String, Object> param = new HashMap<>();
        param.put("configKey", configKey);
        param.put("configValue", configValue);
        int rows = sysConfigMapper.updateByConfigKey(param);
        if (rows > 0) {
            stringRedisTemplate.opsForValue().set(RedisKeyConstant.SETTING_PREFIX + configKey, configValue);
            return true;
        }

        return false;

    }
}