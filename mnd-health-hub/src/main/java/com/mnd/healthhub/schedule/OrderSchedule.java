package com.mnd.healthhub.schedule;


import com.mnd.healthhub.db.mapper.TradeOrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
@Slf4j
@Component
public class OrderSchedule {

    private final TradeOrderMapper tradeOrderMapper;

    @Scheduled(cron = "0 0 * * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void closeOrder() {
        int rows = tradeOrderMapper.closeOrder();
        if (rows > 0) {
            log.info("关闭了{}个未支付的订单",rows);
        } else {
            log.debug("没有未支付订单");
        }
    }
}