package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.domain.entity.Order;
import com.amy.shopadmin.service.IOrderService;
import com.amy.shopadmin.service.ShopOrderViewService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 前台会员中心订单（uniapp）：对齐 /user/order/* */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/user/order")
public class ApiOrderController {

    private final IOrderService orderService;
    private final ShopTokenService tokenService;
    private final ShopOrderViewService orderViewService;

    @GetMapping("/list")
    public R<Map<String, Object>> list(@RequestHeader(value = "Authorization", required = false) String auth,
                                       @RequestParam(required = false) Integer orderStatus,
                                       @RequestParam(required = false) Integer payStatus,
                                       @RequestParam(required = false) Integer shippingStatus,
                                       @RequestParam(required = false) Integer commentStatus,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(defaultValue = "1") Integer page,
                                       @RequestParam(defaultValue = "15") Integer size) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        Page<Order> p = new Page<>(page, size);
        var result = orderService.userList(p, uid, orderStatus, payStatus, shippingStatus, commentStatus,
                keyword, "add_time", "desc");
        List<Map<String, Object>> records = new ArrayList<>();
        for (Order order : result.getRecords()) records.add(orderViewService.view(order));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", records);
        data.put("total", result.getTotal());
        return R.ok(data);
    }

    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestParam Integer id) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        Map<String, Object> info = orderService.detail(id, uid);
        if (info == null) return R.fail("订单不存在");
        // 前台详情页（pages/user/order/info）期望订单主信息平铺 + stepStatus/items 的视图结构，
        // 不能把后台详情的 {order, items, logs, ...} 包装对象直接返回，否则模板读取 stepStatus 报错空白。
        return R.ok(orderViewService.detailView((Order) info.get("order")));
    }

    @GetMapping("/orderNum")
    public R<Map<String, Integer>> orderNum(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        return R.ok(orderService.userOrderNum(uid));
    }

    @PostMapping("/cancelOrder")
    public R<Boolean> cancel(@RequestHeader(value = "Authorization", required = false) String auth,
                             @RequestParam Integer id) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try { return R.ok(orderService.cancelOrder(id, uid)); }
        catch (IllegalStateException e) { return R.fail(e.getMessage()); }
    }

    @PostMapping("/delOrder")
    public R<Boolean> del(@RequestHeader(value = "Authorization", required = false) String auth,
                          @RequestParam Integer id) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        return R.ok(orderService.delOrder(id, uid));
    }

    /** 再次购买：将订单商品重新加入购物车（对齐 uniapp orderBuyAgain） */
    @PostMapping("/buyAgain")
    public R<Map<String, Object>> buyAgain(@RequestHeader(value = "Authorization", required = false) String auth,
                                           @RequestParam Integer id) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            return R.ok(orderService.buyAgain(id, uid));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/confirmReceipt")
    public R<Boolean> confirmReceipt(@RequestHeader(value = "Authorization", required = false) String auth,
                                     @RequestParam Integer id) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try { return R.ok(orderService.confirmReceipt(id, uid)); }
        catch (IllegalStateException e) { return R.fail(e.getMessage()); }
    }

    /** 物流信息 */
    @GetMapping("/shippingInfo")
    public R<Map<String, Object>> shippingInfo(@RequestHeader(value = "Authorization", required = false) String auth,
                                               @RequestParam Integer id) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        Map<String, Object> info = orderService.detail(id, uid);
        if (info == null) return R.fail("订单不存在");
        Order o = (Order) info.get("order");
        return R.ok(Map.of("logistics_name", o.getLogisticsName() == null ? "" : o.getLogisticsName(),
                "tracking_no", o.getTrackingNo() == null ? "" : o.getTrackingNo(),
                "shipping_time", o.getShippingTime() == null ? 0 : o.getShippingTime()));
    }

    private Integer uid(String auth) { return tokenService.getUserIdFromHeader(auth); }
}
