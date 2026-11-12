package com.mnd.healthhub.mis.service.Impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.DateTime;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.constant.TradeOrderStatusEnum;
import com.mnd.healthhub.db.entity.TradeOrderEntity;
import com.mnd.healthhub.db.mapper.TradeOrderMapper;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.mis.controller.form.OrderPageQueryForm;
import com.mnd.healthhub.mis.service.TradeOrderService;
import com.mnd.healthhub.pay.PayGateway;
import com.mnd.healthhub.pay.PayQueryResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * TradeOrder 业务实现
 */
@Service("misTradeOrderServiceImpl")
@RequiredArgsConstructor
@Slf4j
public class TradeOrderServiceImpl implements TradeOrderService {

    private final TradeOrderMapper tradeOrderMapper;
    private final PayGateway payGateway;

    @Override
    public PageResult<Map<String, Object>> queryPage(OrderPageQueryForm form) {

        String startDate = form.getStartDate();
        String endDate = form.getEndDate();

        if ((StrUtil.isNotBlank(startDate) && StrUtil.isBlank(endDate)) || (StrUtil.isBlank(startDate) && StrUtil.isNotBlank(endDate))) {
            throw new HisException("开始时间和结束时间不能为空");
        }

        Map<String,Object> params = BeanUtil.beanToMap(form);

        if (StrUtil.isNotBlank(startDate)) {
            DateTime start = DateUtil.parseDate(startDate);
            DateTime end = DateUtil.parseDate(endDate);
            if (start.isAfter(end)) {
                throw new HisException("开始时间不能晚于结束时间");
            }
            // 表单字段是 startDate/endDate（纯日期），而 Mapper 取的是 startTime/endTime 并直接和 create_time(datetime) 比较。
            // 若只把 'yyyy-MM-dd' 传进去，结束日当天 00:00 之后的订单会被 between 漏掉，所以这里显式展开成左闭右开区间：
            // [startDate 00:00:00, endDate+1 00:00:00)。
            params.put("startTime", DateUtil.format(DateUtil.beginOfDay(start), "yyyy-MM-dd HH:mm:ss"));
            params.put("endTime", DateUtil.format(DateUtil.beginOfDay(DateUtil.offsetDay(end, 1)), "yyyy-MM-dd HH:mm:ss"));
        }

        Integer pageNo = form.getPageNo();
        Integer pageSize = form.getPageSize();

        params.put("startIndex", (pageNo - 1) * pageSize);
        long total = tradeOrderMapper.selectPageCountForMis(params);

        List<Map<String, Object>> records = new ArrayList<>();
        if (total > 0) {
            records = tradeOrderMapper.selectPageListForMis(params);
        }

        return PageResult.of(total, records);
    }

    @Override
    public int syncPaymentResults(String[] outTradeNos) {
        log.info("开始同步订单支付结果,待处理订单数量:{}",outTradeNos == null ? 0 : outTradeNos.length);
        if (ArrayUtil.isEmpty(outTradeNos)) {
            log.warn("订单号数组为空");
            return 0;
        }

        int rows = 0;
        int successCount = 0;
        int failCount = 0;
        for (String outTradeNo : outTradeNos) {
            log.debug("正在查询订单支付结果,订单号:{}", outTradeNo);
            if (StrUtil.isBlank(outTradeNo)) {
                failCount++;
                log.warn("订单号为空，跳过");
                continue;
            }
            try {
                // 主动向支付渠道查单：回调可能丢失，这里按订单号兜底补单
                PayQueryResult queryResult = payGateway.query(outTradeNo);
                if (queryResult == null || !queryResult.isSuccess() || StrUtil.isEmpty(queryResult.getTransactionId())) {
                    failCount++;
                    log.warn("未获取到交易号，订单号:{},渠道状态:{}", outTradeNo,
                            queryResult == null ? "UNKNOWN" : queryResult.getTradeState());
                    continue;
                }
                String transactionId = queryResult.getTransactionId();
                // SQL 守卫 order_status in (1, 2)：已付款/已退款/重复同步都不会重复更新
                int updateResult = tradeOrderMapper.updatePayment(outTradeNo, transactionId,
                        TradeOrderStatusEnum.PAID.getCode());
                if (updateResult > 0) {
                    rows += updateResult;
                    successCount++;
                    log.info("订单支付状态更新成功，订单号:{},交易号:{},影响行数:{}", outTradeNo, transactionId, updateResult);
                } else {
                    failCount++;
                    log.warn("订单支付状态更新失败（影响行数为0，可能已关单或已支付），订单号:{},交易号:{}", outTradeNo, transactionId);
                }
            } catch (Exception e) {
                failCount++;
                log.error("同步订单支付结果异常，订单号:{}", outTradeNo, e);
            }
        }
        log.info("支付结果同步完成，总数:{},成功:{},失败:{},更新记录数:{}", outTradeNos.length, successCount, failCount, rows);
        return rows;
    }

    @Override
    public void deleteByOrderId(Long id) {

        if (id == null || id <= 0) {
            throw new HisException("订单ID不合法", 400);
        }

        TradeOrderEntity order = tradeOrderMapper.selectByOrderId(id.intValue());
        if (order == null) {
            throw new HisException("订单不存在", 404);
        }
        // 只允许删除已关闭的订单，避免误删已付款/已预约的单据
        if (order.getOrderStatus() == null || order.getOrderStatus() != 2) {
            throw new HisException("只有已关闭的订单才能删除，当前状态："
                    + TradeOrderStatusEnum.descOf(order.getOrderStatus()), 400);
        }

        int rows = tradeOrderMapper.deleteByOrderId(id);

        if (rows != 1) {
            throw new HisException("删除订单失败", 500);
        }
        log.info("订单删除成功，订单ID:{}", id);
    }

    @Override
    public void refundOffline(String outTradeNo) {
        log.info("开始线下退款，订单号:{}", outTradeNo);
        int rows = tradeOrderMapper.updateStatusToRefunded(outTradeNo);
        if (rows != 1) {
            throw new HisException("退款失败",500);
        }
        log.info("退款成功，订单号:{}", outTradeNo);
    }


}