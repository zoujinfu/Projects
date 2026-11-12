package com.mnd.healthhub.pay.job;

import com.mnd.healthhub.db.mapper.TradeOrderMapper;
import com.mnd.healthhub.pay.PayProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 到点关单：把超过有效期仍未支付的订单关掉（order_status 1 → 2）。
 *
 * <p>与教程 05「实现到点关单」一致：真正兜底的是 SQL 里的 {@code where order_status = 1} 条件，
 * 即使定时任务和支付回调同时发生，也只会有一边生效。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PayOrderCloseJob {

    private final TradeOrderMapper tradeOrderMapper;

    private final PayProperties payProperties;

    @Scheduled(initialDelay = 30_000, fixedDelay = 60_000)
    public void closeExpiredOrders() {
        int minutes = Math.max(1, payProperties.getPayTimeoutSeconds() / 60);
        int rows = tradeOrderMapper.closeExpiredOrders(minutes);
        if (rows > 0) {
            log.info("【支付】已关闭 {} 笔超时未支付订单（下单超过 {} 分钟）", rows, minutes);
        }
    }
}
