package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.common.redis.service.RedisService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 会员端 CSRF Token：对齐 PHP api/common/csrf/create。
 * uniapp 登录页 onLoad 调用，登录时放进 X-CSRF-Token 请求头。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/common/csrf")
public class ApiCsrfController {

    private final RedisService redisService;

    @GetMapping("/create")
    public R<String> create() {
        String token = md5Hex(System.currentTimeMillis() + UUID.randomUUID().toString());
        redisService.setCacheObject(ShopCsrfKeys.KEY_PREFIX + token, 1, 600L, TimeUnit.SECONDS);
        return R.ok(token);
    }

    private static String md5Hex(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** CSRF 缓存 key 前缀，供登录接口校验复用 */
    public static final class ShopCsrfKeys {
        public static final String KEY_PREFIX = "shop:csrf:";
        private ShopCsrfKeys() {}
    }
}
