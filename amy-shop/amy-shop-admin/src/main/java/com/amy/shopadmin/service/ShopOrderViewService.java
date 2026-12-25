package com.amy.shopadmin.service;

import com.amy.shopadmin.domain.entity.Order;
import com.amy.shopadmin.domain.entity.OrderItem;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.domain.entity.ProductSku;
import com.amy.shopadmin.mapper.OrderMapper;
import com.amy.shopadmin.mapper.ProductMapper;
import com.amy.shopadmin.mapper.ProductSkuMapper;
import com.amy.shopadmin.mapper.ShopMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 会员端订单视图组装：把 {@link Order}/{@link OrderItem} 实体转成 uniapp 期望的结构
 * （对齐 Tigshop PHP 的 OrderStatusService::getAvailableActions、OrderItem 的 sku_data 数组、
 * addTime 日期串、orderStatusName 等派生字段）。
 *
 * <p>返回值统一使用小驼峰 key，由 {@code ApiResponseAdvice} 原样透传。</p>
 *
 * @author amy
 */
@Service
@RequiredArgsConstructor
public class ShopOrderViewService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ObjectMapper JSON = new ObjectMapper();

    private static final Map<Integer, String> ORDER_STATUS_NAMES = Map.of(
            0, "待支付", 1, "待发货", 2, "已发货", 3, "已取消", 4, "无效", 5, "已完成");
    private static final Map<Integer, String> SHIPPING_STATUS_NAMES = Map.of(
            0, "待发货", 1, "已发货", 2, "已收货", 3, "配送失败");
    private static final Map<Integer, String> PAY_STATUS_NAMES = Map.of(
            0, "待支付", 1, "支付中", 2, "已支付", 3, "退款中", 4, "已退款");

    private final OrderMapper orderMapper;
    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;
    private final ShopMapper shopMapper;

    public Map<String, Object> view(Order order) {
        return view(order, orderMapper.selectOrderItems(order.getOrderId()));
    }

    /** 订单主信息 + items + 可用操作（对齐 PHP Order 模型输出） */
    public Map<String, Object> view(Order order, List<OrderItem> items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderId", order.getOrderId());
        m.put("orderSn", order.getOrderSn());
        m.put("userId", order.getUserId());
        m.put("parentOrderId", order.getParentOrderId());
        m.put("parentOrderSn", order.getParentOrderSn());
        m.put("orderStatus", order.getOrderStatus());
        m.put("orderStatusName", ORDER_STATUS_NAMES.getOrDefault(nvl(order.getOrderStatus()), ""));
        m.put("shippingStatus", order.getShippingStatus());
        m.put("shippingStatusName", SHIPPING_STATUS_NAMES.getOrDefault(nvl(order.getShippingStatus()), ""));
        m.put("payStatus", order.getPayStatus());
        m.put("payStatusName", PAY_STATUS_NAMES.getOrDefault(nvl(order.getPayStatus()), ""));
        m.put("addTime", formatTime(order.getAddTime()));
        m.put("consignee", order.getConsignee());
        m.put("address", order.getAddress());
        m.put("regionIds", order.getRegionIds());
        m.put("regionNames", order.getRegionNames());
        m.put("mobile", order.getMobile());
        m.put("email", order.getEmail());
        m.put("buyerNote", order.getBuyerNote());
        m.put("adminNote", order.getAdminNote());
        m.put("shippingMethod", order.getShippingMethod());
        m.put("logisticsId", order.getLogisticsId());
        m.put("logisticsName", order.getLogisticsName());
        m.put("shippingTypeId", order.getShippingTypeId());
        m.put("shippingTypeName", order.getShippingTypeName());
        m.put("trackingNo", order.getTrackingNo());
        m.put("shippingTime", formatTime(order.getShippingTime()));
        m.put("receivedTime", formatTime(order.getReceivedTime()));
        m.put("payTypeId", order.getPayTypeId());
        m.put("payTime", formatTime(order.getPayTime()));
        m.put("usePoints", order.getUsePoints());
        m.put("isDel", order.getIsDel());
        m.put("shopId", order.getShopId());
        m.put("isStoreSplited", order.getIsStoreSplited());
        m.put("commentStatus", order.getCommentStatus());
        m.put("totalAmount", order.getTotalAmount());
        m.put("paidAmount", order.getPaidAmount());
        m.put("unpaidAmount", order.getUnpaidAmount());
        m.put("unrefundAmount", order.getUnrefundAmount());
        m.put("productAmount", order.getProductAmount());
        m.put("couponAmount", order.getCouponAmount());
        m.put("pointsAmount", order.getPointsAmount());
        m.put("discountAmount", order.getDiscountAmount());
        m.put("balance", order.getBalance());
        m.put("onlinePaidAmount", order.getOnlinePaidAmount());
        m.put("offlinePaidAmount", order.getOfflinePaidAmount());
        m.put("serviceFee", order.getServiceFee());
        m.put("shippingFee", order.getShippingFee());
        m.put("invoiceFee", order.getInvoiceFee());
        m.put("orderType", order.getOrderType());
        m.put("availableActions", availableActions(order));
        List<Map<String, Object>> list = new ArrayList<>();
        if (items != null) {
            for (OrderItem item : items) list.add(itemView(item));
        }
        m.put("items", list);
        return m;
    }

    /**
     * 支付页订单视图（对齐 PHP OrderDetailService::getOrder()->toArray()）：
     * 在 view() 基础上补充格式化时间、JSON 字段解析成 camelCase、userAddress、payTypeName、
     * shopTitle 及订单项 stock/subtotal 等。
     */
    public Map<String, Object> payView(Order order) {
        List<OrderItem> items = orderMapper.selectOrderItems(order.getOrderId());
        Map<String, Object> m = new LinkedHashMap<>(view(order, items));
        m.put("payTypeName", payTypeName(order.getPayTypeId()));
        Object regionNames = parseJsonCamel(order.getRegionNames());
        m.put("regionIds", parseJsonCamel(order.getRegionIds()));
        m.put("regionNames", regionNames);
        m.put("addressData", parseJsonCamel(order.getAddressData()));
        m.put("orderExtension", parseJsonCamel(order.getOrderExtension()));
        Object invoiceData = parseJsonCamel(order.getInvoiceData());
        m.put("invoiceData", isEmptyJson(invoiceData) ? "" : invoiceData);
        m.put("userAddress", userAddress(regionNames, order.getAddress()));
        m.put("orderSource", order.getOrderSource());
        m.put("outTradeNo", order.getOutTradeNo());
        m.put("isSettlement", order.getIsSettlement());
        m.put("isExchangeOrder", order.getIsExchangeOrder());
        m.put("mark", order.getMark());
        m.put("vendorId", order.getVendorId());
        m.put("referrerUserId", order.getReferrerUserId());
        m.put("isNeedCommisson", order.getIsNeedCommisson());
        m.put("distributionStatus", order.getDistributionStatus());
        m.put("shopTitle", order.getShopId() == null ? "" : nvl(shopMapper.selectShopTitle(order.getShopId())));
        m.put("totalProductWeight", totalProductWeight(items));
        List<Map<String, Object>> payItems = new ArrayList<>();
        for (OrderItem item : items) payItems.add(payItemView(item));
        m.put("items", payItems);
        return m;
    }

    /**
     * 会员端订单详情视图（对齐 PHP OrderService::detail 供 uniapp pages/user/order/info 使用的结构）。
     * 在 payView() 的平铺订单字段基础上补充 stepStatus（uni-steps 进度条）、shop、autoDeliveryDays
     * 及商品 eCard 兜底。后台管理端 detail() 仍返回 {order, items, ...} 包装结构，互不影响。
     */
    public Map<String, Object> detailView(Order order) {
        Map<String, Object> m = new LinkedHashMap<>(payView(order));
        m.put("stepStatus", stepStatus(order));
        m.put("shop", shopView(order));
        m.put("autoDeliveryDays", 0);
        Object items = m.get("items");
        if (items instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Map<?, ?> item) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> map = (Map<String, Object>) item;
                    map.putIfAbsent("eCard", List.of());
                    map.putIfAbsent("aftersalesItem", null);
                    map.putIfAbsent("virtualSample", "");
                }
            }
        }
        return m;
    }

    /** 对齐 PHP OrderStatusService::getStepStatus：提交订单 → 支付状态 → 物流状态 */
    private Map<String, Object> stepStatus(Order order) {
        int current = 0;
        String status = "process";
        List<Map<String, Object>> steps = new ArrayList<>();
        steps.add(step("提交订单", formatTime(order.getAddTime())));
        steps.add(step(PAY_STATUS_NAMES.getOrDefault(nvl(order.getPayStatus()), ""), ""));
        switch (nvl(order.getPayStatus())) {
            case 0 -> current = 1;
            case 2 -> {
                current = 2;
                steps.get(1).put("description", nvl(formatTime(order.getPayTime())));
            }
            default -> {
            }
        }
        steps.add(step(SHIPPING_STATUS_NAMES.getOrDefault(nvl(order.getShippingStatus()), ""), ""));
        switch (nvl(order.getShippingStatus())) {
            case 1 -> {
                current = 2;
                steps.get(2).put("description", nvl(formatTime(order.getShippingTime())));
            }
            case 2 -> {
                current = 2;
                steps.get(2).put("description", nvl(formatTime(order.getReceivedTime())));
                status = "finish";
            }
            default -> {
            }
        }
        switch (nvl(order.getOrderStatus())) {
            case 3 -> {
                current = 1;
                steps.set(1, step("已取消", ""));
                steps.remove(2);
                status = "error";
            }
            case 4 -> {
                current = 1;
                steps.get(1).put("description", "");
                status = "error";
            }
            default -> {
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("current", current);
        result.put("status", status);
        result.put("steps", steps);
        return result;
    }

    private static Map<String, Object> step(String title, String description) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", title);
        m.put("description", nvl(description));
        return m;
    }

    /** 无店铺订单返回 null，前端 showService 会退回到平台客服配置 */
    private Map<String, Object> shopView(Order order) {
        Integer shopId = order.getShopId();
        if (shopId == null || shopId <= 0) return null;
        String title = shopMapper.selectShopTitle(shopId);
        if (title == null || title.isEmpty()) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("shopId", shopId);
        m.put("shopTitle", title);
        m.put("kefuPhone", "");
        m.put("kefuInlet", List.of());
        return m;
    }

    private Map<String, Object> payItemView(OrderItem item) {
        Map<String, Object> m = new LinkedHashMap<>(itemView(item));
        Product product = item.getProductId() == null ? null : productMapper.selectById(item.getProductId());
        ProductSku sku = item.getSkuId() != null && item.getSkuId() > 0 ? productSkuMapper.selectById(item.getSkuId()) : null;
        m.put("productPicThumb", product == null ? null : product.getPicThumb());
        m.put("productStock", product == null ? null : product.getProductStock());
        m.put("productWeight", product == null ? null : product.getProductWeight());
        m.put("skuStock", sku == null ? null : sku.getSkuStock());
        m.put("skuSn", sku == null ? null : sku.getSkuSn());
        m.put("skuValue", sku == null ? null : sku.getSkuValue());
        m.put("stock", sku != null && sku.getSkuStock() != null ? sku.getSkuStock()
                : (product == null ? null : product.getProductStock()));
        BigDecimal price = item.getPrice() == null ? BigDecimal.ZERO : item.getPrice();
        int qty = item.getQuantity() == null ? 0 : item.getQuantity();
        m.put("subtotal", price.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP));
        m.put("cardGroupName", item.getCardGroupName());
        return m;
    }

    private BigDecimal totalProductWeight(List<OrderItem> items) {
        BigDecimal total = BigDecimal.ZERO;
        if (items == null) return total;
        for (OrderItem item : items) {
            if (item.getProductId() == null) continue;
            Product product = productMapper.selectById(item.getProductId());
            if (product == null || product.getProductWeight() == null) continue;
            int qty = item.getQuantity() == null ? 0 : item.getQuantity();
            total = total.add(product.getProductWeight().multiply(BigDecimal.valueOf(qty)));
        }
        return total;
    }

    private String payTypeName(Integer payTypeId) {
        if (payTypeId == null) return "";
        return switch (payTypeId) {
            case 1 -> "在线支付";
            case 2 -> "货到付款";
            case 3 -> "线下支付";
            default -> "";
        };
    }

    /** 对齐 Order::getUserAddressAttr：region_names 去重空格拼接 + address */
    @SuppressWarnings("unchecked")
    private String userAddress(Object regionNames, String address) {
        if (!(regionNames instanceof List<?> list) || list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        List<String> distinct = new ArrayList<>();
        for (Object o : list) {
            String name = o == null ? "" : String.valueOf(o);
            if (!distinct.contains(name)) distinct.add(name);
        }
        sb.append(String.join(" ", distinct));
        if (address != null && !address.isEmpty()) sb.append(" ").append(address);
        return sb.toString();
    }

    private static boolean isEmptyJson(Object v) {
        if (v == null) return true;
        if (v instanceof String s) return s.isEmpty();
        if (v instanceof List<?> l) return l.isEmpty();
        if (v instanceof Map<?, ?> m) return m.isEmpty();
        return false;
    }

    private static String nvl(String v) {
        return v == null ? "" : v;
    }

    /** 解析 JSON 字符串并把 Map key 递归转小驼峰（对齐 PHP camelCase()）；空返回 null */
    public static Object parseJsonCamel(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            Object parsed = JSON.readValue(raw, Object.class);
            if (parsed instanceof String s && !s.isBlank()) {
                try {
                    parsed = JSON.readValue(s, Object.class);
                } catch (Exception ignored) {
                }
            }
            return camelizeKeys(parsed);
        } catch (Exception e) {
            return raw;
        }
    }

    @SuppressWarnings("unchecked")
    private static Object camelizeKeys(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                out.put(toCamel(String.valueOf(e.getKey())), camelizeKeys(e.getValue()));
            }
            return out;
        }
        if (value instanceof List<?> list) {
            List<Object> out = new ArrayList<>(list.size());
            for (Object v : list) out.add(camelizeKeys(v));
            return out;
        }
        return value;
    }

    private static String toCamel(String key) {
        if (key == null || key.indexOf('_') < 0) return key;
        StringBuilder sb = new StringBuilder(key.length());
        boolean upper = false;
        for (char c : key.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else {
                sb.append(upper ? Character.toUpperCase(c) : c);
                upper = false;
            }
        }
        return sb.toString();
    }

    /** 订单项视图：skuData / extraSkuData 解析为数组（对齐 PHP json 字段 + camelCase） */
    public Map<String, Object> itemView(OrderItem item) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("itemId", item.getItemId());
        m.put("orderId", item.getOrderId());
        m.put("orderSn", item.getOrderSn());
        m.put("userId", item.getUserId());
        m.put("price", item.getPrice());
        m.put("quantity", item.getQuantity());
        m.put("productId", item.getProductId());
        m.put("productName", item.getProductName());
        m.put("productSn", item.getProductSn());
        m.put("picThumb", item.getPicThumb());
        m.put("skuId", item.getSkuId());
        m.put("skuData", parseSkuPairs(item.getSkuData()));
        m.put("deliveryQuantity", item.getDeliveryQuantity());
        m.put("productType", item.getProductType());
        m.put("isGift", item.getIsGift());
        m.put("shopId", item.getShopId());
        m.put("isPin", item.getIsPin());
        m.put("prepayPrice", item.getPrepayPrice());
        m.put("originPrice", item.getOriginPrice());
        m.put("extraSkuData", parseExtraSkuData(item.getExtraSkuData()));
        m.put("isSeckill", item.getIsSeckill());
        return m;
    }

    /** 对齐 PHP OrderStatusService::getAvailableActions（仅会员端关心的布尔项） */
    private Map<String, Object> availableActions(Order order) {
        boolean toPay = false;
        boolean cancelOrder = false;
        boolean delOrder = false;
        boolean rebuy = false;
        boolean toComment = false;
        boolean confirmReceipt = false;
        boolean toAftersales = false;
        int status = nvl(order.getOrderStatus());
        switch (status) {
            case 0 -> {
                toPay = true;
                cancelOrder = true;
            }
            case 1 -> {
                if (!Integer.valueOf(2).equals(order.getPayStatus())) cancelOrder = true;
                toAftersales = true;
            }
            case 2 -> {
                confirmReceipt = true;
                toAftersales = true;
            }
            case 5 -> {
                rebuy = true;
                toAftersales = true;
                toComment = nvl(order.getCommentStatus()) == 0;
            }
            case 3 -> {
                rebuy = true;
                delOrder = true;
            }
            case 4 -> delOrder = true;
            default -> {
            }
        }
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("toPay", toPay);
        a.put("cancelOrder", cancelOrder);
        a.put("delOrder", delOrder);
        a.put("rebuy", rebuy);
        a.put("toComment", toComment);
        a.put("confirmReceipt", confirmReceipt);
        a.put("toAftersales", toAftersales);
        return a;
    }

    /**
     * 订单项 sku_data：库中形如 {@code [{"sku_id":201,"sku_value":"米白色;M","sku_name":"颜色;尺码"}]}，
     * 拆成 uniapp 模板使用的 {@code [{name:"颜色",value:"米白色"},{name:"尺码",value:"M"}]}。
     */
    public static List<Map<String, Object>> parseSkuPairs(String raw) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (raw == null || raw.isBlank()) return out;
        try {
            Object parsed = JSON.readValue(raw, Object.class);
            if (!(parsed instanceof List<?> list)) return out;
            for (Object element : list) {
                if (!(element instanceof Map<?, ?> m)) continue;
                Object v = m.containsKey("value") ? m.get("value") : m.get("sku_value");
                Object n = m.containsKey("name") ? m.get("name") : m.get("sku_name");
                if (v != null) {
                    String[] values = String.valueOf(v).split(";");
                    String[] names = n == null ? new String[0] : String.valueOf(n).split(";");
                    for (int i = 0; i < values.length; i++) {
                        Map<String, Object> pair = new LinkedHashMap<>();
                        pair.put("name", i < names.length ? names[i] : "");
                        pair.put("value", values[i]);
                        out.add(pair);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    /** extra_sku_data 同 sku_data 做 camelCase 后返回列表 */
    public static Object parseExtraSkuData(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            return JSON.readValue(raw, Object.class);
        } catch (Exception e) {
            return List.of();
        }
    }

    /** 秒级时间戳 → yyyy-MM-dd HH:mm:ss；空值返回 null */
    public static String formatTime(Integer seconds) {
        if (seconds == null || seconds <= 0) return null;
        return DATE_TIME.format(Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()));
    }

    /** 解析 JSON 数组字符串为 List；空/非法返回空列表 */
    public static List<Object> parseJsonArray(String raw) {
        if (raw == null || raw.isBlank()) return new ArrayList<>();
        try {
            Object parsed = JSON.readValue(raw, Object.class);
            if (parsed instanceof List<?> list) return new ArrayList<>(list);
            if (parsed instanceof String s && !s.isBlank()) {
                Object once = JSON.readValue(s, Object.class);
                if (once instanceof List<?> l2) return new ArrayList<>(l2);
            }
        } catch (Exception ignored) {
        }
        return new ArrayList<>();
    }

    public static BigDecimal decimalOrZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static int nvl(Integer value) {
        return value == null ? -1 : value;
    }
}
