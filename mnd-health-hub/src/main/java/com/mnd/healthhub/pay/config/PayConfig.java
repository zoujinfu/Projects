package com.mnd.healthhub.pay.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 支付模块配置：开启定时任务（用于「到点关单」，对应教程 05 的第 1452 行「实现到点关单」）。
 */
@Configuration
@EnableScheduling
public class PayConfig {
}
