package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.service.IOrderCheckService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 前台收货地址（uniapp）：对齐 /api/user/address/* */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/user/address")
public class ApiAddressController {

    private final IOrderCheckService orderCheckService;
    private final ShopTokenService tokenService;

    /** 地址分页列表：按 is_selected desc 排序，返回 {records, total} */
    @GetMapping("/list")
    public R<Map<String, Object>> list(@RequestHeader(value = "Authorization", required = false) String auth,
                                       @RequestParam(required = false, defaultValue = "1") Integer page,
                                       @RequestParam(required = false, defaultValue = "15") Integer size) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        return R.ok(orderCheckService.addressPage(userId, page, size));
    }

    /** 地址详情（region_ids 空返回 []，region_names 数组） */
    @GetMapping("/detail")
    public R<Object> detail(@RequestHeader(value = "Authorization", required = false) String auth,
                            @RequestParam(required = false) Integer id) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        try {
            return R.ok(orderCheckService.addressDetail(userId, id));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/create")
    public R<Map<String, Object>> create(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestBody(required = false) Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        try {
            Integer id = orderCheckService.createAddress(userId, body);
            return R.ok(Map.of("message", "收货地址添加成功", "addressId", id));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/update")
    public R<Map<String, Object>> update(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestBody(required = false) Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        try {
            Integer id = orderCheckService.updateAddress(userId, body);
            return R.ok(Map.of("message", "收货地址更新成功", "addressId", id));
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 删除地址：uniapp POST JSON body {id} */
    @PostMapping("/del")
    public R<Boolean> del(@RequestHeader(value = "Authorization", required = false) String auth,
                          @RequestParam(required = false) Integer id,
                          @RequestBody(required = false) Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        try {
            orderCheckService.deleteAddress(userId, resolveId(id, body));
            return R.ok(true);
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 切换选中地址：uniapp POST JSON body {id} */
    @PostMapping("/setSelected")
    public R<Boolean> setSelected(@RequestHeader(value = "Authorization", required = false) String auth,
                                  @RequestParam(required = false) Integer id,
                                  @RequestBody(required = false) Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        try {
            orderCheckService.setAddressSelected(userId, resolveId(id, body));
            return R.ok(true);
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    private static Integer resolveId(Integer queryId, Map<String, Object> body) {
        if (queryId != null) return queryId;
        if (body == null) return null;
        Object v = body.containsKey("id") ? body.get("id") : body.get("addressId");
        if (v == null && body.containsKey("address_id")) v = body.get("address_id");
        if (v == null) return null;
        if (v instanceof Number n) return n.intValue();
        try {
            return Integer.valueOf(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer uid(String auth) {
        return tokenService.getUserIdFromHeader(auth);
    }
}
