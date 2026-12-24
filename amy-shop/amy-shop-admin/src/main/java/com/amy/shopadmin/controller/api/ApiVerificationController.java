package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.service.ShopCaptchaService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 会员端行为验证码（uniapp 安全验证弹窗）：对齐 PHP api/common/verification/*。
 *
 * <p>uniapp {@code components/verifition}：先 POST captcha 取底图/滑块图，
 * 拖动后 POST check 校验坐标，成功后本地生成 verifyToken 随发码/登录接口提交。</p>
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/common/verification")
public class ApiVerificationController {

    private final ShopCaptchaService captchaService;

    /** 获取滑块验证码 /common/verification/captcha */
    @PostMapping("/captcha")
    public R<Map<String, Object>> captcha(@RequestBody(required = false) Map<String, Object> body) {
        try {
            return R.ok(captchaService.create());
        } catch (Exception e) {
            return R.fail(e.getMessage());
        }
    }

    /** 一次验证（校验滑块坐标） /common/verification/check */
    @PostMapping("/check")
    public R<Map<String, Object>> check(@RequestBody(required = false) Map<String, Object> body) {
        String token = str(body, "token");
        String pointJson = str(body, "pointJson");
        if (token == null || token.isEmpty() || pointJson == null || pointJson.isEmpty()) {
            return R.fail("参数错误！");
        }
        if (!captchaService.check(token, pointJson)) {
            return R.fail("验证失败！");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", token);
        data.put("point_json", pointJson);
        data.put("captcha_type", str(body, "captchaType"));
        return R.ok(data);
    }

    /** 二次验证（对齐原版接口，一般由发码/登录接口内部调用） /common/verification/verification */
    @PostMapping("/verification")
    public R<Boolean> verification(@RequestBody(required = false) Map<String, Object> body) {
        String token = str(body, "token");
        String pointJson = str(body, "pointJson");
        if (token == null || token.isEmpty() || pointJson == null || pointJson.isEmpty()) {
            return R.fail("参数错误！");
        }
        if (!captchaService.check(token, pointJson)) {
            return R.fail("验证失败！");
        }
        return R.ok(true);
    }

    private static String str(Map<String, Object> body, String key) {
        if (body == null) return null;
        Object v = body.get(key);
        return v == null ? null : v.toString();
    }
}
