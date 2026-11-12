-- 支付回调通知日志表：审计 + 幂等
-- 幂等靠唯一索引 uk_trade_transaction(out_trade_no, transaction_id)：同一条通知重复到达时插不进去。
-- 说明：本机库在 ShardingSphere-Proxy(3320) 后面，DDL 直接在写节点 mysql_a_m 上执行，由 MGR 复制到其他节点。
CREATE TABLE IF NOT EXISTS `pay_notify_log`
(
    `id`             bigint       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `out_trade_no`   char(32)              DEFAULT NULL COMMENT '商户订单号（验签失败时可能为空）',
    `transaction_id` char(32)              DEFAULT NULL COMMENT '微信支付订单号',
    `trade_state`    varchar(32)           DEFAULT NULL COMMENT '交易状态，如 SUCCESS',
    `amount_fen`     int                   DEFAULT NULL COMMENT '回调金额（分）',
    `verify_result`  tinyint      NOT NULL DEFAULT 0 COMMENT '验签结果：1=通过 0=失败',
    `process_state`  tinyint      NOT NULL DEFAULT 0 COMMENT '处理结果：1=已处理 2=重复通知 3=金额不符 4=订单不存在 5=非成功状态 9=验签/解密失败',
    `raw_body`       mediumtext COMMENT '回调报文原始 body',
    `raw_headers`    varchar(1000)         DEFAULT NULL COMMENT '回调请求头（Wechatpay-*）',
    `create_time`    datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_trade_transaction` (`out_trade_no`, `transaction_id`),
    KEY `idx_out_trade_no` (`out_trade_no`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='支付回调通知日志表';
