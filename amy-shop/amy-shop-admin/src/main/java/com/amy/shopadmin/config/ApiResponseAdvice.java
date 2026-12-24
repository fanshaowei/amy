package com.amy.shopadmin.config;

import com.amy.common.core.domain.R;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 会员端（/api/**）响应协议适配：统一为 Uniapp 期望的响应结构。
 *
 * <p>会员端协议输出 {@code {code, message, data}}：成功 code=0，
 * 一般失败 code=1001，未登录 code=401；且 data 递归做 camelCase（下划线转小驼峰）。
 * 当前 Java 的 {@link R} 输出 {@code {code:200, msg:null, data:...}}，Uniapp 的
 * {@code request.ts} 以 {@code code === 0} 判成功，导致所有会员端请求被误判为失败。</p>
 *
 * <p>本 Advice 仅作用于 {@code controller.api} 包下的会员端接口，后台 {@code /shop/**}
 * 不受影响（后台前端仍按 code=200 判断）。</p>
 */
@RestControllerAdvice
public class ApiResponseAdvice implements ResponseBodyAdvice<Object> {

    private static final String API_CONTROLLER_PACKAGE = "com.amy.shopadmin.controller.api";

    @Override
    public boolean supports(MethodParameter returnType, Class converterType) {
        return returnType.getDeclaringClass().getName().startsWith(API_CONTROLLER_PACKAGE);
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
                                  Class selectedConverterType, ServerHttpRequest request,
                                  ServerHttpResponse response) {
        if (!(body instanceof R<?> r)) return body;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("code", toPhpCode(r.getCode()));
        out.put("message", r.getMsg());
        out.put("data", camelize(r.getData()));
        return out;
    }

    /** PHP 成功 0 / 未登录 401 / 行为验证 1002 / 公众号未授权 5002 / 其它失败 1001 */
    private int toPhpCode(int code) {
        if (code == 200) return 0;
        if (code == 401) return 401;
        if (code == 1002) return 1002;
        if (code == 5002) return 5002;
        return 1001;
    }

    /** 递归将 Map 的下划线 key 转为小驼峰（与 PHP camelCase 一致），List/Set 逐项处理 */
    private Object camelize(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            map.forEach((k, v) -> out.put(toCamel(String.valueOf(k)), camelize(v)));
            return out;
        }
        if (value instanceof List<?> list) {
            return list.stream().map(this::camelize).toList();
        }
        if (value instanceof Set<?> set) {
            return set.stream().map(this::camelize).toList();
        }
        return value;
    }

    private String toCamel(String key) {
        if (key == null || key.indexOf('_') < 0) return key;
        StringBuilder sb = new StringBuilder(key.length());
        boolean upper = false;
        for (char c : key.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else {
                sb.append(upper ? Character.toUpperCase(c) : c);
                upper = false;
            }
        }
        return sb.toString();
    }
}
