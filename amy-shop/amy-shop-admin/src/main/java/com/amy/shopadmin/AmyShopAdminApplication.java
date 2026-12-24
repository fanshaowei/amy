package com.amy.shopadmin;

import com.amy.common.security.annotation.EnableCustomConfig;
import com.amy.common.security.annotation.EnableRyFeignClients;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 商城管理后台启动类（Tigshop PHP 后端 Java 改造）
 *
 * <p>约定与 Amy 其它业务模块一致：
 * <ul>
 *     <li>{@link EnableCustomConfig} 引入若依公共配置（含 MyBatis-Plus 分页插件、全局异常处理、 security 等）</li>
 *     <li>{@link EnableRyFeignClients} 开启 Feign 接口扫描（amy-api-system 远程调用）</li>
 *     <li>controller/service/mapper/domain 全部扫描 com.amy.shopadmin 包</li>
 * </ul>
 * 登录/鉴权复用若依底座（Admin-Token + /auth/* + /system/user/getInfo），本模块不重复实现。
 *
 * @author amy
 */
@EnableCustomConfig
@EnableRyFeignClients
@SpringBootApplication(scanBasePackages = {"com.amy.shopadmin"})
public class AmyShopAdminApplication {

    public static void main(String[] args) {
        SpringApplication.run(AmyShopAdminApplication.class, args);
        System.out.println("(♥◠‿◠)ﾉﾞ  商城管理后台 amy-shop-admin 启动成功   ლ(´ڡ`ლ)ﾞ");
    }
}
