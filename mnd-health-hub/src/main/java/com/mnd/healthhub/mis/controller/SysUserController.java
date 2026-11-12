package com.mnd.healthhub.mis.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ArrayUtil;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.R;
import com.mnd.healthhub.mis.controller.form.*;
import com.mnd.healthhub.mis.service.SysUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController("misUserController")
@RequiredArgsConstructor
@Slf4j
@RequestMapping("/mis/user")
@Tag(name = "用户管理", description = "用户管理相关接口")
public class SysUserController {

    private final SysUserService sysUserService;

    @PostMapping("/login")
    @Operation(summary = "用户登录", description = "用户名密码登录,放回token和权限列表")
    public R login(@RequestBody @Valid LoginForm form) {

        log.info("登录请求参数:{}", form);
        // Query user ID based on username and password
        Integer userId = sysUserService.login(form.getUsername(), form.getPassword());

        if (userId == null) {
            return R.error("用户名或密码错误");
        }
        // sa-token create token
        StpUtil.login(userId, "WEB");
        //get token
        String token = StpUtil.getTokenValue();
        //get permission list
        List<String> permissions = StpUtil.getPermissionList();

        return R.ok().put("token", token).put("permissions", permissions);
    }

    @PostMapping("/logout")
    @Operation(summary = "用户退出登录", description = "退出登录,清除token和权限列表")
    @SaCheckLogin
    public R logout() {
        // get current user ID from token
        Integer userId = StpUtil.getLoginIdAsInt();
        // only logout current user (The other end is still logged in)
        StpUtil.logout(userId, "WEB");
        return R.ok("退出登录成功");
    }

    @PutMapping("/password")
    @Operation(summary = "修改密码")
    @SaCheckLogin
    public R updatePassword(@RequestBody @Valid UpdatePasswordForm form) {
        log.info("修改密码请求参数:{}", form);
        // get userID
        Integer userId = StpUtil.getLoginIdAsInt();
        sysUserService.updatePassword(userId, form.getOldPassword(), form.getNewPassword());
        // logout current user
        StpUtil.logout(userId, "WEB");
        return R.ok("修改密码成功");
    }

    @GetMapping("list")
    @Operation(summary = "分页查询", description = "根据分页参数查询用户列表")
    @SaCheckPermission(value = {"ROOT", "USER:SELECT"}, mode = SaMode.OR)
    public R list(@Valid @ParameterObject UserPageQueryForm form) {
        int pageNo = form.getPageNo();
        int pageSize = form.getPageSize();
        int startIndex = (pageNo - 1) * pageSize;
        Map<String, Object> params = BeanUtil.beanToMap(form);
        params.put("startIndex", startIndex);
        PageResult<Map<String, Object>> pageResult = sysUserService.queryPage(params);
        return R.ok().put("pageResult", pageResult);
    }

    @PostMapping
    @Operation(summary = "新增用户")
    @SaCheckPermission(value = {"ROOT", "USER:INSERT"}, mode = SaMode.OR)
    public R save(@Valid @RequestBody SysUserForm form) {
        log.info("新增用户请求参数:{}", form);
        sysUserService.save(form);
        return R.ok("新增用户成功");
    }

    @GetMapping("/{userId}")
    @Operation(summary = "根据ID查询用户")
    @SaCheckPermission(value = {"ROOT", "USER:SELECT"}, mode = SaMode.OR)
    public R getUserById(@PathVariable
                         @Parameter(description = "用户ID", required = true, example = "1")
                         @NotNull(message = "用户ID不能为空")
                         @Min(value = 1, message = "用户ID必须大于等于1") Integer userId) {
        Map<String, Object> user = sysUserService.getUserById(userId);
        return R.ok().put("user", user);
    }

    @PutMapping
    @Operation(summary = "修改用户信息")
    @SaCheckPermission(value = {"ROOT", "USER:UPDATE"}, mode = SaMode.OR)
    public R update(@Valid @RequestBody UpdateUserForm form) {
        log.info("修改用户信息请求参数:{}", form);
        sysUserService.update(form);
        StpUtil.logout(form.getUserId(), "WEB");
        return R.ok("修改用户信息成功");
    }

    @DeleteMapping("/batch")
    @Operation(summary = "批量删除用户")
    @SaCheckPermission(value = {"ROOT", "USER:DELETE"}, mode = SaMode.OR)
    public R deleteBatch(@RequestBody @Valid RemoveUserByIdsForm form) {

        // Check to see if the id in userIds has its own id
        Integer selfId = StpUtil.getLoginIdAsInt();
        Integer[] userIds = form.getUserIds();
        if (ArrayUtil.contains(userIds, selfId)) {
            return R.error("不能删除自己");
        }

        int rows = sysUserService.removeByIds(userIds);

        // if delete successfully, logout users
        if (rows > 0) {
            Arrays.stream(userIds).forEach(StpUtil::logout);
        }
        return R.ok("批量删除用户成功");
    }

    @PutMapping("/{userId}")
    @Operation(summary = "用户离职", description = "根据用户ID离职用户,并强制退出登录")
    @SaCheckPermission(value = {"ROOT", "USER:UPDATE"}, mode = SaMode.OR)
    public R dismiss(
            @PathVariable
            @Parameter(description = "用户ID", required = true, example = "1")
            @NotNull(message = "用户ID不能为空")
            @Min(value = 1, message = "用户ID必须大于等于1") Integer userId) {
        sysUserService.dismiss(userId);
        StpUtil.logout(userId);
        return R.ok("用户离职成功");
    }

    @GetMapping("/doctor/profile")
    @Operation(summary = "查询医生个人信息")
    @SaCheckLogin
    public R getDoctorProfile() {
        int userId = StpUtil.getLoginIdAsInt();
        Map<String,Object> result = sysUserService.getDoctorProfile(userId);
        return R.ok().put("result", result);
    }
}
