package com.mnd.healthhub.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Sa-Token 注解鉴权配置。
 *
 * 注意：@SaCheckLogin、@SaCheckPermission 这类注解是由 SaInterceptor 负责解析执行的，
 * 只写注解、不注册拦截器，注解就不会生效（接口等于完全不设防）。
 * Sa-Token starter 自动装配的只有 Context / Firewall / Cors 三个 Filter，
 * 它们只负责读取 token、防御攻击，不做登录校验和权限校验。
 */
@Configuration
public class SaTokenConfigure implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 注册 Sa-Token 拦截器，开启注解式鉴权；/** 表示对所有路径生效
        // （SaInterceptor 只会校验标注了 @SaCheck* 注解的方法，未标注的接口不受影响）
        registry.addInterceptor(new SaInterceptor()).addPathPatterns("/**");
    }
}
