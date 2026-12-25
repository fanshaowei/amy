package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.service.ApiUserFinanceService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 会员端「资金管理」接口，严格对齐 Tigshop PHP /api/user/rechargeOrder/* 与 /api/user/withdrawApply/*
 * （路由见 php/app/api/route/user.php）。
 *
 * <p>请求字段同时兼容 uniapp 的 camelCase 与 PHP 的 snake_case；响应由 ApiResponseAdvice
 * 统一为 {code,message,data} 并把 data 的下划线 key 转 camelCase。</p>
 */
@RequiredArgsConstructor
@RestController
public class ApiUserFinanceController {

    private final ApiUserFinanceService financeService;
    private final ShopTokenService tokenService;

    // ==================== 充值档位 / 充值申请 / 申请记录 ====================

    /** GET /api/user/rechargeOrder/setting —— 充值金额列表 */
    @GetMapping("/api/user/rechargeOrder/setting")
    public R<List<Map<String, Object>>> rechargeSetting() {
        return R.ok(financeService.rechargeSetting());
    }

    /** POST /api/user/rechargeOrder/update —— 提交充值申请，返回 {order_id} 供支付页使用 */
    @PostMapping("/api/user/rechargeOrder/update")
    public R<Map<String, Object>> rechargeUpdate(@RequestHeader(value = "Authorization", required = false) String auth,
                                                 @RequestBody(required = false) Map<String, Object> body) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            Map<String, Object> b = body == null ? Map.of() : body;
            Integer settingId = intVal(pick(b, "id", "rechargeId", "recharge_id"));
            BigDecimal amount = decimal(pick(b, "amount"));
            if (amount == null && (settingId == null || settingId <= 0)) {
                amount = decimal(pick(b, "money"));
            }
            Integer orderId = financeService.createRechargeOrder(uid, settingId, amount);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("order_id", orderId);
            return R.ok(out);
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** GET /api/user/rechargeOrder/list —— 申请记录（充值 + 提现合并） */
    @GetMapping("/api/user/rechargeOrder/list")
    public R<Map<String, Object>> rechargeList(@RequestHeader(value = "Authorization", required = false) String auth,
                                               @RequestParam(required = false, defaultValue = "1") Integer page,
                                               @RequestParam(required = false, defaultValue = "15") Integer size) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        int p = page == null || page < 1 ? 1 : page;
        int s = size == null || size < 1 ? 15 : Math.min(size, 100);
        return R.ok(financeService.applyRecords(uid, p, s));
    }

    // ==================== 充值支付 ====================

    /** GET /api/user/rechargeOrder/paymentList */
    @GetMapping("/api/user/rechargeOrder/paymentList")
    public R<List<String>> paymentList(@RequestHeader(value = "X-Client-Type", required = false) String clientType) {
        return R.ok(financeService.availablePayments(clientType));
    }

    /** POST /api/user/rechargeOrder/pay —— 支付页信息 {order, payment_list} */
    @PostMapping("/api/user/rechargeOrder/pay")
    public R<Map<String, Object>> rechargePay(@RequestHeader(value = "Authorization", required = false) String auth,
                                              @RequestHeader(value = "X-Client-Type", required = false) String clientType,
                                              @RequestBody(required = false) Map<String, Object> body,
                                              @RequestParam(value = "orderId", required = false) Integer orderIdCamel,
                                              @RequestParam(value = "order_id", required = false) Integer orderIdSnake) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            Integer id = orderIdCamel != null ? orderIdCamel : orderIdSnake;
            if (id == null && body != null) id = intVal(pick(body, "orderId", "order_id", "id"));
            return R.ok(financeService.rechargePayInfo(uid, id, clientType));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** POST /api/user/rechargeOrder/create —— 发起充值支付 */
    @PostMapping("/api/user/rechargeOrder/create")
    public R<Map<String, Object>> rechargeCreate(@RequestHeader(value = "Authorization", required = false) String auth,
                                                 @RequestHeader(value = "X-Client-Type", required = false) String clientType,
                                                 @RequestBody(required = false) Map<String, Object> body,
                                                 HttpServletRequest request) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            Map<String, Object> b = body == null ? Map.of() : body;
            Integer id = intVal(pick(b, "id", "orderId", "order_id"));
            String type = str(pick(b, "type", "payType", "pay_type"));
            String code = str(pick(b, "code"));
            return R.ok(financeService.createRechargePay(uid, id, type, code, clientType,
                    clientIp(request), baseUrl(request)));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** GET /api/user/rechargeOrder/checkStatus —— 充值支付状态 */
    @GetMapping("/api/user/rechargeOrder/checkStatus")
    public R<Integer> rechargeCheckStatus(@RequestHeader(value = "Authorization", required = false) String auth,
                                          @RequestParam(value = "id", required = false) Integer id,
                                          @RequestParam(value = "orderId", required = false) Integer orderId) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            return R.ok(financeService.checkRechargeStatus(uid, id != null ? id : orderId));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 提现账号管理 ====================

    /** GET /api/user/withdrawApply/list —— 提现账号列表 */
    @GetMapping("/api/user/withdrawApply/list")
    public R<Map<String, Object>> accountList(@RequestHeader(value = "Authorization", required = false) String auth,
                                              @RequestParam(value = "accountType", required = false) Integer typeCamel,
                                              @RequestParam(value = "account_type", required = false) Integer typeSnake,
                                              @RequestParam(value = "accountId", required = false) Integer idCamel,
                                              @RequestParam(value = "account_id", required = false) Integer idSnake) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        int type = typeCamel != null ? typeCamel : (typeSnake != null ? typeSnake : 1);
        Integer accountId = idCamel != null ? idCamel : idSnake;
        return R.ok(financeService.withdrawAccountList(uid, type, accountId));
    }

    /** GET /api/user/withdrawApply/accountDetail */
    @GetMapping("/api/user/withdrawApply/accountDetail")
    public R<Map<String, Object>> accountDetail(@RequestHeader(value = "Authorization", required = false) String auth,
                                                @RequestParam(value = "accountId", required = false) Integer idCamel,
                                                @RequestParam(value = "account_id", required = false) Integer idSnake) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        Integer id = idCamel != null ? idCamel : idSnake;
        return R.ok(financeService.withdrawAccountDetail(uid, id == null ? 0 : id));
    }

    /** POST /api/user/withdrawApply/createAccount */
    @PostMapping("/api/user/withdrawApply/createAccount")
    public R<Object> createAccount(@RequestHeader(value = "Authorization", required = false) String auth,
                                   @RequestBody(required = false) Map<String, Object> body) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            financeService.createWithdrawAccount(uid, body == null ? Map.of() : body);
            return R.ok(true);
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** POST /api/user/withdrawApply/updateAccount */
    @PostMapping("/api/user/withdrawApply/updateAccount")
    public R<Object> updateAccount(@RequestHeader(value = "Authorization", required = false) String auth,
                                   @RequestBody(required = false) Map<String, Object> body) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            financeService.updateWithdrawAccount(uid, body == null ? Map.of() : body);
            return R.ok(true);
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** POST /api/user/withdrawApply/delAccount —— 兼容 body 与 query 两种传参 */
    @PostMapping("/api/user/withdrawApply/delAccount")
    public R<Object> delAccount(@RequestHeader(value = "Authorization", required = false) String auth,
                                @RequestBody(required = false) Map<String, Object> body,
                                @RequestParam(value = "accountId", required = false) Integer idCamel,
                                @RequestParam(value = "account_id", required = false) Integer idSnake) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        Integer id = idCamel != null ? idCamel : idSnake;
        if (id == null && body != null) id = intVal(pick(body, "accountId", "account_id"));
        try {
            return financeService.delWithdrawAccount(uid, id) ? R.ok(true) : R.fail("删除失败");
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 提现申请 ====================

    /** POST /api/user/withdrawApply/apply */
    @PostMapping("/api/user/withdrawApply/apply")
    public R<Object> applyWithdraw(@RequestHeader(value = "Authorization", required = false) String auth,
                                   @RequestBody(required = false) Map<String, Object> body) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            financeService.applyWithdraw(uid, body == null ? Map.of() : body);
            return R.ok(true);
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 工具 ====================

    private Integer uid(String auth) {
        return tokenService.getUserIdFromHeader(auth);
    }

    private static Object pick(Map<String, Object> body, String... keys) {
        for (String k : keys) {
            Object v = body.get(k);
            if (v != null) return v;
        }
        return null;
    }

    private static Integer intVal(Object v) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        try {
            return (int) Double.parseDouble(String.valueOf(v));
        } catch (Exception e) {
            return null;
        }
    }

    private static BigDecimal decimal(Object v) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        try {
            return new BigDecimal(String.valueOf(v));
        } catch (Exception e) {
            return null;
        }
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) return realIp.trim();
        return request.getRemoteAddr();
    }

    private static String baseUrl(HttpServletRequest request) {
        String proto = request.getHeader("X-Forwarded-Proto");
        if (proto == null || proto.isBlank()) proto = request.getScheme();
        String host = request.getHeader("X-Forwarded-Host");
        if (host == null || host.isBlank()) host = request.getHeader("Host");
        if (host == null || host.isBlank()) host = request.getServerName() + ":" + request.getServerPort();
        return proto + "://" + host;
    }
}
