package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.domain.dto.CartAddDTO;
import com.amy.shopadmin.service.ICartService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 前台购物车（uniapp）：对齐 /cart/cart/* */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/cart/cart")
public class ApiCartController {

    private final ICartService cartService;
    private final ShopTokenService tokenService;

    @GetMapping("/list")
    public R<Map<String, Object>> list(@RequestHeader(value = "Authorization", required = false) String auth,
                                       @RequestParam(required = false) Boolean isChecked,
                                       @RequestParam(required = false, defaultValue = "1") Integer type,
                                       @RequestParam(required = false) Integer productId) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        return R.ok(cartService.cartList(uid, isChecked, type, productId));
    }

    @GetMapping("/getCount")
    public R<Integer> getCount(@RequestHeader(value = "Authorization", required = false) String auth,
                               @RequestParam(required = false) Boolean isChecked,
                               @RequestParam(required = false, defaultValue = "1") Integer type) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        return R.ok(cartService.cartCount(uid, isChecked, type));
    }

    @PostMapping("/addToCart")
    public R<Map<String, Object>> addToCart(@RequestHeader(value = "Authorization", required = false) String auth,
                                            @RequestBody CartAddDTO dto) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            cartService.addToCart(uid, dto);
        } catch (IllegalStateException | IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("item", true);
        int type = dto.getType() == null ? 1 : dto.getType();
        data.put("flowType", type == 1 ? 1 : type);
        return R.ok(data);
    }

    @PostMapping("/updateCheck")
    public R<Boolean> updateCheck(@RequestHeader(value = "Authorization", required = false) String auth,
                                  @RequestBody(required = false) Object body) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            return R.ok(cartService.updateCheck(uid, extractList(body, "data")));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/updateItem")
    public R<Boolean> updateItem(@RequestHeader(value = "Authorization", required = false) String auth,
                                 @RequestParam(value = "cart_id", required = false) Integer cartIdParam,
                                 @RequestBody(required = false) Map<String, Object> body) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            Integer cartId = cartIdParam;
            Object qtyRaw = null;
            if (body != null) {
                if (cartId == null) {
                    Integer fromBody = toInt(firstOf(body, "cartId", "cart_id"));
                    cartId = fromBody;
                }
                Object data = body.get("data");
                if (data instanceof Map<?, ?> dm) {
                    qtyRaw = firstOf(dm, "quantity", "number", "num");
                } else {
                    qtyRaw = body.get("quantity");
                }
            }
            if (cartId == null || cartId <= 0) return R.fail("购物车不存在此商品");
            Integer quantity = parsePositiveInt(qtyRaw);
            if (quantity == null) return R.fail("商品数量错误！");
            cartService.updateQuantity(uid, cartId, quantity);
            return R.ok(true);
        } catch (IllegalStateException | IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/removeItem")
    public R<Boolean> removeItem(@RequestHeader(value = "Authorization", required = false) String auth,
                                 @RequestBody(required = false) Object body) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        try {
            return R.ok(cartService.removeItems(uid, extractIntList(body, "cartIds", "cart_ids")));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/clear")
    public R<Boolean> clear(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer uid = uid(auth);
        if (uid == null) return R.fail(401, "请先登录");
        return R.ok(cartService.clear(uid));
    }

    private Integer uid(String auth) { return tokenService.getUserIdFromHeader(auth); }

    private static Object firstOf(Map<?, ?> map, String... keys) {
        if (map == null) return null;
        for (String key : keys) {
            if (map.containsKey(key) && map.get(key) != null) return map.get(key);
        }
        return null;
    }

    private static Integer toInt(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.intValue();
        try {
            return Integer.valueOf(String.valueOf(v).trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static Integer parsePositiveInt(Object v) {
        if (v == null) return null;
        if (v instanceof Integer i) return i >= 1 ? i : null;
        if (v instanceof Number n) {
            double d = n.doubleValue();
            if (d != Math.floor(d) || d < 1) return null;
            return (int) d;
        }
        String s = String.valueOf(v).trim();
        if (!s.matches("^[1-9]\\d*$")) return null;
        try {
            return Integer.valueOf(s);
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> extractList(Object body, String key) {
        Object raw = body;
        if (body instanceof Map<?, ?> m) {
            raw = firstOf(m, key, "cartList", "list");
        }
        List<Map<String, Object>> result = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Map<?, ?> m) result.add((Map<String, Object>) m);
            }
        }
        return result;
    }

    private static List<Integer> extractIntList(Object body, String key1, String key2) {
        Object raw = body;
        if (body instanceof Map<?, ?> m) {
            raw = firstOf(m, key1, key2);
        }
        List<Integer> result = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                Integer i = toInt(o);
                if (i != null) result.add(i);
            }
        }
        return result;
    }
}
