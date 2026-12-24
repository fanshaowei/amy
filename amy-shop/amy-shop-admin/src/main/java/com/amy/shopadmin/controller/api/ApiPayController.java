package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.service.IOrderPayService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 前台订单支付（uniapp）：对齐 Tigshop PHP /api/order/pay/*
 * index / checkStatus / getPayLog / create / notify / refundNotify。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/order/pay")
public class ApiPayController {

    private final IOrderPayService orderPayService;
    private final ShopTokenService tokenService;

    /** 支付页信息：{order, paymentList, offlinePaymentList} */
    @GetMapping("/index")
    public R<Map<String, Object>> index(@RequestHeader(value = "Authorization", required = false) String auth,
                                        @RequestHeader(value = "X-Client-Type", required = false) String clientType,
                                        @RequestParam(value = "id", required = false) Integer id) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            return R.ok(orderPayService.payInfo(uid, id, clientType));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 订单支付状态：1 已支付 / 0 未支付（id 或 paylogId） */
    @GetMapping("/checkStatus")
    public R<Integer> checkStatus(@RequestParam(value = "id", required = false) Integer id,
                                  @RequestParam(value = "paylogId", required = false) Integer paylogId,
                                  @RequestParam(value = "paylog_id", required = false) Integer paylogIdSnake) {
        try {
            return R.ok(orderPayService.checkStatus(id, paylogId != null ? paylogId : paylogIdSnake));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 已支付流水（单条对象，未支付返回 null） */
    @GetMapping("/getPayLog")
    public R<Map<String, Object>> getPayLog(@RequestParam(value = "id", required = false) Integer id) {
        try {
            return R.ok(orderPayService.payLog(id));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 发起支付（uniapp 用 GET：id、type、code） */
    @GetMapping("/create")
    public R<Map<String, Object>> create(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestHeader(value = "X-Client-Type", required = false) String clientType,
                                         @RequestParam(value = "id", required = false) Integer id,
                                         @RequestParam(value = "type", required = false) String type,
                                         @RequestParam(value = "code", required = false) String code,
                                         HttpServletRequest request) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            return R.ok(orderPayService.createPay(uid, id, type, code, clientType,
                    clientIp(request), baseUrl(request)));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 支付回调（渠道异步通知；微信支付返回 {"code":"SUCCESS","message":"支付成功"}） */
    @PostMapping(value = "/notify", produces = MediaType.APPLICATION_JSON_VALUE)
    public String notify(@RequestParam(value = "payCode", required = false) String payCode,
                         @RequestBody(required = false) String notifyData) {
        String code = payCode == null ? "" : payCode.trim();
        if (!code.isEmpty() && !"wechat".equals(code)) {
            return "{\"code\":\"FAIL\",\"message\":\"失败\"}";
        }
        try {
            return orderPayService.wechatNotify(notifyData);
        } catch (Exception e) {
            log.error("支付回调异常：{}", e.getMessage(), e);
            return "{\"code\":\"FAIL\",\"message\":\"失败\"}";
        }
    }

    /** 退款回调 */
    @PostMapping(value = "/refundNotify", produces = MediaType.APPLICATION_JSON_VALUE)
    public String refundNotify(@RequestBody(required = false) String notifyData) {
        // 退款回调由售后完结流程驱动；此处确认收到
        return "{\"code\":\"SUCCESS\",\"message\":\"成功\"}";
    }

    private Integer uid(String auth) {
        return tokenService.getUserIdFromHeader(auth);
    }

    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) return realIp.trim();
        return request.getRemoteAddr();
    }

    private String baseUrl(HttpServletRequest request) {
        String proto = request.getHeader("X-Forwarded-Proto");
        if (proto == null || proto.isBlank()) proto = request.getScheme();
        String host = request.getHeader("X-Forwarded-Host");
        if (host == null || host.isBlank()) host = request.getHeader("Host");
        if (host == null || host.isBlank()) host = request.getServerName() + ":" + request.getServerPort();
        return proto + "://" + host;
    }
}
