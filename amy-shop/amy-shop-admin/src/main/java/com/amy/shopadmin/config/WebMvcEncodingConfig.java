package com.amy.shopadmin.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.AbstractJacksonHttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.AbstractJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 统一 JSON 响应字符集为 UTF-8，使 Content-Type 带 {@code charset=UTF-8}。
 *
 * <p>Spring 默认对 JSON 只输出 {@code application/json}（不带 charset），
 * 微信开发者工具 Network 预览、部分 uni.uploadFile 实现按非 UTF-8 解码，
 * 会把 {@code "操作成功"} 这类中文显示成乱码。故为所有 Jackson 转换器显式设置默认字符集。</p>
 *
 * @author amy
 */
@Configuration
public class WebMvcEncodingConfig implements WebMvcConfigurer {

    @Override
    @SuppressWarnings("rawtypes")
    public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        for (HttpMessageConverter<?> converter : converters) {
            if (converter instanceof AbstractJacksonHttpMessageConverter jackson) {
                jackson.setDefaultCharset(StandardCharsets.UTF_8);
            } else if (converter instanceof AbstractJackson2HttpMessageConverter jackson2) {
                jackson2.setDefaultCharset(StandardCharsets.UTF_8);
            }
        }
    }
}
