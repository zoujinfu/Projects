package com.mnd.healthhub.mis.service.Impl;

import com.mnd.healthhub.db.mapper.CrmCustomerMapper;
import com.mnd.healthhub.db.mapper.TradeOrderMapper;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.mis.service.CustomerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * MIS 端客户摘要信息。
 *
 * <p>bean 名显式指定为 {@code misCustomerService}：业务端已有同名实现
 * {@code com.mnd.healthhub.front.service.Impl.CustomerServiceImpl}（默认 bean 名 customerServiceImpl），
 * 不显式命名会导致两个 CustomerServiceImpl 抢同一个 bean 名。</p>
 */
@Service("misCustomerService")
@Slf4j
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {

    private final CrmCustomerMapper customerMapper;
    private final TradeOrderMapper tradeOrderMapper;

    @Override
    public Map<String, Object> getSummaryById(Integer customerId) {
        Map<String, Object> map = customerMapper.selectById(customerId);
        if (map == null) {
            throw new HisException("客户信息不存在", 400);
        }
        // 订单统计：totalAmount / totalCount / totalQuantity
        map.putAll(tradeOrderMapper.selectSummaryByCustomerId(customerId));
        return map;
    }
}
