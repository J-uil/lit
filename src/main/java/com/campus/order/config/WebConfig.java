package com.campus.order.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * Web 配置：
 * 1）注册登录拦截器 / 管理员拦截器；
 * 2）把本地上传目录映射为 /uploads/** 的静态资源，页面才能显示学生证照片。
 */
@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final LoginInterceptor loginInterceptor;
    private final AdminInterceptor adminInterceptor;

    @Value("${campus.upload-dir:uploads}")
    private String uploadDir;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 后台所有页面必须管理员身份
        registry.addInterceptor(adminInterceptor).addPathPatterns("/admin/**");

        // 学生端需要登录才能操作的页面
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns(
                        "/my/**",
                        "/orders/new",
                        "/orders/*/accept",
                        "/orders/*/start",
                        "/orders/*/submit",
                        "/orders/*/confirm",
                        "/orders/*/cancel",
                        "/orders/*/review",
                        "/orders/*/report",
                        "/orders/*/messages",
                        "/my/support",
                        "/my/support/**",
                        "/lobby",
                        "/lobby/**",
                        "/moments",
                        "/moments/**",
                        "/chat",
                        "/chat/**",
                        "/friends/**",
                        "/u/**",
                        "/ranking",
                        "/chat/unread",
                        "/trade/**",
                        "/lostfound/*/message",
                        "/market/chat/*/send",
                        "/clubs/*/discuss/send"
                );
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = Paths.get(uploadDir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/**").addResourceLocations(location);
    }
}
