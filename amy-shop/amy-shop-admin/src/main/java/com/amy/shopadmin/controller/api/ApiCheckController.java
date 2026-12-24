package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.domain.dto.CheckoutDTO;
import com.amy.shopadmin.service.IOrderCheckService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 前台订单结算/提交（uniapp）：对齐 /order/check/* */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/order/check")
public class ApiCheckController {

    private final IOrderCheckService orderCheckService;
    private final ShopTokenService tokenService;

    /** 结算页 */
    @PostMapping("/index")
    public R<Map<String, Object>> index(@RequestHeader(value = "Authorization", required = false) String auth,
                                        @RequestBody(required = false) CheckoutDTO dto) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            return R.ok(orderCheckService.checkout(uid, dto == null ? new CheckoutDTO() : dto));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 更新结算（改地址/配送/积分/余额/附加属性后重算金额） */
    @PostMapping("/update")
    public R<Map<String, Object>> update(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestBody(required = false) CheckoutDTO dto) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            return R.ok(orderCheckService.update(uid, dto == null ? new CheckoutDTO() : dto));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 更新优惠券 */
    @PostMapping("/updateCoupon")
    public R<Map<String, Object>> updateCoupon(@RequestHeader(value = "Authorization", required = false) String auth,
                                               @RequestBody(required = false) CheckoutDTO dto) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            return R.ok(orderCheckService.updateCoupon(uid, dto == null ? new CheckoutDTO() : dto));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 提交订单 */
    @PostMapping("/submit")
    public R<Map<String, Object>> submit(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestHeader(value = "X-Client-Type", required = false) String clientType,
                                         @RequestBody(required = false) CheckoutDTO dto) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        // 对齐 PHP Check::submit：公众号端需先授权微信登录（user_authorize authorize_type=1），否则 5002 引导绑定
        if ("wechat".equals(clientType == null ? "" : clientType.trim())
                && !orderCheckService.hasWechatAuthorize(uid)) {
            return R.fail(5002, "openid为空！");
        }
        CheckoutDTO body = dto == null ? new CheckoutDTO() : dto;
        body.setOrderSource(clientType);
        try {
            return R.ok(orderCheckService.submit(uid, body));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 可用支付方式 */
    @GetMapping("/getAvailablePaymentType")
    public R<?> paymentType() {
        return R.ok(orderCheckService.availablePaymentTypes());
    }

    /** 店铺配送方式（GET query：flowType） */
    @GetMapping("/getStoreShippingType")
    public R<?> shippingType(@RequestHeader(value = "Authorization", required = false) String auth,
                             @RequestParam Map<String, String> params) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        CheckoutDTO dto = new CheckoutDTO();
        String flow = params.getOrDefault("flowType", params.get("flow_type"));
        if (flow != null && !flow.isBlank()) {
            try {
                dto.setFlowType(Integer.valueOf(flow.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        try {
            return R.ok(orderCheckService.storeShippingTypes(uid, dto));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 上次发票信息（GET query：invoiceType/titleType） */
    @GetMapping("/getInvoice")
    public R<Object> getInvoice(@RequestHeader(value = "Authorization", required = false) String auth,
                                @RequestParam Map<String, String> params) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        Integer invoiceType = parseInt(params.getOrDefault("invoiceType", params.get("invoice_type")));
        Integer titleType = parseInt(params.getOrDefault("titleType", params.get("title_type")));
        return R.ok(orderCheckService.checkInvoice(uid, invoiceType, titleType));
    }

    private static Integer parseInt(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer uid(String auth) { return tokenService.getUserIdFromHeader(auth); }
}
