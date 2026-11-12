package com.mnd.healthhub.pay.service.Impl;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.qrcode.QrCodeUtil;
import cn.hutool.extra.qrcode.QrConfig;
import cn.hutool.json.JSONObject;
import com.mnd.healthhub.common.constant.TradeOrderStatusEnum;
import com.mnd.healthhub.db.entity.PayNotifyLogEntity;
import com.mnd.healthhub.db.entity.TradeOrderEntity;
import com.mnd.healthhub.db.mapper.MedExamPackageMapper;
import com.mnd.healthhub.db.mapper.PayNotifyLogMapper;
import com.mnd.healthhub.db.mapper.TradeOrderMapper;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.front.controller.form.CreatePayOrderForm;
import com.mnd.healthhub.pay.PayGateway;
import com.mnd.healthhub.pay.PayNotification;
import com.mnd.healthhub.pay.PayProperties;
import com.mnd.healthhub.pay.PrepayResult;
import com.mnd.healthhub.pay.service.PayOrderService;
import com.mnd.healthhub.socket.MessagePushEndpoint;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 支付业务实现。
 *
 * <p>与教程 05 的支付主线一一对应，区别只有一个：调的不是微信，而是可切换的 {@link PayGateway}。
 * 因此「创建支付单 → 用户扫码 → 平台回调 → 验签解密 → 幂等改单 → 到点关单」这条链路
 * 在 mock 模式下今天就能完整跑通，拿到真商户号后把 {@code pay.mode} 改成 {@code wechat} 即可。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PayOrderServiceImpl implements PayOrderService {

    /** 回调日志里保留的请求头 */
    private static final List<String> NOTIFY_HEADER_NAMES = List.of(
            "Wechatpay-Serial", "Wechatpay-Timestamp", "Wechatpay-Nonce", "Wechatpay-Signature", "Wechatpay-SignType");

    private final PayGateway payGateway;

    private final PayProperties payProperties;

    private final MedExamPackageMapper medExamPackageMapper;

    private final TradeOrderMapper tradeOrderMapper;

    private final PayNotifyLogMapper payNotifyLogMapper;

    @Override
    public Map<String, Object> createPayOrder(Integer customerId, CreatePayOrderForm form) {
        if (customerId == null) {
            throw new HisException("请先登录", 401);
        }
        // 取商品：MedExamPackageMapper.selectById 是单参数，返回的是驼峰别名（currentPrice 是字符串）
        Map<String, Object> goods = medExamPackageMapper.selectById(form.getGoodsId());
        if (MapUtil.isEmpty(goods)) {
            throw new HisException("商品不存在", 404);
        }
        BigDecimal price = parsePrice(MapUtil.getStr(goods, "currentPrice"));
        int quantity = form.getQuantity() == null ? 1 : form.getQuantity();
        BigDecimal totalAmount = price.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        int amountFen = totalAmount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValueExact();
        if (amountFen <= 0) {
            throw new HisException("商品价格异常，无法下单", 400);
        }

        String outTradeNo = generateOutTradeNo();
        String goodsTitle = StrUtil.blankToDefault(MapUtil.getStr(goods, "packageName"), "体检套餐");

        TradeOrderEntity order = new TradeOrderEntity();
        order.setOutTradeNo(outTradeNo);
        order.setCustomerId(customerId);
        order.setGoodsId(form.getGoodsId());
        order.setGoodsTitle(goodsTitle);
        order.setGoodsPrice(price);
        order.setGoodsImage(StrUtil.blankToDefault(MapUtil.getStr(goods, "coverImage"), ""));
        order.setGoodsDescription(StrUtil.blankToDefault(MapUtil.getStr(goods, "description"), ""));
        order.setQuantity(quantity);
        order.setTotalAmount(totalAmount);
        order.setOrderStatus(TradeOrderStatusEnum.UNPAID.getCode());
        // 教程里这里是 MongoDB 里的商品快照 _id（用于下单后商品改价不影响已下单订单），本练习先用订单号占位
        order.setSnapshotId("snapshot-" + outTradeNo);
        tradeOrderMapper.insert(order);

        PrepayResult prepayResult = payGateway.prepay(outTradeNo, amountFen,
                goodsTitle + " x" + quantity);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("outTradeNo", outTradeNo);
        result.put("orderId", order.getOrderId());
        result.put("amountFen", amountFen);
        result.put("totalAmount", totalAmount);
        result.put("codeUrl", prepayResult.getCodeUrl());
        result.put("qrCodeBase64", generateQrCodeBase64(prepayResult.getCodeUrl()));
        result.put("payMode", payGateway.mode());
        result.put("expireSeconds", payProperties.getPayTimeoutSeconds());
        return result;
    }

    @Override
    public Map<String, Object> handleNotify(String body, Map<String, String> headers) {
        PayNotification notification;
        try {
            notification = payGateway.parseNotify(body, headers);
        } catch (Exception e) {
            log.warn("【支付】回调验签/解密失败：{}", e.getMessage());
            saveNotifyLog(null, null, null, null, 0, 9, body, headers);
            throw new HisException("支付回调验签失败：" + e.getMessage(), 401);
        }

        String outTradeNo = notification.getOutTradeNo();
        TradeOrderEntity order = tradeOrderMapper.selectByOutTradeNo(outTradeNo);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("outTradeNo", outTradeNo);
        result.put("tradeState", notification.getTradeState());

        if (order == null) {
            saveNotifyLog(outTradeNo, notification.getTransactionId(), notification.getTradeState(),
                    notification.getAmountFen(), 1, 4, body, headers);
            throw new HisException("订单不存在：" + outTradeNo, 404);
        }

        int expectFen = toFen(order.getTotalAmount());
        if (notification.getAmountFen() == null || notification.getAmountFen() != expectFen) {
            saveNotifyLog(outTradeNo, notification.getTransactionId(), notification.getTradeState(),
                    notification.getAmountFen(), 1, 3, body, headers);
            throw new HisException("回调金额与订单金额不一致：订单金额=" + expectFen + "分，回调金额="
                    + notification.getAmountFen() + "分", 400);
        }

        if (!"SUCCESS".equalsIgnoreCase(notification.getTradeState())) {
            saveNotifyLog(outTradeNo, notification.getTransactionId(), notification.getTradeState(),
                    notification.getAmountFen(), 1, 5, body, headers);
            result.put("processed", false);
            result.put("reason", "非支付成功状态，已忽略");
            return result;
        }

        // ① 幂等第一道闸：唯一索引插入，重复通知直接命中 DuplicateKeyException
        try {
            saveNotifyLog(outTradeNo, notification.getTransactionId(), notification.getTradeState(),
                    notification.getAmountFen(), 1, 1, body, headers);
        } catch (DuplicateKeyException e) {
            log.info("【支付】收到重复通知，已幂等忽略：outTradeNo={}，transactionId={}", outTradeNo,
                    notification.getTransactionId());
            result.put("processed", false);
            result.put("reason", "重复通知，已幂等忽略");
            result.put("orderStatus", order.getOrderStatus());
            return result;
        }

        // ② 幂等第二道闸：update 语句自带 and order_status = 1
        int rows = tradeOrderMapper.updateStatusAndTransactionId(outTradeNo, notification.getTransactionId(),
                TradeOrderStatusEnum.PAID.getCode());
        if (rows == 0) {
            log.warn("【支付】订单当前不是「未付款」，未更新状态（可能已关单）：outTradeNo={}", outTradeNo);
            result.put("processed", false);
            result.put("reason", "订单不是待支付状态，未更新（可能已关单）");
        } else {
            log.info("【支付】订单支付成功：outTradeNo={}，transactionId={}", outTradeNo,
                    notification.getTransactionId());
            // 销量只在「状态真的从 1 改成 3」这一次累加：重复通知会命中上面的幂等闸，不会重复涨
            try {
                medExamPackageMapper.updateSalesVolume(order.getGoodsId(), order.getQuantity());
                log.info("【支付】商品销量已累加：goodsId={}，数量={}", order.getGoodsId(), order.getQuantity());
            } catch (Exception e) {
                // 支付已经成功了，不能因为销量统计失败把回调打成 500（微信会重试，重试又会被幂等闸拦掉）
                log.error("【支付】更新商品销量失败：goodsId={}，数量={}", order.getGoodsId(), order.getQuantity(), e);
            }
            // 推送支付结果给前端（WebSocket）：只在「状态真的从 1 改成 3」这一次推。
            // 重复通知会命中上面的幂等闸、已关单会走 rows == 0 分支，都不会重复推送。
            // sendInfo 内部已判空 + try/catch，推送失败只打日志，不会把回调打成 500。
            try {
                JSONObject push = new JSONObject();
                push.set("result", true);
                push.set("outTradeNo", outTradeNo);
                push.set("orderStatus", TradeOrderStatusEnum.PAID.getCode());
                MessagePushEndpoint.sendInfo(push.toString(), "customer_" + order.getCustomerId());
            } catch (Exception e) {
                log.warn("【支付】推送支付结果失败：outTradeNo={}", outTradeNo, e);
            }
            result.put("processed", true);
        }

        TradeOrderEntity latest = tradeOrderMapper.selectByOutTradeNo(outTradeNo);
        result.put("orderStatus", latest == null ? null : latest.getOrderStatus());
        result.put("transactionId", notification.getTransactionId());
        return result;
    }

    @Override
    public Map<String, Object> queryPayResult(String outTradeNo) {
        TradeOrderEntity order = getOrderByOutTradeNo(outTradeNo);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("outTradeNo", order.getOutTradeNo());
        result.put("goodsTitle", order.getGoodsTitle());
        result.put("totalAmount", order.getTotalAmount());
        result.put("quantity", order.getQuantity());
        result.put("orderStatus", order.getOrderStatus());
        result.put("orderStatusDesc", TradeOrderStatusEnum.descOf(order.getOrderStatus()));
        result.put("paid", TradeOrderStatusEnum.PAID.getCode().equals(order.getOrderStatus()));
        result.put("transactionId", order.getTransactionId());
        result.put("createTime", order.getCreateTime());
        result.put("payMode", payGateway.mode());
        return result;
    }

    @Override
    public TradeOrderEntity getOrderByOutTradeNo(String outTradeNo) {
        if (StrUtil.isBlank(outTradeNo)) {
            throw new HisException("outTradeNo不能为空", 400);
        }
        TradeOrderEntity order = tradeOrderMapper.selectByOutTradeNo(outTradeNo);
        if (order == null) {
            throw new HisException("订单不存在：" + outTradeNo, 404);
        }
        return order;
    }

    /**
     * 生成商户订单号：MD + 时间戳 + 8 位随机数，共 24 位（trade_order.out_trade_no 是 char(32)）。
     */
    private String generateOutTradeNo() {
        return "MD" + DateUtil.format(new Date(), "yyyyMMddHHmmss") + RandomUtil.randomNumbers(8);
    }

    private BigDecimal parsePrice(String rawPrice) {
        if (StrUtil.isBlank(rawPrice)) {
            throw new HisException("商品价格异常：未取到价格", 400);
        }
        try {
            return new BigDecimal(rawPrice).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new HisException("商品价格格式异常：" + rawPrice, 400);
        }
    }

    private int toFen(BigDecimal amount) {
        return amount == null ? 0 : amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    /**
     * 生成支付二维码（base64），失败不影响下单：前端可以自己拿 codeUrl 渲染二维码。
     *
     * <p>注意：hutool 的 {@code generateAsBase64} 返回值本身已经带 {@code data:image/jpg;base64,} 前缀，
     * 不能再自己拼一次，否则前端 &lt;img src&gt; 会解析失败。</p>
     */
    private String generateQrCodeBase64(String codeUrl) {
        try {
            QrConfig qrConfig = new QrConfig(230, 230);
            qrConfig.setMargin(2);
            return QrCodeUtil.generateAsBase64(codeUrl, qrConfig, "jpg");
        } catch (Throwable e) {
            log.warn("【支付】生成支付二维码失败（不影响下单，前端可用 codeUrl 自行渲染）：{}", e.getMessage());
            return null;
        }
    }

    private void saveNotifyLog(String outTradeNo, String transactionId, String tradeState, Integer amountFen,
                               Integer verifyResult, Integer processState, String body, Map<String, String> headers) {
        PayNotifyLogEntity notifyLog = new PayNotifyLogEntity();
        notifyLog.setOutTradeNo(outTradeNo);
        notifyLog.setTransactionId(transactionId);
        notifyLog.setTradeState(tradeState);
        notifyLog.setAmountFen(amountFen);
        notifyLog.setVerifyResult(verifyResult);
        notifyLog.setProcessState(processState);
        notifyLog.setRawBody(body);
        notifyLog.setRawHeaders(joinNotifyHeaders(headers));
        payNotifyLogMapper.insert(notifyLog);
    }

    private String joinNotifyHeaders(Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return null;
        }
        StringBuilder builder = new StringBuilder();
        for (String name : NOTIFY_HEADER_NAMES) {
            if (headers.containsKey(name)) {
                if (builder.length() > 0) {
                    builder.append("; ");
                }
                builder.append(name).append('=').append(headers.get(name));
            }
        }
        String value = builder.toString();
        return value.length() > 1000 ? value.substring(0, 1000) : value;
    }
}
