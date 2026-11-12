package com.mnd.healthhub.mis.controller;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mnd.healthhub.common.R;
import com.mnd.healthhub.mis.service.SysRoleService;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Map;


@RestController
@RequiredArgsConstructor
@RequestMapping("/mis/role")
@Tag(name = "角色管理")
public class SysRoleController {

    private final SysRoleService sysRoleService;
    
    @Operation(summary = "查询所有角色", operationId = "RoleList")
    @GetMapping
    public R list () {
        List<Map<String, Object>> roleList = sysRoleService.listAll();
        return R.ok().put("roleList", roleList);
    }

}
