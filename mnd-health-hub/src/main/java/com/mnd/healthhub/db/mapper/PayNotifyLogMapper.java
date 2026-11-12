package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.PayNotifyLogEntity;

/**
* @author sky
* @description 针对表【pay_notify_log(支付回调通知日志表)】的数据库操作Mapper
* @Entity com.mnd.healthhub.db.entity.PayNotifyLogEntity
*/
public interface PayNotifyLogMapper {

    /**
     * 记录一次支付回调。唯一索引 uk_trade_transaction 冲突时会抛 DuplicateKeyException，业务侧据此判定重复通知。
     */
    int insert(PayNotifyLogEntity notifyLog);
}
