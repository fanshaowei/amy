package com.amy.shopadmin.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 商城静态资源映射：uniapp staticResource() 生成的 /static/mini/** 地址
 * 对应 classpath:/static/mini/**（资源来自原版 public/static/mini）。
 */
@Configuration
public class ShopStaticResourceConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/static/mini/**")
                .addResourceLocations("classpath:/static/mini/");
    }
}
