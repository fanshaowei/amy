package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.common.redis.service.RedisService;
import com.amy.shopadmin.common.ShopConfigStore;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.controller.api.ApiCsrfController.ShopCsrfKeys;
import com.amy.shopadmin.domain.entity.User;
import com.amy.shopadmin.service.IUserService;
import com.amy.shopadmin.service.ShopCaptchaService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 前台会员登录 / 注册 / 找回密码（对齐 Tigshop api/user/login、api/user/regist）。
 *
 * <p>网关 stripPrefix 后 /api/user/** 即 PHP 原始路径。uniapp 使用 camelCase 提交，
 * 兼容 snake_case；安全验证/发码校验同 PHP CaptchaService：发码必须带有效 verifyToken，
 * 密码登录同一账号连续超过 3 次后要求 verifyToken（错误码 1002 触发前端滑块弹窗）。</p>
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/user")
public class ApiAuthController {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String ACCESS_KEY = "shop:captcha:access:";
    private static final String FORGET_KEY = "shop:forget_password:";

    private final IUserService userService;
    private final ShopTokenService tokenService;
    private final ShopCaptchaService captchaService;
    private final ShopConfigStore configStore;
    private final RedisService redisService;

    /** 会员登录 /user/login/signin */
    @PostMapping("/login/signin")
    public R<Map<String, Object>> signin(@RequestBody(required = false) Map<String, Object> body,
                                         @RequestHeader(value = "X-CSRF-Token", required = false) String csrfToken,
                                         HttpServletRequest request) {
        Map<String, Object> params = body == null ? Map.of() : body;
        if (csrfToken != null && !csrfToken.isEmpty()) {
            boolean valid = csrfToken.matches("^[0-9a-f]{32}$")
                    && redisService.getCacheObject(ShopCsrfKeys.KEY_PREFIX + csrfToken) != null;
            if (!valid) {
                return R.fail("页面已过期，请刷新后重试！");
            }
        }
        String loginType = firstNonBlank(param(params, "loginType", "login_type"), "password");
        User user;
        String accessTag = null;
        if ("mobile".equals(loginType)) {
            String mobile = str(params.get("mobile"));
            String code = param(params, "mobileCode", "mobile_code");
            if (isBlank(mobile)) return R.fail("手机号不能为空");
            if (isBlank(code)) return R.fail("短信验证码不能为空");
            if (!userService.checkVerifyCode(mobile, code, "login")) {
                return R.fail("短信验证码错误或已过期，请重试");
            }
            user = userService.getOne(Wrappers.<User>lambdaQuery().eq(User::getMobile, mobile));
            if (user == null) {
                // 对齐 PHP getUserByMobileCode：验证码正确但账号不存在时自动注册
                user = userService.createAccount("mobile", null, mobile, null, 0, mobile);
            }
        } else if ("email".equals(loginType)) {
            String email = str(params.get("email"));
            String code = param(params, "emailCode", "email_code");
            if (isBlank(email)) return R.fail("邮箱不能为空");
            if (isBlank(code)) return R.fail("邮箱验证码不能为空");
            if (!userService.checkVerifyCode(email, code, "register_code")) {
                return R.fail("邮箱验证码错误或已过期，请重试");
            }
            user = userService.getOne(Wrappers.<User>lambdaQuery().eq(User::getEmail, email));
            if (user == null) {
                user = userService.createAccount("email", null, null, email, 0, email);
            }
        } else {
            String username = str(params.get("username"));
            String password = str(params.get("password"));
            if (isBlank(username)) return R.fail("用户名不能为空");
            accessTag = "userSignin:" + username;
            int times = bumpAccessTimes(accessTag);
            if (times > 3) {
                String verifyToken = param(params, "verifyToken", "verify_token");
                if (isBlank(verifyToken)) return R.fail(1002, "需要行为验证！");
                if (!captchaService.verifyToken(verifyToken)) return R.fail(1002, "行为验证错误！");
            }
            if (isBlank(password)) return R.fail("用户名或密码不能为空");
            user = userService.loginByPassword(username, password);
            if (user == null) return R.fail("账号名与密码不匹配，请重新输入");
        }
        if (user == null) {
            return R.fail("账户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() != 1) {
            return R.fail("您的账号已被禁用！");
        }
        if (csrfToken != null && !csrfToken.isEmpty()) {
            redisService.deleteObject(ShopCsrfKeys.KEY_PREFIX + csrfToken);
        }
        if (accessTag != null) {
            redisService.deleteObject(ACCESS_KEY + accessTag);
        }
        userService.updateLoginInfo(user.getUserId(), request.getRemoteAddr());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", tokenService.createToken(user.getUserId()));
        return R.ok(data);
    }

    /** 会员注册 /user/regist/registAct */
    @PostMapping("/regist/registAct")
    public R<Object> regist(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> params = body == null ? Map.of() : body;
        Object regClosed = configStore.allRaw().get("shopRegClosed");
        if (regClosed != null && "1".equals(String.valueOf(regClosed))) {
            return R.fail("商城已停止注册！");
        }
        String registType = firstNonBlank(param(params, "registType", "regist_type"), "mobile");
        String password = str(params.get("password"));
        String mobile = str(params.get("mobile"));
        String email = str(params.get("email"));
        String mobileCode = param(params, "mobileCode", "mobile_code");
        String emailCode = param(params, "emailCode", "email_code");
        Integer referrer = intVal(param(params, "referrerUserId", "referrer_user_id"));
        if (isBlank(password)) {
            return R.fail("密码不能为空");
        }

        User user;
        if ("mobile".equals(registType)) {
            if (isBlank(mobile)) return R.fail("手机号不能为空");
            if (isBlank(mobileCode)) return R.fail("短信验证码不能为空");
            if (!userService.checkVerifyCode(mobile, mobileCode, "login")) {
                return R.fail("短信验证码错误或已过期，请重试");
            }
            if (userService.count(Wrappers.<User>lambdaQuery().eq(User::getMobile, mobile)) > 0) {
                return R.fail("该手机号已被注册");
            }
            user = userService.createAccount("mobile", password, mobile, null, referrer, null);
        } else if ("email".equals(registType)) {
            if (isBlank(email)) return R.fail("邮箱不能为空");
            if (isBlank(emailCode)) return R.fail("邮箱验证码不能为空");
            if (!userService.checkVerifyCode(email, emailCode, "register_code")) {
                return R.fail("邮箱验证码错误或已过期，请重试");
            }
            if (userService.count(Wrappers.<User>lambdaQuery().eq(User::getEmail, email)) > 0) {
                return R.fail("该邮箱已被注册");
            }
            user = userService.createAccount("email", password, null, email, referrer, null);
        } else {
            return R.fail("注册类型错误");
        }
        if (user == null) {
            return R.fail("注册失败");
        }
        return R.ok(tokenService.createToken(user.getUserId()));
    }

    /** 快捷登录设置 /user/login/getQuickLoginSetting */
    @GetMapping("/login/getQuickLoginSetting")
    public R<Map<String, Object>> quickLoginSetting() {
        return R.ok(Map.of("wechat_login", 0, "show_oauth", 0));
    }

    /**
     * 发送手机验证码 /user/login/sendMobileCode（对齐 PHP：先做行为验证，再按 event 缓存 6 位码）
     */
    @PostMapping("/login/sendMobileCode")
    public R<Object> sendMobileCode(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> params = body == null ? Map.of() : body;
        String mobile = str(params.get("mobile"));
        if (isBlank(mobile)) return R.fail("手机号不能为空");
        String verifyToken = param(params, "verifyToken", "verify_token");
        R<Object> captchaError = verifyCaptcha(verifyToken);
        if (captchaError != null) return captchaError;
        String event = normalizeEvent(str(params.get("event")));
        String code = userService.nextVerifyCode();
        userService.sendVerifyCode(mobile, code, event);
        return R.ok("发送成功！");
    }

    /** 发送邮箱验证码 /user/login/sendEmailCode（兼容 /user/regist/sendEmailCode） */
    @PostMapping({"/login/sendEmailCode", "/regist/sendEmailCode"})
    public R<Object> sendEmailCode(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> params = body == null ? Map.of() : body;
        String email = str(params.get("email"));
        if (isBlank(email)) return R.fail("邮箱不能为空");
        String verifyToken = param(params, "verifyToken", "verify_token");
        R<Object> captchaError = verifyCaptcha(verifyToken);
        if (captchaError != null) return captchaError;
        String code = userService.nextVerifyCode();
        userService.sendVerifyCode(email, code, "register_code");
        return R.ok("发送成功！");
    }

    /** 找回密码 - 校验手机号验证码并返回 mobile_key /user/login/checkMobile */
    @PostMapping("/login/checkMobile")
    public R<Object> checkMobile(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> params = body == null ? Map.of() : body;
        String mobile = str(params.get("mobile"));
        String code = str(params.get("code"));
        if (isBlank(mobile)) return R.fail("手机号不能为空");
        if (isBlank(code)) return R.fail("请输入验证码");
        if (!userService.checkVerifyCode(mobile, code, "forget_password")) {
            return R.fail("短信验证码错误或已过期，请重试");
        }
        User user = userService.getOne(Wrappers.<User>lambdaQuery().eq(User::getMobile, mobile));
        if (user == null) return R.fail("该手机号未注册账号");
        String key = md5Hex(mobile) + "_" + user.getUserId();
        cacheForgetKey(key, "mobile", mobile, user.getUserId());
        return R.ok(key);
    }

    /** 找回密码 - 校验邮箱验证码并返回 mobile_key /user/login/checkEmail */
    @PostMapping("/login/checkEmail")
    public R<Object> checkEmail(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> params = body == null ? Map.of() : body;
        String email = str(params.get("email"));
        String code = str(params.get("code"));
        if (isBlank(email)) return R.fail("邮箱不能为空");
        if (isBlank(code)) return R.fail("请输入验证码");
        if (!userService.checkVerifyCode(email, code, "register_code")) {
            return R.fail("邮箱验证码错误或已过期，请重试");
        }
        User user = userService.getOne(Wrappers.<User>lambdaQuery().eq(User::getEmail, email));
        if (user == null) return R.fail("该邮箱未注册账号");
        String key = md5Hex(email) + "_" + user.getUserId();
        cacheForgetKey(key, "email", email, user.getUserId());
        return R.ok(key);
    }

    /** 找回密码 - 重置密码 /user/login/forgetPassword */
    @PostMapping("/login/forgetPassword")
    public R<Object> forgetPassword(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> params = body == null ? Map.of() : body;
        String key = param(params, "mobileKey", "mobile_key");
        String password = str(params.get("password"));
        if (isBlank(password)) return R.fail("新密码不能为空");
        if (isBlank(key)) return R.fail("页面超时，请返回重新获取短信验证码。");
        String cached = redisService.getCacheObject(FORGET_KEY + key);
        if (cached == null) return R.fail("页面超时，请返回重新获取短信验证码。");
        Integer userId;
        try {
            userId = JSON.readTree(cached).path("user_id").asInt(0);
        } catch (Exception e) {
            userId = 0;
        }
        User user = userId > 0 ? userService.getById(userId) : null;
        if (user == null) return R.fail("操作失败");
        User update = new User();
        update.setUserId(userId);
        update.setPassword(new BCryptPasswordEncoder().encode(password));
        if (user.getMobile() != null && !user.getMobile().isEmpty()) {
            update.setMobileValidated(1);
        } else {
            update.setEmailValidated(1);
        }
        boolean ok = userService.updateById(update);
        redisService.deleteObject(FORGET_KEY + key);
        return ok ? R.ok(true) : R.fail("操作失败");
    }

    /** 会员中心 /user/user/memberCenter */
    @GetMapping("/user/memberCenter")
    public R<Map<String, Object>> memberCenter(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer userId = tokenService.getUserIdFromHeader(auth);
        if (userId == null) return R.fail(401, "请先登录");
        return R.ok(userService.memberCenter(userId));
    }

    /** 登出 /user/user/logout */
    @PostMapping("/user/logout")
    public R<Boolean> logout() {
        return R.ok(true);
    }

    private R<Object> verifyCaptcha(String verifyToken) {
        if (isBlank(verifyToken)) {
            return R.fail(1002, "需要行为验证！");
        }
        if (!captchaService.verifyToken(verifyToken)) {
            return R.fail(1002, "行为验证错误！");
        }
        return null;
    }

    private int bumpAccessTimes(String tag) {
        String key = ACCESS_KEY + tag;
        int current = 0;
        Object cached = redisService.getCacheObject(key);
        if (cached != null) {
            try {
                current = Integer.parseInt(String.valueOf(cached).trim());
            } catch (Exception ignored) {
                current = 0;
            }
        }
        int next = current + 1;
        redisService.setCacheObject(key, next, 120L, TimeUnit.SECONDS);
        return next;
    }

    private void cacheForgetKey(String key, String field, String value, Integer userId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(field, value);
        data.put("user_id", userId);
        try {
            redisService.setCacheObject(FORGET_KEY + key, JSON.writeValueAsString(data), 600L, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("cache forget password key failed", e);
        }
    }

    private static String normalizeEvent(String event) {
        if (isBlank(event)) return "login";
        if ("forgetPassword".equals(event) || "forget_password".equals(event)) return "forget_password";
        return event;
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

    /** 兼容 uniapp camelCase 与原版 PHP snake_case 请求字段 */
    private static String param(Map<String, Object> body, String camel, String snake) {
        Object v = body.get(camel);
        if (v == null) v = body.get(snake);
        return v == null ? null : v.toString();
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) return v;
        }
        return null;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static String str(Object o) {
        return o == null ? null : o.toString();
    }

    private static Integer intVal(String s) {
        if (s == null || s.trim().isEmpty()) return 0;
        try {
            return Integer.valueOf(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }
}
