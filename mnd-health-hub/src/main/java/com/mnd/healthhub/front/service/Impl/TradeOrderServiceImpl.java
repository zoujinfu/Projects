package com.mnd.healthhub.front.service.Impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.qrcode.QrCodeUtil;
import cn.hutool.extra.qrcode.QrConfig;
import com.mnd.healthhub.common.JsonUtil;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.constant.RedisKeyConstant;
import com.mnd.healthhub.common.constant.TradeOrderStatusEnum;
import com.mnd.healthhub.config.satoken.StpCustomerUtil;
import com.mnd.healthhub.db.entity.GoodsSnapshotEntity;
import com.mnd.healthhub.db.entity.TradeOrderEntity;
import com.mnd.healthhub.db.mapper.GoodsSnapshotDao;
import com.mnd.healthhub.db.mapper.MedExamPackageMapper;
import com.mnd.healthhub.db.mapper.TradeOrderMapper;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.front.controller.form.OrderPageQueryForm;
import com.mnd.healthhub.front.service.TradeOrderService;
import com.mnd.healthhub.pay.PayGateway;
import com.mnd.healthhub.pay.PayProperties;
import com.mnd.healthhub.pay.PayQueryResult;
import com.mnd.healthhub.pay.PrepayResult;
import com.mnd.healthhub.pay.RefundNotification;
import com.mnd.healthhub.pay.RefundRequest;
import com.mnd.healthhub.pay.RefundResult;
import com.ql.util.express.DefaultContext;
import com.ql.util.express.ExpressRunner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
@RequiredArgsConstructor
public class TradeOrderServiceImpl implements TradeOrderService {

    private final TradeOrderMapper tradeOrderMapper;
    private final MedExamPackageMapper medExamPackageMapper;
    private final PayGateway payGateway;
    private final PayProperties payProperties;
    private final StringRedisTemplate stringRedisTemplate;
    private final GoodsSnapshotDao goodsSnapshotDao;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createPayment(int customerId, Integer goodsId, Integer buyCount) {

        log.info("开始创建订单支持,用户: {},商品: {},数量: {}", customerId, goodsId, buyCount);

        log.debug("检查用户[{}]是否触发风控限制", customerId);
        if (tradeOrderMapper.isCustomerReachedDailyLimit(customerId)) {
            log.warn("用户[{}]已触发风控限制，无法创建订单", customerId);
            return null;
        }

        // 查找商品详情
        Map<String, Object> map = medExamPackageMapper.selectPackageWithPromotionForOrder(goodsId);

        if (map == null || map.isEmpty()) {
            log.warn("商品[{}]不存在", goodsId);
            throw new HisException("套餐不存在", 404);
        }

        String packageCode = MapUtil.getStr(map, "packageCode");
        String packageName = MapUtil.getStr(map, "packageName");
        String description = MapUtil.getStr(map, "description");
        String coverImage = MapUtil.getStr(map, "coverImage");
        String currentPrice = MapUtil.getStr(map, "currentPrice");
        String originalPrice = MapUtil.getStr(map, "originalPrice");
        String packageType = MapUtil.getStr(map, "packageType");
        String md5Hash = MapUtil.getStr(map, "md5Hash");
        String ruleContent = MapUtil.getStr(map, "ruleContent");
        String ruleName = MapUtil.getStr(map, "ruleName");

        String temp = MapUtil.getStr(map, "departmentExam");
        List<Map> departmentExam = temp != null ? JsonUtil.toList(temp, Map.class) : null;


        temp = MapUtil.getStr(map, "labExam");
        List<Map> labExam = temp != null ? JsonUtil.toList(temp, Map.class) : null;

        temp = MapUtil.getStr(map, "medicalExam");
        List<Map> medicalExam = temp != null ? JsonUtil.toList(temp, Map.class) : null;

        temp = MapUtil.getStr(map, "otherExam");
        List<Map> otherExam = temp != null ? JsonUtil.toList(temp, Map.class) : null;

        temp = MapUtil.getStr(map, "examItems");
        List<Map> examItems = temp != null ? JsonUtil.toList(temp, Map.class) : null;

        temp = MapUtil.getStr(map, "tags");
        List<String> tags = temp != null ? JsonUtil.toList(temp, String.class) : null;


        log.info("套餐信息解析完成,用户: {},套餐: {},套餐名称: {}", customerId, goodsId, packageName);

        // 计算订单金额
        BigDecimal totalAmount = null;

        // 规则里可能带 .toString()，返回的是字符串而不是数字，必须先转成 BigDecimal 再比对
        BigDecimal plainTotal = new BigDecimal(currentPrice).multiply(BigDecimal.valueOf(buyCount));

        if (StrUtil.isBlank(ruleContent)) {
            // 无促销规则：总价 = 单价 × 数量
            totalAmount = plainTotal;
            log.debug("无促销规则，总价：{} × {} = {}", currentPrice, buyCount, totalAmount);
        } else {
            // 有促销规则：执行规则引擎
            try {
                ExpressRunner runner = new ExpressRunner();
                DefaultContext<String, Object> context = new DefaultContext<>();
                context.put("number", buyCount);
                context.put("price", currentPrice);

                Object result = runner.execute(ruleContent, context, null, true, false);
                totalAmount = new BigDecimal(result.toString());
                log.info("促销规则[{}]执行完成，输入：数量={}，单价={}，结果：{}", ruleName, buyCount, currentPrice, totalAmount);
            } catch (Exception e) {
                log.error("促销规则执行异常，规则：{}，数量：{}，单价：{}", ruleContent, buyCount, currentPrice, e);
                throw new HisException("执行规则引擎错误", e);
            }

            // 活动规则是「可选优化项」，不能反过来坑用户：
            // 规则算出来比不打折还贵（规则写错、或语义就是加价）时，按不打折的金额走，并记 warn 便于排查规则。
            // 支付金额直接来自这里，所以宁可少收、不可多收。
            if (totalAmount.compareTo(plainTotal) > 0) {
                log.warn("促销规则[{}]计算结果 {} 高于原价合计 {}，已回落为原价，请检查规则配置", ruleName, totalAmount, plainTotal);
                totalAmount = plainTotal;
            }
        }

        // 1. 生成交易流水号（快照、订单、支付单都靠它关联）
        String outTradeNo = IdUtil.simpleUUID().toUpperCase();
        log.debug("生成交易流水号: {}", outTradeNo);

        // 2. 金额转换: 元 -> 分 (微信支付金额单位为分)
        int totalAmountInFen = NumberUtil.round(NumberUtil.mul(totalAmount, BigDecimal.valueOf(100)), 0).intValue();
        log.debug("转换为分后金额: {}", totalAmountInFen);

        // 3. 先补商品快照、再落订单，最后才调支付接口：
        //    顺序反了会出现「支付单已生成、订单却不存在」，用户付款后回调按 out_trade_no 查不到订单，直接 404
        // 创建商品快照（如果不存在）
        String snapshotId = null;
        try {
            snapshotId = goodsSnapshotDao.hasGoodsSnapshot(md5Hash);
            if (snapshotId == null) {
                GoodsSnapshotEntity goodsSnapshot = new GoodsSnapshotEntity();
                goodsSnapshot.setId(goodsId);
                goodsSnapshot.setPackageCode(packageCode);
                goodsSnapshot.setPackageName(packageName);
                goodsSnapshot.setDescription(description);
                goodsSnapshot.setDepartmentExam(departmentExam);
                goodsSnapshot.setLabExam(labExam);
                goodsSnapshot.setMedicalExam(medicalExam);
                goodsSnapshot.setOtherExam(otherExam);
                goodsSnapshot.setCoverImage(coverImage);
                goodsSnapshot.setOriginalPrice(new BigDecimal(originalPrice));
                goodsSnapshot.setCurrentPrice(new BigDecimal(currentPrice));
                goodsSnapshot.setPackageType(packageType);
                goodsSnapshot.setTags(tags);
                goodsSnapshot.setRuleName(ruleName);
                goodsSnapshot.setRuleContent(ruleContent);
                goodsSnapshot.setExamItems((List) examItems);
                goodsSnapshot.setMd5Hash(md5Hash);

                snapshotId = goodsSnapshotDao.insert(goodsSnapshot);
                log.info("商品快照创建成功,快照ID: {},套餐: {}", snapshotId, packageName);
            } else {
                log.debug("商品快照已存在,快照ID: {},套餐: {}", snapshotId, packageName);
            }
        } catch (Exception e) {
            log.error("创建商品快照失败,套餐ID: {},套餐名称: {}", goodsId, packageName, e);
            throw new HisException("创建商品快照失败,请稍后重试");
        }

        // 保存订单记录
        TradeOrderEntity tradeOrder = new TradeOrderEntity();
        tradeOrder.setOutTradeNo(outTradeNo);
        tradeOrder.setCustomerId(customerId);
        tradeOrder.setGoodsId(goodsId);
        tradeOrder.setGoodsTitle(packageName);
        tradeOrder.setGoodsPrice(new BigDecimal(currentPrice));
        tradeOrder.setGoodsImage(coverImage);
        tradeOrder.setGoodsDescription(description);
        tradeOrder.setQuantity(buyCount);
        tradeOrder.setTotalAmount(totalAmount);
        tradeOrder.setSnapshotId(snapshotId);
        int rows = tradeOrderMapper.insert(tradeOrder);
        if (rows != 1) {
            log.error("创建订单失败,交易流水号:{},用户ID:{}", tradeOrder.getOutTradeNo(), customerId);
            throw new HisException("创建订单失败,请稍后重试");
        }
        log.info("订单保存成功,交易流水号:{},用户:{},金额:{}", tradeOrder.getOutTradeNo(), customerId, totalAmount);

        // 4. 调支付网关创建支付单，拿到二维码链接
        String codeUrl;
        try {
            PrepayResult payResponse = payGateway.prepay(outTradeNo, totalAmountInFen, "购买体检套餐");
            codeUrl = payResponse.getCodeUrl();
            log.info("支付订单创建成功, 流水号={},金额={}分, 二维码链接={}", outTradeNo, totalAmountInFen, codeUrl);
        } catch (Exception e) {
            log.error("创建支付单失败, 流水号={},金额={}分", outTradeNo, totalAmountInFen, e);
            throw new HisException("创建支付单失败,请稍后重试");
        }

        // 5. 缓存二维码链接；商品销量已挪到支付成功回调里累加（PayOrderServiceImpl.handleNotify）
        // TTL 取 pay.pay-timeout-seconds，不能写死：该 key 过期后由 RedisKeyExpirationListener 关单，
        // 写死后改了配置就会出现「key 过期时机」与「支付有效期」对不上（提前关单或延后关单）
        String key = RedisKeyConstant.codeUrlKey(customerId, outTradeNo);
        stringRedisTemplate.opsForValue().set(key, codeUrl, payProperties.getPayTimeoutSeconds(), TimeUnit.SECONDS);
        log.debug("二维码链接已缓存: {}", key);

        // 6. 付款二维码图片转换成base64字符串返回给前端
        String qrCodeBase64 = null;
        try {
            QrConfig qrConfig = new QrConfig(230, 230);
            qrConfig.setMargin(2);
            qrCodeBase64 = QrCodeUtil.generateAsBase64(codeUrl,qrConfig,"jpg");
            log.info("二维码生成成功,流水号: {}", outTradeNo);
        } catch (Exception e) {
            log.error("生成二维码失败,流水号: {}", outTradeNo, e);
            throw new HisException("生成二维码失败,请稍后重试");
        }
        Map<String, Object> result = new HashMap<>();
        result.put("outTradeNo", outTradeNo);
        result.put("orderId", tradeOrder.getOrderId());
        result.put("totalAmount", totalAmount);
        result.put("amountFen", totalAmountInFen);
        result.put("qrCodeBase64", qrCodeBase64);
        log.info("订单创建成功,交易流水号: {},用户: {}, 金额: {}", outTradeNo, customerId, totalAmount);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean getPaymentResult(String outTradeNo) {
        return resolvePayState(outTradeNo).paid;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> queryPaymentResult(int customerId, String outTradeNo) {
        TradeOrderEntity order = tradeOrderMapper.selectByOutTradeNo(outTradeNo);
        if (order == null) {
            throw new HisException("订单不存在：" + outTradeNo, 404);
        }
        if (!Objects.equals(order.getCustomerId(), customerId)) {
            // 只能查自己的订单，否则按订单号就能窥探别人的支付信息
            throw new HisException("无权查看该订单", 403);
        }

        PayState state = resolvePayState(outTradeNo);

        Map<String, Object> result = new HashMap<>();
        result.put("outTradeNo", outTradeNo);
        result.put("paid", state.paid);
        result.put("orderStatus", state.orderStatus);
        result.put("orderStatusDesc", TradeOrderStatusEnum.descOf(state.orderStatus));
        result.put("transactionId", state.transactionId);
        result.put("totalAmount", order.getTotalAmount());
        result.put("payMode", payGateway.mode());
        return result;
    }

    @Override
    public PageResult<Map<String, Object>> queryPage(OrderPageQueryForm form) {
        Integer pageNo = form.getPageNo();
        Integer pageSize = form.getPageSize();
        Integer startIndex = (pageNo - 1) * pageSize;
        Integer customerId = StpCustomerUtil.getLoginIdAsInt();
        Map<String,Object> param = BeanUtil.beanToMap(form);
        param.put("customerId", customerId);
        param.put("startIndex", startIndex);
        // 总数与列表必须用同一组筛选条件（orderStatus/keyword），否则筛选后 total 对不上
        long total = tradeOrderMapper.selectCountByCustomerId(param);
        param.put("total", total);
        List<Map<String,Object>> records = new ArrayList<>();
        if (total > 0) {
            records = tradeOrderMapper.selectPageList(param);
        }
        return PageResult.of(total, records);
    }

    @Override
    public Map<String, Object> prepayUnpaidOrder(Integer customerId, String outTradeNo) {

        if (StrUtil.isBlank(outTradeNo)) {
            throw new HisException("订单号不能为空", 400);
        }
        TradeOrderEntity order = tradeOrderMapper.selectByOutTradeNo(outTradeNo);
        if (order == null) {
            throw new HisException("订单不存在：" + outTradeNo, 404);
        }
        if (!Objects.equals(order.getCustomerId(), customerId)) {
            throw new HisException("无权操作该订单", 403);
        }
        if (!TradeOrderStatusEnum.UNPAID.getCode().equals(order.getOrderStatus())) {
            throw new HisException("订单当前状态为「" + TradeOrderStatusEnum.descOf(order.getOrderStatus())
                    + "」，不能发起支付", 400);
        }

        // 支付有效期（默认 20 分钟）：定时关单任务可能有延迟，这里兜底关单并提示重新下单
        long remainingSeconds = remainingPaySeconds(order);
        if (remainingSeconds <= 0) {
            int rows = tradeOrderMapper.closeOrderByOutTradeNo(outTradeNo);
            log.info("重新支付时发现订单已超时,订单号: {},关单行数: {}", outTradeNo, rows);
            throw new HisException("订单已超时关闭，请重新下单", 400);
        }

        int amountFen = NumberUtil.round(NumberUtil.mul(order.getTotalAmount(), BigDecimal.valueOf(100)), 0).intValue();
        if (amountFen <= 0) {
            throw new HisException("订单金额异常，无法支付", 400);
        }

        // 复用同一个商户订单号重新下单：未支付状态下微信允许刷新二维码；
        // mock 模式会覆盖 Redis 里的旧会话，旧二维码立即失效
        PrepayResult prepayResult;
        try {
            prepayResult = payGateway.prepay(outTradeNo, amountFen,
                    order.getGoodsTitle() + " x" + order.getQuantity());
        } catch (Exception e) {
            log.error("重新发起支付失败,订单号: {}", outTradeNo, e);
            throw new HisException("发起支付失败，请稍后重试", 500);
        }

        String codeUrl = prepayResult.getCodeUrl();
        // 与 createPayment 一致：缓存二维码链接，主动查单补单成功后删除
        stringRedisTemplate.opsForValue().set(RedisKeyConstant.codeUrlKey(customerId, outTradeNo), codeUrl,
                Math.max(remainingSeconds, 60), TimeUnit.SECONDS);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("outTradeNo", outTradeNo);
        result.put("orderId", order.getOrderId());
        result.put("goodsTitle", order.getGoodsTitle());
        result.put("quantity", order.getQuantity());
        result.put("totalAmount", order.getTotalAmount());
        result.put("amountFen", amountFen);
        result.put("codeUrl", codeUrl);
        result.put("qrCodeBase64", generatePayQrCodeBase64(codeUrl));
        result.put("payMode", payGateway.mode());
        result.put("expireSeconds", remainingSeconds);
        log.info("未付款订单重新发起支付,订单号: {},金额: {}分,剩余有效期: {}秒", outTradeNo, amountFen, remainingSeconds);
        return result;
    }

    @Override
    public void closeOrder(Integer customerId, Integer orderId) {

        TradeOrderEntity order = tradeOrderMapper.selectByOrderId(orderId);
        if (order == null) {
            throw new HisException("订单不存在：" + orderId, 404);
        }
        if (!Objects.equals(order.getCustomerId(), customerId)) {
            throw new HisException("无权操作该订单", 403);
        }
        if (!TradeOrderStatusEnum.UNPAID.getCode().equals(order.getOrderStatus())) {
            throw new HisException("只有未支付的订单才能取消，当前状态："
                    + TradeOrderStatusEnum.descOf(order.getOrderStatus()), 400);
        }

        // 先关闭支付渠道的订单：真实微信里不关单，用户仍可能拿着旧二维码付款
        try {
            payGateway.close(order.getOutTradeNo());
        } catch (Exception e) {
            log.warn("关闭支付渠道订单失败,订单号: {},原因: {}", order.getOutTradeNo(), e.getMessage());
            // 关单失败可能是「已经支付」：再查一次，避免把已付款订单改成已关闭
            PayQueryResult queryResult = payGateway.query(order.getOutTradeNo());
            if (queryResult != null && queryResult.isSuccess()) {
                tradeOrderMapper.updateStatusAndTransactionId(order.getOutTradeNo(),
                        queryResult.getTransactionId(), TradeOrderStatusEnum.PAID.getCode());
                throw new HisException("订单已支付，无法关闭", 409);
            }
        }

        // SQL 守卫 order_status = 1：与支付回调并发时只有一方生效
        int rows = tradeOrderMapper.closeOrderByOutTradeNo(order.getOutTradeNo());
        if (rows != 1) {
            throw new HisException("订单状态已变化，请刷新后重试", 409);
        }
        log.info("客户主动关闭订单成功,订单ID: {},订单号: {}", orderId, order.getOutTradeNo());
    }

    /**
     * 未付款订单剩余支付有效期（秒）；已超时返回负数。
     */
    private long remainingPaySeconds(TradeOrderEntity order) {
        if (StrUtil.isBlank(order.getCreateTime())) {
            return payProperties.getPayTimeoutSeconds();
        }
        long elapsedSeconds = (System.currentTimeMillis() - DateUtil.parse(order.getCreateTime()).getTime()) / 1000;
        return payProperties.getPayTimeoutSeconds() - elapsedSeconds;
    }

    /**
     * 支付二维码转 base64（与 createPayment 保持同尺寸、同格式）。
     */
    private String generatePayQrCodeBase64(String codeUrl) {
        try {
            QrConfig qrConfig = new QrConfig(230, 230);
            qrConfig.setMargin(2);
            return QrCodeUtil.generateAsBase64(codeUrl, qrConfig, "jpg");
        } catch (Exception e) {
            log.error("生成支付二维码失败,链接: {}", codeUrl, e);
            throw new HisException("生成支付二维码失败，请稍后重试", 500);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refund(Integer customerId, Integer orderId) {

        TradeOrderEntity order = tradeOrderMapper.selectByOrderId(orderId);
        if (order == null) {
            throw new HisException("订单不存在：" + orderId, 404);
        }
        if (!Objects.equals(order.getCustomerId(), customerId)) {
            throw new HisException("无权操作该订单", 403);
        }
        if (!TradeOrderStatusEnum.PAID.getCode().equals(order.getOrderStatus())) {
            throw new HisException("只有已付款的订单才支持退款，当前状态："
                    + TradeOrderStatusEnum.descOf(order.getOrderStatus()), 400);
        }
        int appointCount = tradeOrderMapper.countAppointmentsByOrderId(orderId);
        if (appointCount > 0) {
            throw new HisException("该订单已预约 " + appointCount + " 次体检，不能退款", 400);
        }
        if (StrUtil.isNotBlank(order.getOutRefundNo())) {
            throw new HisException("退款已发起，请勿重复操作", 400);
        }
        if (StrUtil.isBlank(order.getTransactionId())) {
            throw new HisException("支付单号缺失，无法退款", 400);
        }

        int totalFen = RefundRequest.toFen(order.getTotalAmount());
        if (totalFen <= 0) {
            throw new HisException("订单金额异常，无法退款", 400);
        }

        String outRefundNo = generateOutRefundNo();
        // 先把退款单号占住（SQL 守卫 order_status=3 and out_refund_no is null）：
        // 并发点两次退款时只有一次能写成功，另一次直接 409，不会向支付渠道重复发起
        int rows = tradeOrderMapper.updateOutRefundNoByOrderId(orderId, outRefundNo);
        if (rows != 1) {
            throw new HisException("退款申请已被处理，请勿重复操作", 409);
        }

        RefundRequest request = new RefundRequest();
        request.setOutTradeNo(order.getOutTradeNo());
        request.setOutRefundNo(outRefundNo);
        request.setRefundFen(totalFen);
        request.setTotalFen(totalFen);
        request.setReason("用户申请退款");

        RefundResult result;
        try {
            result = payGateway.refund(request);
        } catch (Exception e) {
            log.error("发起退款失败,订单ID: {},退款单号: {}", orderId, outRefundNo, e);
            // 事务回滚会撤销上面登记的退款单号，用户可以重试
            throw new HisException("发起退款失败，请稍后重试", 500);
        }

        if (result != null && result.isSuccess()) {
            tradeOrderMapper.updateStatusToRefunded(order.getOutTradeNo());
            log.info("退款成功,订单ID: {},退款单号: {},微信退款单号: {}", orderId, outRefundNo, result.getRefundId());
        } else {
            log.info("退款已受理但未同步成功,订单ID: {},退款单号: {},状态: {}，等待退款回调确认", orderId, outRefundNo,
                    result == null ? null : result.getRefundStatus());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> handleRefundNotify(String body, Map<String, String> headers) {
        RefundNotification notification;
        try {
            notification = payGateway.parseRefundNotify(body, headers);
        } catch (Exception e) {
            log.warn("【退款】回调验签/解密失败：{}", e.getMessage());
            throw new HisException("退款回调验签失败：" + e.getMessage(), 401);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("outTradeNo", notification.getOutTradeNo());
        result.put("outRefundNo", notification.getOutRefundNo());
        result.put("refundStatus", notification.getRefundStatus());

        TradeOrderEntity order = tradeOrderMapper.selectByOutTradeNo(notification.getOutTradeNo());
        if (order == null) {
            throw new HisException("订单不存在：" + notification.getOutTradeNo(), 404);
        }
        if (!Objects.equals(order.getOutRefundNo(), notification.getOutRefundNo())) {
            throw new HisException("退款单号与订单不匹配：订单=" + order.getOutRefundNo()
                    + "，回调=" + notification.getOutRefundNo(), 400);
        }
        if (!"SUCCESS".equalsIgnoreCase(notification.getRefundStatus())) {
            log.warn("【退款】收到非成功状态的退款回调：outTradeNo={}，refundStatus={}",
                    notification.getOutTradeNo(), notification.getRefundStatus());
            result.put("processed", false);
            result.put("reason", "非退款成功状态，已忽略");
            result.put("orderStatus", order.getOrderStatus());
            return result;
        }

        // 幂等：SQL 带 order_status = 3 守卫。重复回调或 mock 同步退款已改过状态时 rows = 0
        int rows = tradeOrderMapper.updateStatusToRefunded(notification.getOutTradeNo());
        if (rows == 0) {
            log.info("【退款】订单当前不是「已付款」，未改状态（可能已退款）：outTradeNo={}",
                    notification.getOutTradeNo());
            result.put("processed", false);
            result.put("reason", "订单已退款，重复回调已忽略");
        } else {
            log.info("【退款】订单退款成功：outTradeNo={}，outRefundNo={}，refundId={}",
                    notification.getOutTradeNo(), notification.getOutRefundNo(), notification.getRefundId());
            result.put("processed", true);
        }
        TradeOrderEntity latest = tradeOrderMapper.selectByOutTradeNo(notification.getOutTradeNo());
        result.put("orderStatus", latest == null ? null : latest.getOrderStatus());
        return result;
    }

    @Override
    public void checkOrderOwnerShip(Integer orderId, int customerId) {
        TradeOrderEntity order = tradeOrderMapper.selectByOrderId(orderId);
        if (order == null) {
            throw new HisException("订单不存在", 400);
        }
        if (!Objects.equals(order.getCustomerId(), customerId)) {
            throw new HisException("无权操作该订单", 400);
        }
    }

    /**
     * 生成商户退款单号：RF + 32 位 UUID（共 34 位，满足微信 ≤64 位的要求）。
     */
    private String generateOutRefundNo() {
        return "RF" + IdUtil.simpleUUID().toUpperCase();
    }

    /**
     * 解析订单支付状态：先看库，未付款再主动向支付渠道查单，查到已支付就补单。
     *
     * <p>注意：补单之后<b>不再回查一次库</b>。项目走 ShardingSphere-Proxy 读写分离，
     * 写操作落主库、紧接着的查询可能被路由到从库，会读到还没复制过去的旧值
     * （实测第一次响应里 {@code paid=true} 但 {@code orderStatus} 仍是 1）。所以直接用
     * 「这次更新成了什么」来组装返回值。</p>
     */
    private PayState resolvePayState(String outTradeNo) {
        log.info("查询支付结果,商户订单号: {}", outTradeNo);

        TradeOrderEntity order = tradeOrderMapper.selectByOutTradeNo(outTradeNo);
        if (order == null) {
            log.warn("订单不存在,商户订单号: {}", outTradeNo);
            return new PayState(false, null, null);
        }

        // 已支付：直接返回（幂等，重复轮询不会重复改单）
        if (TradeOrderStatusEnum.PAID.getCode().equals(order.getOrderStatus())) {
            log.info("订单已支付,商户订单号: {}", outTradeNo);
            return new PayState(true, TradeOrderStatusEnum.PAID.getCode(), order.getTransactionId());
        }

        // 回调可能丢失或延迟：主动向支付渠道查单兜底
        PayQueryResult queryResult = payGateway.query(outTradeNo);
        if (queryResult == null || !queryResult.isSuccess()) {
            log.info("订单尚未支付,商户订单号: {},渠道状态: {}", outTradeNo,
                    queryResult == null ? "UNKNOWN" : queryResult.getTradeState());
            return new PayState(false, order.getOrderStatus(), order.getTransactionId());
        }

        // 更新 SQL 带 order_status = 1 守卫：与「回调并发」时只会有一方生效
        int rows = tradeOrderMapper.updateStatusAndTransactionId(outTradeNo, queryResult.getTransactionId(),
                TradeOrderStatusEnum.PAID.getCode());
        if (rows != 1) {
            // 两种可能：回调刚好先把它改成已付款，或订单已被定时任务关单（这种情况渠道却收了钱，需要对账退款）
            log.warn("主动查单更新未生效(可能回调已先处理或订单已关单),商户订单号: {},更新前行状态: {}",
                    outTradeNo, order.getOrderStatus());
        } else {
            // 删除支付二维码缓存（createPayment 里写入的 codeUrl_<customerId>_<outTradeNo>）
            stringRedisTemplate.delete(RedisKeyConstant.codeUrlKey(order.getCustomerId(), outTradeNo));
            log.info("主动查单补单成功,商户订单号: {},微信交易号: {}", outTradeNo, queryResult.getTransactionId());
        }
        return new PayState(true, TradeOrderStatusEnum.PAID.getCode(), queryResult.getTransactionId());
    }

    /** 支付状态快照（补单后不再读库，避开读写分离的复制延迟） */
    private record PayState(boolean paid, Integer orderStatus, String transactionId) {
    }

}