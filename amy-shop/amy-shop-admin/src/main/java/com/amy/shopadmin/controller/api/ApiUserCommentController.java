package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.domain.entity.Comment;
import com.amy.shopadmin.domain.entity.Order;
import com.amy.shopadmin.domain.entity.OrderItem;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.domain.entity.User;
import com.amy.shopadmin.mapper.CommentMapper;
import com.amy.shopadmin.mapper.OrderItemMapper;
import com.amy.shopadmin.mapper.OrderMapper;
import com.amy.shopadmin.mapper.ProductMapper;
import com.amy.shopadmin.mapper.UserMapper;
import com.amy.shopadmin.service.ShopOrderViewService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 前台会员中心 - 评论晒单（对齐 Tigshop api/user/comment/*）：
 * subNum / showedList / list / evaluate / detail。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/user/comment")
public class ApiUserCommentController {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final ShopTokenService tokenService;
    private final CommentMapper commentMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductMapper productMapper;
    private final UserMapper userMapper;
    private final ShopOrderViewService orderViewService;

    private Integer uid(String auth) {
        return tokenService.getUserIdFromHeader(auth);
    }

    /** 评论晒单数量 /user/comment/subNum */
    @GetMapping("/subNum")
    public R<Map<String, Object>> subNum(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        // 待评价订单：已完成且评论状态为待评价
        long awaitComment = orderMapper.selectCount(Wrappers.<Order>lambdaQuery()
                .eq(Order::getUserId, userId).eq(Order::getIsDel, 0)
                .eq(Order::getOrderStatus, 5).eq(Order::getCommentStatus, 0));
        // 待晒单：已完成订单下 is_showed=0 的本人评价
        long showPics = commentMapper.selectCount(Wrappers.<Comment>lambdaQuery()
                .eq(Comment::getUserId, userId).eq(Comment::getParentId, 0).eq(Comment::getIsShowed, 0)
                .inSql(Comment::getOrderId,
                        "select o.order_id from `order` o where o.user_id = " + userId
                                + " and o.order_status = 5 and o.is_del = 0"));
        // 已评价
        long commented = commentMapper.selectCount(Wrappers.<Comment>lambdaQuery()
                .eq(Comment::getUserId, userId).eq(Comment::getParentId, 0));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("awaitComment", awaitComment);
        data.put("showPics", showPics);
        data.put("commented", commented);
        return R.ok(data);
    }

    /** 晒单列表 /user/comment/showedList?isShowed=0：返回已完成且含待晒单评价的订单 */
    @GetMapping("/showedList")
    public R<Map<String, Object>> showedList(@RequestHeader(value = "Authorization", required = false) String auth,
                                             @RequestParam(required = false) Integer isShowed,
                                             @RequestParam(required = false) Integer is_showed,
                                             @RequestParam(defaultValue = "1") Integer page,
                                             @RequestParam(defaultValue = "15") Integer size) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Integer showed = isShowed != null ? isShowed : is_showed;
        if (showed == null) showed = -1;
        Page<Order> pg = new Page<>(page, size);
        var wrapper = Wrappers.<Order>lambdaQuery()
                .eq(Order::getUserId, userId)
                .eq(Order::getIsDel, 0)
                .eq(Order::getOrderStatus, 5);
        if (showed != -1) {
            final int flag = showed;
            wrapper.inSql(Order::getOrderId,
                    "select c.order_id from comment c where c.user_id = " + userId
                            + " and c.parent_id = 0 and c.is_showed = " + flag);
        }
        wrapper.orderByDesc(Order::getOrderId);
        Page<Order> res = orderMapper.selectPage(pg, wrapper);
        List<Map<String, Object>> records = new ArrayList<>();
        for (Order order : res.getRecords()) records.add(orderViewService.view(order));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", records);
        data.put("total", res.getTotal());
        return R.ok(data);
    }

    /** 已评价列表 /user/comment/list */
    @GetMapping("/list")
    public R<Map<String, Object>> list(@RequestHeader(value = "Authorization", required = false) String auth,
                                       @RequestParam(defaultValue = "1") Integer page,
                                       @RequestParam(defaultValue = "15") Integer size) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Page<Comment> pg = new Page<>(page, size);
        Page<Comment> res = commentMapper.selectPage(pg, Wrappers.<Comment>lambdaQuery()
                .eq(Comment::getUserId, userId).eq(Comment::getParentId, 0)
                .orderByDesc(Comment::getCommentId));
        List<Map<String, Object>> records = new ArrayList<>();
        for (Comment c : res.getRecords()) records.add(commentView(c));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", records);
        data.put("total", res.getTotal());
        return R.ok(data);
    }

    /** 评价/晒单详情 /user/comment/detail?id=订单id：订单 + 订单项 + 每项 commentInfo */
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestParam(required = false) Integer id) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        if (id == null || id <= 0) return R.fail("订单不存在");
        Order order = orderMapper.selectById(id);
        if (order == null || !Objects.equals(order.getUserId(), userId) || Objects.equals(order.getIsDel(), 1)) {
            return R.fail("订单不存在");
        }
        List<OrderItem> items = orderMapper.selectOrderItems(id);
        List<Map<String, Object>> itemViews = new ArrayList<>();
        for (OrderItem item : items) {
            Map<String, Object> iv = orderViewService.itemView(item);
            Comment c = commentMapper.selectOne(Wrappers.<Comment>lambdaQuery()
                    .eq(Comment::getOrderId, id)
                    .eq(Comment::getOrderItemId, item.getItemId())
                    .eq(Comment::getParentId, 0)
                    .eq(Comment::getUserId, userId)
                    .last("limit 1"));
            if (c == null) {
                iv.put("commentInfo", "");
            } else {
                Map<String, Object> info = new LinkedHashMap<>();
                info.put("commentId", c.getCommentId());
                info.put("commentRank", c.getCommentRank());
                info.put("commentTag", parseTagList(c.getCommentTag()));
                info.put("content", c.getContent());
                info.put("showPics", parseShowPics(c.getShowPics()));
                info.put("shopId", c.getShopId());
                info.put("isShowed", c.getIsShowed());
                iv.put("commentInfo", info);
            }
            itemViews.add(iv);
        }
        Map<String, Object> view = orderViewService.view(order, items);
        view.put("items", itemViews);
        return R.ok(view);
    }

    /** 提交评价/晒单 /user/comment/evaluate */
    @PostMapping("/evaluate")
    public R<Boolean> evaluate(@RequestHeader(value = "Authorization", required = false) String auth,
                               @RequestBody(required = false) Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Map<String, Object> params = body == null ? Map.of() : body;
        Integer productId = intVal(firstOf(params, "productId", "product_id"));
        Integer orderId = intVal(firstOf(params, "orderId", "order_id"));
        Integer orderItemId = intVal(firstOf(params, "orderItemId", "order_item_id"));
        Integer shopId = intVal(firstOf(params, "shopId", "shop_id"));
        Integer commentRank = intVal(firstOf(params, "commentRank", "comment_rank"));
        if (commentRank == null || commentRank < 1) commentRank = 1;
        String content = str(firstOf(params, "content", "content"));
        List<Object> commentTag = parseTagInput(firstOf(params, "commentTag", "comment_tag"));
        List<Object> showPics = parseShowPicsInput(firstOf(params, "showPics", "show_pics"));

        if (orderId == null || orderId <= 0) return R.fail("订单参数错误");
        Order order = orderMapper.selectById(orderId);
        if (order == null || !Objects.equals(order.getUserId(), userId)) return R.fail("订单不存在");
        if (orderItemId == null || orderItemId <= 0) {
            // 兼容前端未传 order_item_id：按订单内商品匹配订单项
            List<OrderItem> items = orderMapper.selectOrderItems(orderId);
            for (OrderItem item : items) {
                if (productId != null && Objects.equals(item.getProductId(), productId)) {
                    orderItemId = item.getItemId();
                    break;
                }
            }
            if (orderItemId == null && !items.isEmpty()) {
                // 单商品订单：直接取唯一订单项
                orderItemId = items.get(0).getItemId();
            }
        }
        if (orderItemId == null || orderItemId <= 0) return R.fail("订单商品参数错误");
        if (productId == null || productId <= 0) {
            OrderItem item = orderItemMapper.selectById(orderItemId);
            if (item != null) productId = item.getProductId();
        }

        Comment existing = commentMapper.selectOne(Wrappers.<Comment>lambdaQuery()
                .eq(Comment::getOrderId, orderId)
                .eq(Comment::getOrderItemId, orderItemId)
                .eq(Comment::getUserId, userId)
                .eq(Comment::getParentId, 0)
                .last("limit 1"));

        boolean ok;
        if (existing == null) {
            User user = userMapper.selectById(userId);
            Comment c = new Comment();
            c.setUserId(userId);
            c.setUsername(user == null ? "" : (user.getUsername() == null ? "" : user.getUsername()));
            c.setAvatar(user == null ? "" : (user.getAvatar() == null ? "" : user.getAvatar()));
            c.setProductId(productId == null ? 0 : productId);
            c.setOrderId(orderId);
            c.setOrderItemId(orderItemId);
            c.setCommentRank(commentRank);
            c.setContent(escapeHtml(content == null ? "" : content.trim()));
            c.setCommentTag(writeJson(commentTag));
            c.setShowPics(writeJson(showPics));
            // 对齐 PHP：Config::get("commentCheck") ? 0 : 1（本库配置 commentCheck=0 自动通过）
            c.setStatus(1);
            c.setParentId(0);
            c.setUsefull(0);
            c.setUseless(0);
            c.setIsRecommend(0);
            c.setIsTop(0);
            c.setIsShowed(showPics.isEmpty() ? 0 : 1);
            c.setIsDefault(0);
            c.setSortOrder(0);
            c.setShopId(shopId == null ? 0 : shopId);
            c.setAddTime(now());
            ok = commentMapper.insert(c) > 0;
        } else {
            if (existing.getIsShowed() != null && existing.getIsShowed() == 1) {
                return R.fail("您已评价完成，不能重复评价");
            }
            if (showPics.isEmpty()) return R.fail("请上传晒单图片");
            Comment update = new Comment();
            update.setCommentId(existing.getCommentId());
            update.setShowPics(writeJson(showPics));
            update.setIsShowed(1);
            ok = commentMapper.updateById(update) > 0;
        }
        if (!ok) return R.fail("评论失败");
        refreshOrderCommentStatus(orderId, userId);
        return R.ok(true);
    }

    /** 该订单的商品全部评价后，把 order.comment_status 置为 1（对齐 PHP） */
    private void refreshOrderCommentStatus(Integer orderId, Integer userId) {
        List<OrderItem> items = orderMapper.selectOrderItems(orderId);
        if (items.isEmpty()) return;
        List<Integer> itemIds = new ArrayList<>();
        for (OrderItem item : items) itemIds.add(item.getItemId());
        long commented = commentMapper.selectCount(Wrappers.<Comment>lambdaQuery()
                .eq(Comment::getOrderId, orderId)
                .eq(Comment::getUserId, userId)
                .eq(Comment::getParentId, 0)
                .in(Comment::getOrderItemId, itemIds));
        if (commented >= itemIds.size()) {
            Order upd = new Order();
            upd.setOrderId(orderId);
            upd.setCommentStatus(1);
            orderMapper.updateById(upd);
        }
    }

    /** 已评价列表单行组装 */
    private Map<String, Object> commentView(Comment c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("commentId", c.getCommentId());
        m.put("userId", c.getUserId());
        m.put("username", c.getUsername());
        m.put("avatar", c.getAvatar());
        m.put("productId", c.getProductId());
        m.put("orderId", c.getOrderId());
        m.put("orderItemId", c.getOrderItemId());
        m.put("commentRank", c.getCommentRank());
        m.put("content", c.getContent());
        m.put("addTime", ShopOrderViewService.formatTime(c.getAddTime()));
        m.put("status", c.getStatus());
        m.put("parentId", c.getParentId());
        m.put("usefull", c.getUsefull());
        m.put("useless", c.getUseless());
        m.put("commentTag", parseTagList(c.getCommentTag()));
        m.put("showPics", parseShowPics(c.getShowPics()));
        m.put("isRecommend", c.getIsRecommend());
        m.put("isTop", c.getIsTop());
        m.put("isShowed", c.getIsShowed());
        m.put("isDefault", c.getIsDefault());
        m.put("sortOrder", c.getSortOrder());
        m.put("shopId", c.getShopId());
        Product product = c.getProductId() == null ? null : productMapper.selectById(c.getProductId());
        if (product != null) {
            m.put("productName", product.getProductName());
            m.put("picThumb", product.getPicThumb());
            m.put("productSn", product.getProductSn());
        }
        // 商品规格：取订单项 skuData（拆成 [{name,value}]）
        List<Object> skuData = new ArrayList<>();
        if (c.getOrderItemId() != null && c.getOrderItemId() > 0) {
            OrderItem item = orderItemMapper.selectById(c.getOrderItemId());
            if (item != null) {
                for (Map<String, Object> pair : ShopOrderViewService.parseSkuPairs(item.getSkuData())) {
                    skuData.add(pair);
                }
            }
        }
        m.put("skuData", skuData);
        // 客服/管理员回复
        Comment reply = commentMapper.selectOne(Wrappers.<Comment>lambdaQuery()
                .eq(Comment::getParentId, c.getCommentId()).orderByDesc(Comment::getCommentId).last("limit 1"));
        m.put("reply", reply == null ? null : replyView(reply));
        return m;
    }

    private Map<String, Object> replyView(Comment reply) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("commentId", reply.getCommentId());
        m.put("userId", reply.getUserId());
        m.put("username", reply.getUsername());
        m.put("content", reply.getContent());
        m.put("addTime", ShopOrderViewService.formatTime(reply.getAddTime()));
        m.put("parentId", reply.getParentId());
        return m;
    }

    // ===== 解析与工具 =====

    private List<Object> parseTagInput(Object raw) {
        List<Object> out = new ArrayList<>();
        if (raw == null) return out;
        if (raw instanceof List<?> list) {
            for (Object o : list) if (o != null) out.add(String.valueOf(o));
            return out;
        }
        String s = String.valueOf(raw).trim();
        if (s.startsWith("[")) return ShopOrderViewService.parseJsonArray(s);
        if (!s.isEmpty()) {
            for (String part : s.split(",")) if (!part.isBlank()) out.add(part.trim());
        }
        return out;
    }

    private List<Object> parseTagList(String stored) {
        return ShopOrderViewService.parseJsonArray(stored);
    }

    private List<Object> parseShowPicsInput(Object raw) {
        List<Object> out = new ArrayList<>();
        if (raw == null) return out;
        if (raw instanceof List<?> list) {
            out.addAll(list);
            return out;
        }
        String s = String.valueOf(raw).trim();
        if (s.startsWith("[")) return ShopOrderViewService.parseJsonArray(s);
        return out;
    }

    private List<Object> parseShowPics(String stored) {
        return ShopOrderViewService.parseJsonArray(stored);
    }

    private static String writeJson(Object value) {
        try {
            return JSON.writeValueAsString(value == null ? List.of() : value);
        } catch (Exception e) {
            return "[]";
        }
    }

    private static Object firstOf(Map<String, Object> map, String key1, String key2) {
        if (map.containsKey(key1) && map.get(key1) != null) return map.get(key1);
        return map.get(key2);
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#039;");
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static Integer intVal(Object o) {
        if (o == null) return null;
        try {
            if (o instanceof Number n) return n.intValue();
            return Integer.valueOf(String.valueOf(o).trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static int now() {
        return (int) (System.currentTimeMillis() / 1000);
    }
}
