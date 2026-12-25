package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.domain.dto.AftersaleApplyDTO;
import com.amy.shopadmin.domain.entity.Aftersales;
import com.amy.shopadmin.service.IOrderService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.LinkedHashMap;
import java.util.List;

/** 前台售后（uniapp）：对齐 /user/aftersales/* */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/user/aftersales")
public class ApiAftersalesController {

    private final IOrderService orderService;
    private final ShopTokenService tokenService;

    @GetMapping("/list")
    public R<Map<String, Object>> list(@RequestHeader(value = "Authorization", required = false) String auth,
                                       @RequestParam(required = false) Integer status,
                                       @RequestParam(defaultValue = "1") Integer page,
                                       @RequestParam(defaultValue = "15") Integer size) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        Page<Aftersales> p = new Page<>(page, size);
        var result = orderService.aftersaleList(p, uid, status, null);
        return R.ok(Map.of("records", result.getRecords(), "total", result.getTotal()));
    }

    /** 售后配置：对齐 PHP Aftersales::config，返回 aftersale_type / aftersale_reason */
    @GetMapping("/config")
    public R<Map<String, Object>> config() {
        // PHP AFTERSALES_TYPE_NAME：1 退货/退款、2 仅退款（换货/维修/其它在会员端已注释）
        Map<Integer, String> aftersaleType = new LinkedHashMap<>();
        aftersaleType.put(2, "仅退款");
        aftersaleType.put(1, "退货/退款");
        // PHP AFTERSALES_REASON
        List<String> aftersaleReason = List.of(
                "多拍/拍错/不喜欢", "未按约定时间发货", "协商一致退款", "地址/电话填错了", "其他");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("aftersale_type", aftersaleType);
        result.put("aftersale_reason", aftersaleReason);
        return R.ok(result);
    }

    /** 可申请售后的商品数据 */
    @GetMapping("/applyData")
    public R<Map<String, Object>> applyData(@RequestHeader(value = "Authorization", required = false) String auth,
                                            @RequestParam Integer orderId) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        Map<String, Object> detail = orderService.detail(orderId, uid);
        if (detail == null) return R.fail("订单不存在");
        return R.ok(Map.of("order", detail.get("order"), "items", detail.get("items")));
    }

    @PostMapping("/create")
    public R<Boolean> create(@RequestHeader(value = "Authorization", required = false) String auth,
                             @RequestBody AftersaleApplyDTO dto) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try { return R.ok(orderService.applyAftersale(uid, dto)); }
        catch (IllegalStateException e) { return R.fail(e.getMessage()); }
    }

    @PostMapping("/update")
    public R<Boolean> update(@RequestHeader(value = "Authorization", required = false) String auth,
                             @RequestBody AftersaleApplyDTO dto) {
        // 会员追加售后描述：以日志形式记录
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        return R.ok(orderService.aftersaleRecord(dto.getOrderId(), dto.getDescription(),
                String.valueOf(uid), dto.getRefundAmount(), null, null));
    }

    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestParam Integer id) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        Map<String, Object> info = orderService.aftersaleDetail(id, uid);
        return info == null ? R.fail("售后单不存在") : R.ok(info);
    }

    @GetMapping("/detailLog")
    public R<?> detailLog(@RequestHeader(value = "Authorization", required = false) String auth,
                          @RequestParam Integer id) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        Map<String, Object> info = orderService.aftersaleDetail(id, uid);
        return info == null ? R.fail("售后单不存在") : R.ok(info.get("logs"));
    }

    @PostMapping("/cancel")
    public R<Boolean> cancel(@RequestHeader(value = "Authorization", required = false) String auth,
                             @RequestParam Integer id) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        return R.ok(orderService.cancelAftersale(id, uid));
    }

    private Integer uid(String auth) { return tokenService.getUserIdFromHeader(auth); }
}
