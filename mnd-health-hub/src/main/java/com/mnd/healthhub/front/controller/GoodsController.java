package com.mnd.healthhub.front.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.R;
import com.mnd.healthhub.common.constant.RedisKeyConstant;
import com.mnd.healthhub.config.satoken.StpCustomerUtil;
import com.mnd.healthhub.front.controller.form.GetTop4ByCategoryIdsForm;
import com.mnd.healthhub.front.controller.form.PageQueryGoodsForm;
import com.mnd.healthhub.front.service.GoodsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController("frontGoodsController")
@Slf4j
@RequiredArgsConstructor
@RequestMapping("/front/goods")
@Tag(name = "商品管理")
@Validated
public class GoodsController {
    private final GoodsService goodsService;

    @GetMapping("/{id}")
    @Operation(summary = "根据ID查询商品", description = "根据商品ID获取商品详细信息")
    @Cacheable(cacheNames = RedisKeyConstant.CACHE_GOODS, key = "#id")
    public R getById(
            @Parameter(description = "商品id", required = true, example = "1")
            @NotNull(message = "id不能为空")
            @Min(value = 1, message = "id不能小于1")
            @PathVariable
            Integer id) {
        Map<String, Object> goods = goodsService.getById(id);
        return R.ok().put("goods", goods);
    }

    @PostMapping("/top4")
    @Operation(summary = "查询热门商品", description = "查询热门商品列表")
    public R getTop4(@RequestBody @Valid GetTop4ByCategoryIdsForm form) {

        Map<Integer, List<Map<String,Object>>> top4 = goodsService.getTop4ByCategoryIds(form.getCategoryIds());
        return R.ok().put("top4", top4);
    }


    @GetMapping("/list")
    @Operation(summary = "查询商品列表", description = "分页查询商品列表，支持关键字、套餐类型、性别、价格区间与排序")
    public R list(@Valid @ParameterObject PageQueryGoodsForm form) {
        PageResult<Map<String, Object>> pageResult = goodsService.queryPage(form);
        return R.ok().put("pageResult", pageResult);
    }

    @GetMapping("/mis/snapshot")
    @SaCheckLogin
    @Operation(summary = "mis端查询商品快照", description = "根据快照id查询商品快照信息,mis端无客户端限制")
    public R getBySnapshotIdForMis(@ParameterObject @Valid GetGoodsSnapshotForm form) {
        Map<String, Object> map = goodsService.getBySnapshotId(form.getSnapshotId(),null);
        return R.ok().put("result", map);
    }

    @GetMapping("/snapshot")
    @SaCheckLogin(type = StpCustomerUtil.TYPE)
    @Operation(summary = "业务端查询商品快照", description = "根据快照id查询商品快照信息,仅允许查看自己下过单的商品快照")
    public R getBySnapshotIdForFront(@ParameterObject @Valid GetGoodsSnapshotForm form) {
        // 业务端必须带上当前登录客户 id 做归属校验，否则拿到别人的快照 id 就能越权预览
        int customerId = StpCustomerUtil.getLoginIdAsInt();
        Map<String, Object> map = goodsService.getBySnapshotId(form.getSnapshotId(), customerId);
        return R.ok().put("result", map);
    }
}
