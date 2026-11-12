package com.mnd.healthhub.mis.controller;

import com.mnd.healthhub.mis.service.SysDeptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mnd.healthhub.common.R;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Map;


@RestController
@RequestMapping("/mis/dept")
@Tag(name = "部门管理")
@RequiredArgsConstructor
public class SysDeptController {
    
    private final SysDeptService sysDeptService;

    @GetMapping
    @Operation(summary = "获取所有部门")
    public R list() {
        List<Map<String, Object>> deptList = sysDeptService.listAll();
        return R.ok().put("deptList", deptList);
    }
        
}
