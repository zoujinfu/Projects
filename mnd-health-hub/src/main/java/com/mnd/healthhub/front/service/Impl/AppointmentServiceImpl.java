package com.mnd.healthhub.front.service.Impl;


import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.constant.RedisKeyConstant;
import com.mnd.healthhub.db.entity.MedExamAppointmentEntity;
import com.mnd.healthhub.db.mapper.MedAppointmentLimitMapper;
import com.mnd.healthhub.db.mapper.MedExamAppointmentMapper;
import com.mnd.healthhub.db.mapper.TradeOrderMapper;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.front.service.AppointmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;


@Slf4j
@Service("frontAppointmentService")
@RequiredArgsConstructor
public class AppointmentServiceImpl implements AppointmentService {

    private final StringRedisTemplate stringRedisTemplate;
    private final MedExamAppointmentMapper medExamAppointmentMapper;
    private final MedAppointmentLimitMapper medAppointmentLimitMapper;
    private final TradeOrderMapper tradeOrderMapper;

    private static final String SUCCESS = "预约成功";
    private static final String FULL = "当天预约已满，请选择其它日期";
    private static final String FAIL = "预约失败";
    private static final String ALREADY_APPOINTED = "该订单已预约，请勿重复提交";
    private static final String PROCESSING = "预约处理中，请稍后重试";

    // Redis Key 前缀统一收敛到 RedisKeyConstant，这里只保留锁时长
    // 订单锁持有时长（秒），需覆盖一次预约的最大处理时间
    private static final long ORDER_LOCK_SECONDS = 10L;
    // 订单状态码：已预约
    private static final int ORDER_STATUS_APPOINTED = 5;
    // Redis 回滚最大重试次数（应对网络抖动等临时故障）
    private static final int ROLLBACK_MAX_RETRIES = 3;
    // Redis 回滚重试间隔时间（毫秒）
    private static final long ROLLBACK_RETRY_INTERVAL_MS = 100L;


    @Override
    @Transactional(rollbackFor = Exception.class)
    public String save(MedExamAppointmentEntity entity) {

        String dateStr = entity.getAppointmentDate();
        String key = RedisKeyConstant.appointmentKey(dateStr);

        log.info("预约日期：{}，订单号：{}", dateStr, entity.getOrderId());

        //0. 同一订单加互斥锁：幂等校验是「先查后插」，并发下会同时查到 0 条而重复写入
        String lockKey = RedisKeyConstant.appointmentOrderLockKey(entity.getOrderId());
        if (!tryLock(lockKey)) {
            log.warn("订单预约正在处理中，拒绝并发提交，订单号：{}", entity.getOrderId());
            return PROCESSING;
        }
        releaseLockAfterTransaction(lockKey);

        //1. 幂等校验：同一订单只允许存在一条预约记录，防止重复扣减号源
        int appointCount = tradeOrderMapper.countAppointmentsByOrderId(entity.getOrderId());
        if (appointCount > 0) {
            log.warn("订单已存在预约记录，拒绝重复预约，订单号：{}，已有记录数：{}", entity.getOrderId(), appointCount);
            return ALREADY_APPOINTED;
        }

        //2. 执行lua脚本
        Long result = executeLuaScript(key);
        if (result == null || result == -1) {
            log.error("Redis缓存异常,key:{},预约日期:{}", key, dateStr);
            return FAIL;
        }

        if (result == 0) {
            log.error("当前预约已满，预约日期：{}", dateStr);
            return FULL;
        }

        log.info("预约成功，预约日期：{}", dateStr);
        //3. 执行数据库操作
        try {
            saveAppointmentToDatabase(entity,key);
            log.info("预约成功，预约日期：{},订单号：{}", dateStr, entity.getAppointmentNo());
            return SUCCESS;
        } catch (Exception e) {
            log.error("数据库操作失败,开始回滚Redis缓存,预约日期: {},订单号: {}", dateStr, entity.getOrderId(), e);
            rollbackRedis(key);
            // 业务异常原样抛出，避免出现「预约失败预约失败…」这类重复前缀
            if (e instanceof HisException hisException) {
                throw hisException;
            }
            throw new HisException("预约失败：" + e.getMessage(), 500);
        }


    }

    @Override
    public PageResult<Map<String, Object>> getAppointmentList(Map<String, Object> params) {
        long total = medExamAppointmentMapper.selectPageCount(params);
        List<Map<String, Object>> records = new ArrayList<>();
        if (total > 0) {
            records = medExamAppointmentMapper.selectPageList(params);
        }
        return PageResult.of(total, records);
    }

    private void saveAppointmentToDatabase(MedExamAppointmentEntity entity, String key) {
        //1. 保存预约记录
        log.debug("开始保存预约记录,订单号:{}", entity.getOrderId());
        int insertRows = medExamAppointmentMapper.insert(entity);
        if (insertRows != 1) {
            throw new HisException("保存预约记录失败,影响行数:" + insertRows);
        }

        //2. 从Redis取出actualLimit
        Map<Object, Object> hash = stringRedisTemplate.opsForHash().entries(key);
        int actualLimit = Integer.parseInt(hash.get(RedisKeyConstant.APPOINTMENT_FIELD_ACTUAL_LIMIT).toString());

        //3. 更新/插入预约限额表
        log.debug("开始更新/插入预约限额表,预约日期:{},实际限流:{}", entity.getAppointmentDate(), actualLimit);
        Map<String, Object> limitMap = buildLimitMap(entity, actualLimit);
        // 注意：MySQL 对 INSERT ... ON DUPLICATE KEY UPDATE 的 affectedRows 语义是
        // 插入新行=1、更新已有行=2、更新但值未变化=0，因此不能用 == 1 判定成功
        int limitRows = medAppointmentLimitMapper.saveOrUpdateAppointmentLimit(limitMap);
        if (limitRows <= 0) {
            throw new HisException("更新/插入预约限额表失败,影响行数:" + limitRows);
        }

        //4. 更新订单状态
        log.debug("开始更新订单状态,订单号:{},状态:{}", entity.getOrderId(), ORDER_STATUS_APPOINTED);
        int updateRows = tradeOrderMapper.updateStatus(entity.getOrderId(), ORDER_STATUS_APPOINTED);
        if (updateRows != 1) {
            throw new HisException("更新订单状态失败,影响行数:" + updateRows);
        }
    }

    private Map<String, Object> buildLimitMap(MedExamAppointmentEntity entity, int actualLimit) {
        Map<String,Object> map = new HashMap<>();
        map.put("appointmentDate", entity.getAppointmentDate());
        map.put("actualLimit", actualLimit);
        map.put("maxLimit", actualLimit);
        map.put("remark","预约限流");
        return map;
    }

    /**
     * 抢同一订单的互斥锁，保证「查是否已预约」和「写预约记录」不被并发穿透。
     * 锁设置了过期时间，避免持有者宕机后死锁。
     */
    private boolean tryLock(String lockKey) {
        Boolean locked = stringRedisTemplate.opsForValue()
                .setIfAbsent(lockKey, "1", Duration.ofSeconds(ORDER_LOCK_SECONDS));
        return Boolean.TRUE.equals(locked);
    }

    /**
     * 事务提交/回滚之后再释放锁。
     *
     * <p>若在 finally 里直接删锁，锁会先于事务提交释放，下一个请求拿到锁时仍读不到
     * 未提交的预约记录，幂等校验照样会失效。</p>
     */
    private void releaseLockAfterTransaction(String lockKey) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    stringRedisTemplate.delete(lockKey);
                }
            });
        } else {
            stringRedisTemplate.delete(lockKey);
        }
    }

    private void rollbackRedis(String key) {
        log.warn("开始回滚Redis缓存,key: {}", key);
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("rollbackRedisAppointment.lua"));
        script.setResultType(Long.class);

        for (int i = 1; i <= ROLLBACK_MAX_RETRIES; i++) {

            try {
                Long result = stringRedisTemplate.execute(script, Collections.singletonList(key), "1");
                // 脚本返回 1=已回滚，0=计数已为 0（无需回滚，幂等），两者都视为完成
                if (result != null && result >= 0) {
                    log.info("Redis缓存回滚完成,key: {},result: {},重试次数: {}", key, result, i);
                    return;
                }
                log.warn("Redis缓存回滚失败,key: {},result: {},重试次数: {}", key, result, i);
            } catch (Exception e) {
                log.error("Redis缓存回滚失败,key: {},重试次数: {}", key, i, e);
            }

            if (i < ROLLBACK_MAX_RETRIES) {
                try {
                    Thread.sleep(ROLLBACK_RETRY_INTERVAL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.warn("回滚重试被中断了,key: {}", key);
                    break;
                }
            }
        }
        String errorMsg = String.format("Redis缓存回滚失败,key: %s,时间:%s,需要人工处理",
                key, LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        log.error(errorMsg);
        // TODO: 写入补充表或警告
    }

    private Long executeLuaScript(String key) {
        try {
            DefaultRedisScript<Long> script = new DefaultRedisScript<>();
            script.setLocation(new ClassPathResource("updateRedisAppointment.lua"));
            script.setResultType(Long.class);
            return stringRedisTemplate.execute(script, Collections.singletonList(key), "1");
        } catch (DataAccessException e) {
            log.error("执行lua脚本失败,key: {}", key, e);
            return null;
        }
    }
}
