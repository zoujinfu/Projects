package com.mnd.healthhub.front.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.map.MapUtil;
import com.mnd.healthhub.common.R;
import com.mnd.healthhub.config.satoken.StpCustomerUtil;
import com.mnd.healthhub.front.controller.form.CustomerLoginForm;
import com.mnd.healthhub.front.controller.form.CustomerUpdateForm;
import com.mnd.healthhub.front.controller.form.SendSmsCodeForm;
import com.mnd.healthhub.front.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Customer 接口层
 */
@RestController
@RequestMapping("/front/customer")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "客户管理",description = "客户相关接口")
public class CustomerController {

    private final CustomerService customerService;

    @PostMapping("/sms-codes")
    @Operation(summary = "获取短信验证码")
    public R getSmsCode(@RequestBody @Valid SendSmsCodeForm form) {
        boolean success = customerService.sendSmsCode(form.getPhone());
        String msg = success ? "短信验证码发送成功" : "短信验证码发送失败";
        return R.ok().put("result", success);
    }

    @PostMapping("/login")
    @Operation(summary = "手机号登录", description = "通过手机号和短信验证码登录")
    public R login(@RequestBody @Valid CustomerLoginForm form) {

        String phone = form.getPhone();
        String code = form.getCode();

        Map<String, Object> map = customerService.login(phone, code);

        Boolean result = MapUtil.getBool(map, "result");
        String msg = MapUtil.getStr(map,"msg");

        R r = R.ok(msg).put("result", result);

        if (result) {
            int id = MapUtil.getInt(map, "id");
            StpCustomerUtil.login(id);
            String token = StpCustomerUtil.getTokenValue();
            r.put("token", token);
        }
        return r;
    }

    @GetMapping("/auth/status")
    @Operation(summary = "获取登录状态")
    public R getAuthStatus() {
        Boolean isLogin = StpCustomerUtil.isLogin();
        return R.ok().put("result", isLogin);
    }

    @DeleteMapping("/auth/session")
    @SaCheckLogin(type = StpCustomerUtil.TYPE)
    @Operation(summary = "退出登录")
    public R logout() {
        int loginId = StpCustomerUtil.getLoginIdAsInt();
        // 只注销当前 token。原先调用 logout(loginId, "PC") 踢的是 PC 设备，
        // 而登录走的是 login(id)，Sa-Token 默认设备类型为 DEF，两边对不上导致登出无效。
        StpCustomerUtil.logout();
        log.info("客户退出登录，customerId: {}", loginId);
        return R.ok();
    }

    @GetMapping("/summary")
    @Operation(summary = "获取客户摘要")
    public R getSummary() {
        Map<String,Object> result = customerService.getSummaryById();
        return R.ok().put("result", result);
    }

    @PutMapping
    @SaCheckLogin(type = StpCustomerUtil.TYPE)
    @Operation(summary = "更新客户信息")
    public R update(@RequestBody @Valid CustomerUpdateForm form) {
        int id = StpCustomerUtil.getLoginIdAsInt();
        Map<String,Object> param = BeanUtil.beanToMap(form);
        param.put("id", id);
        customerService.update(param);
        return R.ok("客户消息更新成功");
    }
}
