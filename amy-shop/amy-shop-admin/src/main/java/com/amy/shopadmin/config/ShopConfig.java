package com.amy.shopadmin.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Configuration;

/**
 * 商城业务配置（Nacos 动态刷新）
 *
 * <p>与 Amy 其它业务模块（如 SpasConfig）一致：配置前缀 shop，
 * 在 Nacos 的 {@code amy-shop-admin-dev.yml} 中维护。带 {@link RefreshScope} 支持配置热更新。
 *
 * <p>注意：登录/鉴权相关配置（token 有效期等）由若依底座提供，不在这里重复定义。
 *
 * @author amy
 */
@Data
@RefreshScope
@Configuration
@ConfigurationProperties(prefix = "shop")
public class ShopConfig {

    /** 文件资源访问域名前缀（商品图/头像等资源 key 出站拼接用，可留空走同源） */
    private String fileServerDomain;

    /** 是否开启商城业务接口 Swagger 文档（默认开启） */
    private Boolean swaggerEnabled = Boolean.TRUE;
}
