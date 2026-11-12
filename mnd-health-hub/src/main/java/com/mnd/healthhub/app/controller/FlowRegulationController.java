package com.mnd.healthhub.app.controller;


import cn.hutool.json.JSONObject;
import com.mnd.healthhub.app.service.FlowRegulationService;
import com.mnd.healthhub.common.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RequiredArgsConstructor
@RestController("appFlowRegulationController")
@RequestMapping("/app/flowRegulation")
@Slf4j
@Tag(name = "app-流量调控", description = "App端流量调控接口")
public class FlowRegulationController {

    private final FlowRegulationService flowRegulationService;
    @GetMapping("/recommendations")
    @Operation(summary = "获取推荐科室列表", description = "获取当前调流模式下的推荐科室列表")
    public R findRecommendations() {
        List<JSONObject> list = flowRegulationService.getRecommendations();
        return R.ok().put("result",list);
    }
}
