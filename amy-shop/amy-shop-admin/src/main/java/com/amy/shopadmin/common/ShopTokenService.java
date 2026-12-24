package com.amy.shopadmin.common;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * 商城会员token服务：对齐Tigshop PHP的JWT结构（HS256 + data.appId），
 * 使uniapp持有的token格式不变。与若依后台Admin-Token体系相互独立。
 */
@Service
public class ShopTokenService {

    @Value("${shop.token.secret:amy-shop-default-secret}")
    private String secret;

    @Value("${shop.token.expire-seconds:1296000}")
    private long expireSeconds; // 默认15天，与PHP一致

    /** 签发会员token，payload含 data.appId（兼容PHP的userId取值） */
    public String createToken(Integer userId) {
        Map<String, Object> data = new HashMap<>();
        data.put("appId", userId);
        Map<String, Object> claims = new HashMap<>();
        claims.put("iss", "amy-shop");
        claims.put("iat", System.currentTimeMillis() / 1000);
        claims.put("exp", System.currentTimeMillis() / 1000 + expireSeconds);
        claims.put("data", data);
        return Jwts.builder()
                .setClaims(claims)
                .signWith(SignatureAlgorithm.HS256, secret)
                .compact();
    }

    /** 解析token取会员id，无效返回null */
    public Integer getUserId(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        try {
            Claims claims = Jwts.parser().setSigningKey(secret).parseClaimsJws(token).getBody();
            Object data = claims.get("data");
            if (data instanceof Map<?, ?> map) {
                Object appId = map.get("appId");
                if (appId != null) {
                    return Integer.valueOf(appId.toString());
                }
            }
        } catch (Exception ignored) {
            // token无效/过期，返回null由调用方处理
        }
        return null;
    }

    /** 从 Authorization 头提取会员id */
    public Integer getUserIdFromHeader(String authorization) {
        if (authorization == null || authorization.isEmpty()) {
            return null;
        }
        String token = authorization.replace("Bearer ", "").trim();
        return getUserId(token);
    }
}
