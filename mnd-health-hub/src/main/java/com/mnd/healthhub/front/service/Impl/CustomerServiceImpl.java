package com.mnd.healthhub.front.service.Impl;

import cn.hutool.core.util.RandomUtil;
import com.mnd.healthhub.common.constant.RedisKeyConstant;
import com.mnd.healthhub.config.satoken.StpCustomerUtil;
import com.mnd.healthhub.db.entity.CrmCustomerEntity;
import com.mnd.healthhub.db.mapper.CrmCustomerMapper;
import com.mnd.healthhub.db.mapper.TradeOrderMapper;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.front.service.CustomerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Customer 业务实现
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerServiceImpl implements CustomerService {

    private final StringRedisTemplate stringRedisTemplate;
    private final TradeOrderMapper tradeOrderMapper;
    private final CrmCustomerMapper crmCustomerMapper;

    @Override
    public boolean sendSmsCode(String phone) {
        // create sms code
        String code = RandomUtil.randomNumbers(6);

        System.out.printf("sms code: %s\n", code);

        String refreshKey = RedisKeyConstant.SMS_CODE_REFRESH + phone;
        String codeKey = RedisKeyConstant.SMS_CODE + phone;

        if (stringRedisTemplate.hasKey(refreshKey)) {
            return false;
        }

        stringRedisTemplate.opsForValue().set(refreshKey, code, 1, TimeUnit.MINUTES);
        stringRedisTemplate.opsForValue().set(codeKey, code, 5, TimeUnit.MINUTES);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> login(String phone, String code) {
        Map<String, Object> map = new HashMap<>();

        String key = RedisKeyConstant.SMS_CODE + phone;
        String refreshKey = RedisKeyConstant.SMS_CODE_REFRESH + phone;

        // check code
        if (!stringRedisTemplate.hasKey(key)) {
            map.put("result", false);
            map.put("msg", "短信验证码已过期");
            return map;
        }

        // check code is right
        String smsCode = stringRedisTemplate.opsForValue().get(refreshKey);

        if (smsCode != null && !smsCode.equals(code)) {
            map.put("result", false);
            map.put("msg", "短信验证码错误");
            return map;
        }

        stringRedisTemplate.delete(key);
        stringRedisTemplate.delete(refreshKey);

        Integer id = crmCustomerMapper.findIdByPhone(phone);
        if (id == null) {
            CrmCustomerEntity customer = new CrmCustomerEntity();
            customer.setPhone(phone);
            int rows = crmCustomerMapper.insert(customer);
            if (rows != 1) {
                map.put("result", false);
                map.put("msg", "用户注册失败,请稍候再试");
                return map;
            }
            id = customer.getId();
        }

        map.put("result", true);
        map.put("id", id);
        map.put("msg", "登录成功");
        return map;
    }

    @Override
    public Map<String, Object> getSummaryById() {
        Integer id = StpCustomerUtil.getLoginIdAsInt();
        Map<String, Object> map = crmCustomerMapper.selectById(id);
        if (map == null) {
            throw new HisException("用户不存在");
        }
        map.putAll(tradeOrderMapper.selectSummaryByCustomerId(id));
        return map;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Map<String, Object> param) {
        int rows = crmCustomerMapper.update(param);
        if (rows != 1) {
            throw new HisException("客户消息更新失败");
        }
        log.info("客户消息更新成功: id{}", param.get("id"));
       }


}