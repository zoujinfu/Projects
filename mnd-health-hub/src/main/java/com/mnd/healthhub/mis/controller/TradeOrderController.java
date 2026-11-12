package com.mnd.healthhub.mis.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.R;
import com.mnd.healthhub.mis.controller.form.OrderPageQueryForm;
import com.mnd.healthhub.mis.controller.form.ProcessOfflineRefundForm;
import com.mnd.healthhub.mis.controller.form.SyncPaymentResultForm;
import com.mnd.healthhub.mis.service.TradeOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * TradeOrder Controller
 */

@RestController("misOrderController")
@RequestMapping("/mis/order")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "订单管理")
public class TradeOrderController {

    private final TradeOrderService tradeOrderService;

    @GetMapping("/list")
    @SaCheckPermission(value = {"ROOT","ORDER:SELECT"},mode = SaMode.OR)
    @Operation(summary = "查询订单列表", description = "支持手机号,套餐编号,关键词,订单状态,日期范围等多条件查询")
    public R list(@ParameterObject @Valid OrderPageQueryForm form) {
        PageResult<Map<String,Object>> pageResult = tradeOrderService.queryPage(form);
        return R.ok().put("pageResult",pageResult);
    }

    @PostMapping("/sync-results")
    @SaCheckPermission(value = {"ROOT","ORDER:UPDATE"},mode = SaMode.OR)
    @Operation(summary = "同步订单结果", description = "根据订单ID同步订单结果")
    public R syncPaymentResults(@Valid @RequestBody SyncPaymentResultForm form) {
        String[] outTradeNos = form.getOutTradeNos();
        int rows = tradeOrderService.syncPaymentResults(outTradeNos);
        return R.ok().put("rows",rows);
    }

    @DeleteMapping("/{id}")
    @SaCheckPermission(value = {"ROOT"}, mode = SaMode.OR)
    @Operation(summary = "删除订单", description = "根据订单ID删除订单")
    public R delete(@PathVariable Long id) {
        log.info("删除订单ID: {}", id);
        tradeOrderService.deleteByOrderId(id);
        return R.ok("订单删除成功");
    }

    @PostMapping("/refund/offline")
    @SaCheckPermission(value = {"ROOT","ORDER:UPDATE"}, mode = SaMode.OR)
    @Operation(summary = "线下退款", description = "根据订单ID线下退款")
    public R refundOffline(@Valid @RequestBody ProcessOfflineRefundForm form) {
        log.info("线下退款订单号: {}", form.getOutTradeNo());
        tradeOrderService.refundOffline(form.getOutTradeNo());
        return R.ok("订单退款成功");
    }


}