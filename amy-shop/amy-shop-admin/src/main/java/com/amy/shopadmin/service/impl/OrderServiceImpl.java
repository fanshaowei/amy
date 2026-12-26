package com.amy.shopadmin.service.impl;

import com.amy.shopadmin.common.ShopConfigStore;
import com.amy.shopadmin.domain.dto.AftersaleApplyDTO;
import com.amy.shopadmin.domain.dto.CartAddDTO;
import com.amy.shopadmin.domain.dto.CheckoutDTO;
import com.amy.shopadmin.domain.dto.OrderExportQueryDTO;
import com.amy.shopadmin.domain.entity.*;
import com.amy.shopadmin.mapper.*;
import com.amy.shopadmin.service.ICartService;
import com.amy.shopadmin.service.IOrderService;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.amy.shopadmin.mapper.UserInvoiceMapper;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 订单核心服务实现：对齐 Tigshop 的订单状态机与写库流程。
 *
 * <p>订单状态：order_status 0待确定/1待发货/2已发货/3已取消/5已完成；
 * shipping_status 0未发货/1已发货/2已收货；pay_status 0未支付/2已支付/4已退款。</p>
 *
 * @author amy
 */
@Service
@RequiredArgsConstructor
public class OrderServiceImpl extends ServiceImpl<OrderMapper, Order> implements IOrderService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ICartService cartService;
    private final OrderAmountDetailMapper orderAmountDetailMapper;
    private final OrderCouponDetailMapper orderCouponDetailMapper;
    private final OrderLogMapper orderLogMapper;
    private final OrderSplitLogMapper orderSplitLogMapper;
    private final PaylogMapper paylogMapper;
    private final CartMapper cartMapper;
    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;
    private final AftersalesMapper aftersalesMapper;
    private final AftersalesItemMapper aftersalesItemMapper;
    private final AftersalesLogMapper aftersalesLogMapper;
    private final UserAddressMapper userAddressMapper;
    private final UserInvoiceMapper userInvoiceMapper;
    private final UserMapper userMapper;
    private final LogisticsCompanyMapper logisticsCompanyMapper;
    private final ObjectMapper objectMapper;
    private final ShopConfigStore configStore;
    private final AdminUserMapper adminUserMapper;
    private final ShopMapper shopMapper;
    private final RegionMapper regionMapper;

    private static final DateTimeFormatter SN_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmm");
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Map<Integer, String> ORDER_STATUS_MAP = Map.of(
            0, "待支付", 1, "待发货", 2, "已发货", 3, "已取消", 4, "无效", 5, "已完成");
    private static final Map<Integer, String> PAY_STATUS_MAP = Map.of(
            0, "待支付", 1, "支付中", 2, "已支付", 3, "退款中", 4, "已退款");
    private static final Map<Integer, String> SHIPPING_STATUS_MAP = Map.of(
            0, "待发货", 1, "已发货", 2, "已收货", 3, "配送失败");

    // ==================== 查询 ====================

    @Override
    public IPage<Order> adminList(Page<Order> page, String keyword, Integer userId, Integer orderStatus,
                                  Integer payStatus, Integer shippingStatus, String mobile, String address,
                                  String email, String payCode, Integer logisticsId, Integer mark,
                                  Integer shopId, Integer vendorId, Integer addStartTime, Integer addEndTime,
                                  Integer isDel, String sortField, String sortOrder) {
        // 排序字段/方向白名单，避免动态 SQL 注入
        String sf = switch (sortField == null ? "" : sortField) {
            case "totalAmount" -> "total_amount";
            case "addTime" -> "add_time";
            default -> "order_id";
        };
        String so = "asc".equalsIgnoreCase(sortOrder) ? "asc" : "desc";
        IPage<Order> result = orderMapper.selectAdminOrderList(page, keyword, userId, orderStatus, payStatus,
                shippingStatus, mobile, address, email, payCode, logisticsId, mark, shopId, vendorId,
                addStartTime, addEndTime, isDel, sf, so);
        attachListMeta(result.getRecords());
        return result;
    }

    /** 列表补充商品项、会员与支付流水（对齐原版订单列表一行订单多商品展示） */
    private void attachListMeta(List<Order> rows) {
        if (rows == null || rows.isEmpty()) return;
        List<Integer> orderIds = rows.stream().map(Order::getOrderId).filter(Objects::nonNull).toList();
        Map<Integer, List<OrderItem>> itemsMap = orderMapper.selectOrderItemsByOrderIds(orderIds).stream()
                .collect(Collectors.groupingBy(OrderItem::getOrderId));
        List<Integer> userIds = rows.stream().map(Order::getUserId).filter(Objects::nonNull).distinct().toList();
        Map<Integer, User> userMap = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getUserId, u -> u, (a, b) -> a));
        Map<Integer, Paylog> paylogMap = new HashMap<>();
        for (Paylog p : paylogMapper.selectList(Wrappers.<Paylog>lambdaQuery()
                .in(Paylog::getOrderId, orderIds).eq(Paylog::getPayStatus, 1)
                .orderByAsc(Paylog::getPaylogId))) {
            // 对齐原版：仅展示 pay_status=1 且非线下支付（offline）的流水
            if (p.getPayCode() == null || "offline".equals(p.getPayCode())) continue;
            paylogMap.putIfAbsent(p.getOrderId(), p);
        }
        for (Order order : rows) {
            order.setItems(itemsMap.getOrDefault(order.getOrderId(), List.of()));
            User u = order.getUserId() == null ? null : userMap.get(order.getUserId());
            if (u != null) {
                Map<String, Object> user = new HashMap<>();
                user.put("userId", u.getUserId());
                user.put("username", u.getUsername());
                user.put("nickname", u.getNickname());
                order.setUser(user);
            }
            order.setPayLog(paylogMap.get(order.getOrderId()));
        }
    }

    @Override
    public boolean setMark(String ids, Integer mark) {
        if (ids == null || ids.isBlank()) return false;
        List<Integer> idList = new ArrayList<>();
        for (String s : ids.split(",")) {
            String t = s.trim();
            if (t.isEmpty()) continue;
            try {
                idList.add(Integer.valueOf(t));
            } catch (NumberFormatException ignored) {
                return false;
            }
        }
        if (idList.isEmpty()) return false;
        Order update = new Order();
        update.setMark(mark == null || mark < 0 ? 0 : mark);
        return orderMapper.update(update, Wrappers.<Order>lambdaUpdate().in(Order::getOrderId, idList)) > 0;
    }

    @Override
    public IPage<Order> userList(Page<Order> page, Integer userId, Integer orderStatus, Integer payStatus,
                                 Integer shippingStatus, String keyword, String sortField, String sortOrder) {
        return userList(page, userId, orderStatus, payStatus, shippingStatus, null, keyword, sortField, sortOrder);
    }

    @Override
    public IPage<Order> userList(Page<Order> page, Integer userId, Integer orderStatus, Integer payStatus,
                                 Integer shippingStatus, Integer commentStatus, String keyword,
                                 String sortField, String sortOrder) {
        return orderMapper.selectUserOrderList(page, userId, orderStatus, payStatus, shippingStatus,
                commentStatus, keyword, sortField, sortOrder);
    }

    @Override
    public Map<String, Object> detail(Integer orderId, Integer userId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || (userId != null && !Objects.equals(order.getUserId(), userId))) {
            return null;
        }
        Map<String, Object> result = new HashMap<>();
        result.put("order", order);
        result.put("items", orderMapper.selectOrderItems(orderId));
        result.put("amountDetail", orderAmountDetailMapper.selectList(
                Wrappers.<OrderAmountDetail>lambdaQuery().eq(OrderAmountDetail::getOrderId, orderId)));
        result.put("couponDetail", orderCouponDetailMapper.selectList(
                Wrappers.<OrderCouponDetail>lambdaQuery().eq(OrderCouponDetail::getOrderId, orderId)));
        result.put("logs", logs(orderId));
        return result;
    }

    @Override
    public Map<String, Integer> userOrderNum(Integer userId) {
        Map<String, Integer> map = orderMapper.countUserOrderStatus(userId);
        return map == null ? new HashMap<>() : map;
    }

    @Override
    public List<OrderLog> logs(Integer orderId) {
        return orderLogMapper.selectList(Wrappers.<OrderLog>lambdaQuery()
                .eq(OrderLog::getOrderId, orderId).orderByDesc(OrderLog::getLogTime));
    }

    @Override
    public void addLog(Integer orderId, String orderSn, String description, Integer adminId,
                       Integer userId, Integer shopId) {
        OrderLog log = new OrderLog();
        log.setOrderId(orderId);
        log.setOrderSn(orderSn == null ? "" : orderSn);
        log.setDescription(description);
        log.setAdminId(adminId == null ? 0 : adminId);
        log.setUserId(userId == null ? 0 : userId);
        log.setShopId(shopId == null ? 0 : shopId);
        log.setLogTime(now());
        orderLogMapper.insert(log);
    }

    /** 发货方式对应的物流公司名称：物流取快递公司名，自提/无需配送写固定文案 */
    private String resolveLogisticsName(Integer shippingMethod, Integer logisticsId) {
        if (shippingMethod != null && shippingMethod == 2) return "商家自提";
        if (shippingMethod != null && shippingMethod == 3) return "无需配送";
        if (logisticsId != null && logisticsId > 0) {
            LogisticsCompany company = logisticsCompanyMapper.selectById(logisticsId);
            if (company != null && company.getLogisticsName() != null) return company.getLogisticsName();
        }
        return "";
    }

    // ==================== 结算 / 下单 ====================

    @Override
    public Map<String, Object> checkout(Integer userId, CheckoutDTO dto) {
        List<Map<String, Object>> carts = cartMapper.selectCartListGroupByShop(userId, 1);
        if (carts == null || carts.isEmpty()) {
            throw new IllegalStateException("您还未选择商品！");
        }
        Map<String, Object> result = new HashMap<>();
        result.put("cart_list", carts);
        result.put("total", calcTotals(carts, dto));
        result.put("address_list", userAddressMapper.selectList(
                Wrappers.<UserAddress>lambdaQuery().eq(UserAddress::getUserId, userId)));
        result.put("available_payment_type", availablePaymentTypes());
        result.put("available_shipping_type", availableShippingTypes());
        result.put("item", dto);
        result.put("flow_type", dto.getFlowType() == null ? 1 : dto.getFlowType());
        return result;
    }

    @Override
    public Map<String, Object> recalcAmount(Integer userId, CheckoutDTO dto) {
        List<Map<String, Object>> carts = cartMapper.selectCartListGroupByShop(userId, 1);
        Map<String, Object> result = new HashMap<>();
        result.put("cart_list", carts);
        result.put("total", calcTotals(carts, dto));
        return result;
    }

    @Override
    public List<Map<String, Object>> checkoutGuestPaymentTypes() {
        return availablePaymentTypes();
    }

    @Override
    public List<Map<String, Object>> checkoutGuestShippingTypes() {
        return availableShippingTypes();
    }

    @Override
    public Map<String, Object> lastInvoice(Integer userId) {
        UserInvoice invoice = userInvoiceMapper.selectOne(Wrappers.<UserInvoice>lambdaQuery()
                .eq(UserInvoice::getUserId, userId).orderByDesc(UserInvoice::getAddTime).last("limit 1"));
        Map<String, Object> result = new HashMap<>();
        result.put("invoice", invoice);
        return result;
    }

    /** 计算金额：商品总价 - 优惠 - 积分 - 余额 + 运费；返回各金额字段（对齐 order.total_amount 结构） */
    private Map<String, Object> calcTotals(List<Map<String, Object>> carts, CheckoutDTO dto) {
        BigDecimal productAmount = BigDecimal.ZERO;
        BigDecimal shippingFee = BigDecimal.ZERO;
        int totalQty = 0;
        for (Map<String, Object> c : carts) {
            BigDecimal price = finalPrice(c);
            int qty = toInt(c.get("quantity"));
            productAmount = productAmount.add(price.multiply(BigDecimal.valueOf(qty)));
            totalQty += qty;
            // 免邮商品不收运费；否则按固定运费（运费模板的复杂阶梯计价在结算页按店铺汇总时计算）
            Object free = c.get("free_shipping");
            if (free == null || toInt(free) == 0) {
                Object fixed = c.get("fixed_shipping_fee");
                if (fixed != null) shippingFee = shippingFee.add(new BigDecimal(fixed.toString()));
            }
        }
        BigDecimal couponAmount = BigDecimal.ZERO;
        if (dto.getUseCouponIds() != null && !dto.getUseCouponIds().isEmpty()) {
            // 优惠券金额由券配置决定，P4营销模块补全券面额；此处按用户所选券从 user_coupon 读取
            couponAmount = sumCouponAmount(dto.getUseCouponIds());
        }
        BigDecimal pointsAmount = BigDecimal.ZERO;
        if (dto.getUsePoint() != null && dto.getUsePoint() > 0) {
            // 积分按配置比例折算，默认 100 积分 = 1 元
            pointsAmount = BigDecimal.valueOf(dto.getUsePoint()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        }
        BigDecimal balance = dto.getUseBalance() == null ? BigDecimal.ZERO : dto.getUseBalance();
        BigDecimal totalAmount = productAmount.add(shippingFee).subtract(couponAmount).subtract(pointsAmount).subtract(balance);
        if (totalAmount.compareTo(BigDecimal.ZERO) < 0) totalAmount = BigDecimal.ZERO;

        Map<String, Object> total = new HashMap<>();
        total.put("product_amount", productAmount);
        total.put("shipping_fee", shippingFee);
        total.put("coupon_amount", couponAmount);
        total.put("points_amount", pointsAmount);
        total.put("balance", balance);
        total.put("discount_amount", BigDecimal.ZERO);
        total.put("total_amount", totalAmount);
        total.put("paid_amount", balance.add(pointsAmount));
        total.put("unpaid_amount", totalAmount.subtract(balance).subtract(pointsAmount).max(BigDecimal.ZERO));
        total.put("checked_count", totalQty);
        return total;
    }

    /** 购物车项最终单价：SKU价优先，促销价次之，否则商品价 */
    private BigDecimal finalPrice(Map<String, Object> c) {
        Object skuPrice = c.get("sku_price");
        if (skuPrice != null && new BigDecimal(skuPrice.toString()).compareTo(BigDecimal.ZERO) > 0) {
            return new BigDecimal(skuPrice.toString());
        }
        Object isPromote = c.get("is_promote");
        Object promotePrice = c.get("promote_price");
        int now = now();
        if (isPromote != null && toInt(isPromote) == 1 && promotePrice != null
                && new BigDecimal(promotePrice.toString()).compareTo(BigDecimal.ZERO) > 0) {
            Integer start = toInt(c.get("promote_start_date"));
            Integer end = toInt(c.get("promote_end_date"));
            if ((start == null || start == 0 || now >= start) && (end == null || end == 0 || now <= end)) {
                return new BigDecimal(promotePrice.toString());
            }
        }
        Object price = c.get("product_price");
        return price == null ? BigDecimal.ZERO : new BigDecimal(price.toString());
    }

    /** 优惠券金额（从 user_coupon 读取券面额；表结构在P4，缺失时返回0） */
    private BigDecimal sumCouponAmount(List<Integer> couponIds) {
        // P4 营销模块实现 user_coupon 后补全，此处保持接口可用
        return BigDecimal.ZERO;
    }

    private List<Map<String, Object>> availablePaymentTypes() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(Map.of("code", "wechat", "name", "微信支付", "type_id", 1));
        list.add(Map.of("code", "alipay", "name", "支付宝", "type_id", 1));
        list.add(Map.of("code", "offline", "name", "线下支付", "type_id", 3));
        return list;
    }

    private List<Map<String, Object>> availableShippingTypes() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(Map.of("id", 1, "name", "物流配送"));
        list.add(Map.of("id", 2, "name", "商家自提"));
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submit(Integer userId, CheckoutDTO dto) {
        List<Map<String, Object>> carts = cartMapper.selectCartListGroupByShop(userId, 1);
        if (carts == null || carts.isEmpty()) {
            throw new IllegalStateException("购物车不存在此商品");
        }
        Map<String, Object> total = calcTotals(carts, dto);

        // 校验库存 + 上下架
        for (Map<String, Object> c : carts) {
            if (toInt(c.get("product_status")) == 0) {
                throw new IllegalStateException(String.valueOf(c.get("product_name")) + " 商品已下架");
            }
            int qty = toInt(c.get("quantity"));
            int stock = stockOf(c);
            if (stock < qty) {
                throw new IllegalStateException(String.valueOf(c.get("product_name")) + " 商品库存不足");
            }
        }

        // 收货地址
        UserAddress addr = loadAddress(userId, dto.getAddressId());
        if (addr == null) throw new IllegalStateException("请选择收货地址");

        // 生成订单主表
        Order order = new Order();
        order.setOrderSn(generateOrderSn());
        order.setUserId(userId);
        order.setOrderStatus(0);          // 待支付
        order.setShippingStatus(0);       // 未发货
        order.setPayStatus(0);            // 未支付
        order.setAddTime(now());
        order.setConsignee(addr.getConsignee());
        order.setAddress(addr.getAddress() == null ? "" : addr.getAddress());
        order.setRegionIds(addr.getRegionIds() == null ? "" : addr.getRegionIds());
        order.setRegionNames(addr.getRegionNames() == null ? "" : addr.getRegionNames());
        order.setMobile(addr.getMobile());
        order.setEmail(addr.getEmail() == null ? "" : addr.getEmail());
        order.setBuyerNote(dto.getBuyerNote() == null ? "" : dto.getBuyerNote());
        order.setPayTypeId(dto.getPayTypeId() == null ? 1 : dto.getPayTypeId());
        order.setUsePoints(dto.getUsePoint() == null ? 0 : dto.getUsePoint());
        order.setShopId(firstShopId(carts));
        order.setIsDel(0);
        order.setOrderType(dto.getFlowType() == null ? 1 : dto.getFlowType());
        order.setTotalAmount((BigDecimal) total.get("total_amount"));
        order.setProductAmount((BigDecimal) total.get("product_amount"));
        order.setCouponAmount((BigDecimal) total.get("coupon_amount"));
        order.setPointsAmount((BigDecimal) total.get("points_amount"));
        order.setBalance((BigDecimal) total.get("balance"));
        order.setShippingFee((BigDecimal) total.get("shipping_fee"));
        order.setPaidAmount((BigDecimal) total.get("paid_amount"));
        order.setUnpaidAmount((BigDecimal) total.get("unpaid_amount"));
        order.setOrderSource("H5");
        order.setOrderExtension("");
        order.setInvoiceData(toJson(dto.getInvoiceData()));
        orderMapper.insert(order);

        // 订单项 + 扣库存 + 加销量
        List<Integer> cartIds = new ArrayList<>();
        for (Map<String, Object> c : carts) {
            OrderItem item = new OrderItem();
            item.setOrderId(order.getOrderId());
            item.setOrderSn(order.getOrderSn());
            item.setUserId(userId);
            item.setPrice(finalPrice(c));
            item.setQuantity(toInt(c.get("quantity")));
            item.setProductId(toInt(c.get("product_id")));
            item.setProductName(String.valueOf(c.get("product_name")));
            item.setProductSn(String.valueOf(c.getOrDefault("product_sn", "")));
            item.setPicThumb(String.valueOf(c.getOrDefault("pic_thumb", "")));
            item.setSkuId(toInt(c.get("sku_id")));
            item.setSkuData(String.valueOf(c.getOrDefault("sku_data", "")));
            item.setExtraSkuData(String.valueOf(c.getOrDefault("extra_sku_data", "")));
            item.setProductType(toInt(c.get("product_type")) == 0 ? 1 : toInt(c.get("product_type")));
            item.setShopId(toInt(c.get("shop_id")));
            item.setOriginPrice(finalPrice(c));
            item.setVendorId(toInt(c.get("vendor_id")));
            orderItemMapper.insert(item);

            int qty = toInt(c.get("quantity"));
            Integer skuId = (Integer) c.get("sku_id");
            if (skuId != null && skuId > 0) {
                productSkuMapper.update(null, Wrappers.<ProductSku>lambdaUpdate()
                        .eq(ProductSku::getSkuId, skuId)
                        .setSql("sku_stock = sku_stock - " + qty));
            } else {
                productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                        .eq(Product::getProductId, item.getProductId())
                        .setSql("product_stock = product_stock - " + qty)
                        .setSql("virtual_sales = virtual_sales + " + qty));
            }
            cartIds.add(toInt(c.get("cart_id")));
        }

        // 金额明细（按店铺）
        Map<Integer, Map<String, Object>> byShop = new LinkedHashMap<>();
        for (Map<String, Object> c : carts) {
            int shopId = toInt(c.get("shop_id"));
            byShop.computeIfAbsent(shopId, k -> new HashMap<>());
        }
        byShop.forEach((shopId, ignored) -> {
            OrderAmountDetail d = new OrderAmountDetail();
            d.setOrderId(order.getOrderId());
            d.setShopId(shopId);
            d.setShippingFee((BigDecimal) total.get("shipping_fee"));
            d.setDiscountAmount((BigDecimal) total.get("discount_amount"));
            d.setCouponAmount((BigDecimal) total.get("coupon_amount"));
            orderAmountDetailMapper.insert(d);
        });

        // 清除已下单购物车项
        if (!cartIds.isEmpty()) cartMapper.deleteBatchIds(cartIds);

        // 订单日志
        addLog(order.getOrderId(), order.getOrderSn(), "会员提交订单", null, userId, order.getShopId());

        Map<String, Object> result = new HashMap<>();
        result.put("order_id", order.getOrderId());
        result.put("order_sn", order.getOrderSn());
        result.put("unpaid_amount", order.getUnpaidAmount());
        result.put("return_type", order.getUnpaidAmount().compareTo(BigDecimal.ZERO) > 0 ? 1 : 2);
        return result;
    }

    // ==================== 支付 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createPay(Integer userId, Integer orderId, String payCode) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || (userId != null && !Objects.equals(order.getUserId(), userId))) {
            throw new IllegalStateException("订单不存在");
        }
        if (order.getPayStatus() != null && order.getPayStatus() >= 2) {
            throw new IllegalStateException("订单已支付");
        }
        if (payCode == null || payCode.isEmpty()) throw new IllegalStateException("未选择支付方式");

        Paylog log = new Paylog();
        log.setPaySn(generatePaySn());
        log.setPayName(payName(payCode));
        log.setOrderId(orderId);
        log.setOrderSn(order.getOrderSn());
        log.setOrderAmount(order.getTotalAmount());
        log.setOrderType(0);
        log.setPayAmount(order.getUnpaidAmount());
        log.setPayStatus(0);
        log.setPayCode(payCode);
        log.setAddTime(now());
        log.setNotifyData("");
        paylogMapper.insert(log);

        Map<String, Object> result = new HashMap<>();
        result.put("order_id", orderId);
        result.put("order_sn", order.getOrderSn());
        result.put("pay_sn", log.getPaySn());
        result.put("paylog_id", log.getPaylogId());
        result.put("order_amount", order.getUnpaidAmount());
        // 真实支付渠道SDK（微信/支付宝等）按配置在P2集成点接入；线下支付直接返回待支付参数
        result.put("pay_info", Map.of(
                "pay_code", payCode,
                "pay_sn", log.getPaySn(),
                "amount", order.getUnpaidAmount().toPlainString(),
                "mode", payCode.equals("offline") ? "offline" : "sdk_required"));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean payNotify(String paySn, String transactionId, String payCode, String notifyData) {
        Paylog log = paylogMapper.selectOne(Wrappers.<Paylog>lambdaQuery().eq(Paylog::getPaySn, paySn));
        if (log == null) return false;
        if (log.getPayStatus() != null && log.getPayStatus() >= 1) {
            return true; // 幂等：已处理
        }
        log.setPayStatus(1);
        log.setTransactionId(transactionId == null ? "" : transactionId);
        log.setNotifyData(notifyData == null ? "" : notifyData);
        paylogMapper.updateById(log);

        Order order = orderMapper.selectById(log.getOrderId());
        if (order != null && (order.getPayStatus() == null || order.getPayStatus() < 2)) {
            BigDecimal paid = order.getPaidAmount() == null ? BigDecimal.ZERO : order.getPaidAmount();
            BigDecimal online = order.getOnlinePaidAmount() == null ? BigDecimal.ZERO : order.getOnlinePaidAmount();
            BigDecimal payAmount = log.getPayAmount() == null ? BigDecimal.ZERO : log.getPayAmount();
            order.setPayStatus(2);               // 已支付
            order.setPayTime(now());
            order.setOrderStatus(1);             // 待发货
            order.setPaidAmount(paid.add(payAmount));
            order.setOnlinePaidAmount(online.add(payAmount));
            order.setUnpaidAmount(BigDecimal.ZERO);
            order.setOutTradeNo(transactionId == null ? "" : transactionId);
            orderMapper.updateById(order);
            addLog(order.getOrderId(), order.getOrderSn(), "订单支付成功", null, null, order.getShopId());
        }
        return true;
    }

    @Override
    public Map<String, Object> payInfo(Integer userId, Integer orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || (userId != null && !Objects.equals(order.getUserId(), userId))) return null;
        Map<String, Object> result = new HashMap<>();
        result.put("order", order);
        result.put("pay_logs", payLogs(orderId));
        result.put("pay_status", order.getPayStatus());
        return result;
    }

    @Override
    public Integer payStatus(Integer orderId) {
        Order order = orderMapper.selectById(orderId);
        return order == null ? null : order.getPayStatus();
    }

    @Override
    public List<Paylog> payLogs(Integer orderId) {
        return paylogMapper.selectList(Wrappers.<Paylog>lambdaQuery()
                .eq(Paylog::getOrderId, orderId).orderByDesc(Paylog::getAddTime));
    }

    @Override
    public boolean setPaid(Integer orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) return false;
        order.setPayStatus(2);
        order.setPayTime(now());
        order.setOrderStatus(1);
        BigDecimal paid = order.getPaidAmount() == null ? BigDecimal.ZERO : order.getPaidAmount();
        BigDecimal payAmount = order.getUnpaidAmount() == null ? BigDecimal.ZERO : order.getUnpaidAmount();
        order.setPaidAmount(paid.add(payAmount));
        order.setOfflinePaidAmount((order.getOfflinePaidAmount() == null ? BigDecimal.ZERO : order.getOfflinePaidAmount()).add(payAmount));
        order.setUnpaidAmount(BigDecimal.ZERO);
        orderMapper.updateById(order);
        addLog(orderId, order.getOrderSn(), "后台设置订单已支付", null, null, order.getShopId());
        return true;
    }

    // ==================== 履约 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deliver(Integer orderId, Integer shippingMethod, Integer logisticsId, String trackingNo, String adminNote) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || order.getOrderStatus() == null || order.getOrderStatus() != 1
                || (order.getShippingStatus() != null && order.getShippingStatus() != 0)) {
            throw new IllegalStateException("订单状态不允许发货");
        }
        if (order.getPayStatus() != null && order.getPayStatus() >= 3) {
            throw new IllegalStateException("订单退款处理中或已退款，不允许发货");
        }
        order.setShippingStatus(1);          // 已发货
        order.setOrderStatus(2);             // 已发货
        order.setShippingMethod(shippingMethod == null ? 1 : shippingMethod);
        order.setLogisticsId(logisticsId == null ? 0 : logisticsId);
        order.setLogisticsName(resolveLogisticsName(order.getShippingMethod(), order.getLogisticsId()));
        order.setTrackingNo(trackingNo == null ? "" : trackingNo);
        order.setShippingTime(now());
        if (adminNote != null && !adminNote.isEmpty()) order.setAdminNote(adminNote);
        orderMapper.updateById(order);
        addLog(orderId, order.getOrderSn(), "订单发货，运单号：" + order.getTrackingNo(), null, null, order.getShopId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmReceipt(Integer orderId, Integer userId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || (userId != null && !Objects.equals(order.getUserId(), userId))) return false;
        if (order.getShippingStatus() == null || order.getShippingStatus() < 1) {
            throw new IllegalStateException("订单未发货，不能确认收货");
        }
        order.setShippingStatus(2);          // 已收货
        order.setOrderStatus(5);             // 已完成
        order.setReceivedTime(now());
        orderMapper.updateById(order);
        addLog(orderId, order.getOrderSn(), "确认收货", null, userId, order.getShopId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelOrder(Integer orderId, Integer userId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || (userId != null && !Objects.equals(order.getUserId(), userId))) return false;
        if (order.getOrderStatus() != null && order.getOrderStatus() >= 2) {
            throw new IllegalStateException("订单状态不允许取消");
        }
        // 已支付订单取消需回退库存
        if (order.getPayStatus() != null && order.getPayStatus() >= 2) {
            restoreStock(orderId);
        }
        order.setOrderStatus(3);             // 已取消
        orderMapper.updateById(order);
        addLog(orderId, order.getOrderSn(), "取消订单", null, userId, order.getShopId());
        return true;
    }

    @Override
    public Map<String, Object> buyAgain(Integer orderId, Integer userId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || userId == null || !Objects.equals(order.getUserId(), userId)
                || (order.getIsDel() != null && order.getIsDel() == 1)) {
            throw new IllegalStateException("订单不存在");
        }
        List<OrderItem> items = orderItemMapper.selectList(
                Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, orderId));
        if (items.isEmpty()) {
            throw new IllegalStateException("订单商品不存在");
        }
        // 逐项复用购物车加购逻辑（库存/上下架/限购校验均在其中）；单项失败不阻塞其它商品。
        // 这里故意不整体加 @Transactional：子方法 addToCart 自身带事务，若在外部事务里 catch 异常
        // 会把整个事务标记 rollback-only，最终提交时报 UnexpectedRollbackException。
        int added = 0;
        List<String> warnings = new ArrayList<>();
        for (OrderItem item : items) {
            if (item.getIsGift() != null && item.getIsGift() == 1) continue;
            if (item.getProductType() != null && item.getProductType() == 3) continue;
            if (item.getProductId() == null || item.getProductId() <= 0) continue;
            CartAddDTO dto = new CartAddDTO();
            dto.setId(item.getProductId());
            dto.setSkuId(item.getSkuId() == null ? 0 : item.getSkuId());
            dto.setNumber(item.getQuantity() == null || item.getQuantity() < 1 ? 1 : item.getQuantity());
            dto.setType(1);
            try {
                cartService.addToCart(userId, dto);
                added++;
            } catch (IllegalStateException | IllegalArgumentException e) {
                String name = item.getProductName() == null ? "订单商品" : item.getProductName();
                warnings.add(name + "：" + e.getMessage());
            }
        }
        if (added == 0) {
            throw new IllegalStateException(warnings.isEmpty() ? "订单商品不存在" : warnings.get(0));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", added);
        result.put("warnings", warnings);
        return result;
    }

    @Override
    public boolean delOrder(Integer orderId, Integer userId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || (userId != null && !Objects.equals(order.getUserId(), userId))) return false;
        Order update = new Order();
        update.setOrderId(orderId);
        update.setIsDel(1);
        return orderMapper.updateById(update) > 0;
    }

    @Override
    public boolean modifyMoney(Integer orderId, BigDecimal shippingFee, BigDecimal invoiceFee,
                               BigDecimal serviceFee, BigDecimal discountAmount) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) return false;
        BigDecimal newTotal = order.getProductAmount()
                .add(shippingFee == null ? BigDecimal.ZERO : shippingFee)
                .add(invoiceFee == null ? BigDecimal.ZERO : invoiceFee)
                .add(serviceFee == null ? BigDecimal.ZERO : serviceFee)
                .subtract(discountAmount == null ? BigDecimal.ZERO : discountAmount)
                .subtract(order.getCouponAmount() == null ? BigDecimal.ZERO : order.getCouponAmount())
                .subtract(order.getPointsAmount() == null ? BigDecimal.ZERO : order.getPointsAmount());
        if (newTotal.compareTo(BigDecimal.ZERO) < 0) newTotal = BigDecimal.ZERO;
        order.setShippingFee(shippingFee == null ? BigDecimal.ZERO : shippingFee);
        order.setInvoiceFee(invoiceFee == null ? BigDecimal.ZERO : invoiceFee);
        order.setServiceFee(serviceFee == null ? BigDecimal.ZERO : serviceFee);
        order.setDiscountAmount(discountAmount == null ? BigDecimal.ZERO : discountAmount);
        order.setTotalAmount(newTotal);
        BigDecimal paid = order.getPaidAmount() == null ? BigDecimal.ZERO : order.getPaidAmount();
        order.setUnpaidAmount(newTotal.subtract(paid).max(BigDecimal.ZERO));
        orderMapper.updateById(order);
        addLog(orderId, order.getOrderSn(), "修改订单金额，现总价：" + newTotal, null, null, order.getShopId());
        return true;
    }

    @Override
    public boolean modifyConsignee(Integer orderId, String consignee, String mobile, String address) {
        Order update = new Order();
        update.setOrderId(orderId);
        update.setConsignee(consignee);
        update.setMobile(mobile);
        update.setAddress(address);
        int n = orderMapper.updateById(update);
        if (n > 0) {
            Order o = orderMapper.selectById(orderId);
            addLog(orderId, o.getOrderSn(), "修改收货人信息", null, null, o.getShopId());
        }
        return n > 0;
    }

    @Override
    public boolean modifyShipping(Integer orderId, Integer logisticsId, String trackingNo) {
        Order update = new Order();
        update.setOrderId(orderId);
        update.setLogisticsId(logisticsId);
        update.setTrackingNo(trackingNo);
        if (logisticsId != null) {
            update.setLogisticsName(resolveLogisticsName(1, logisticsId));
        }
        int n = orderMapper.updateById(update);
        if (n > 0) {
            Order o = orderMapper.selectById(orderId);
            addLog(orderId, o.getOrderSn(), "修改配送信息", null, null, o.getShopId());
        }
        return n > 0;
    }

    @Override
    public boolean setConfirm(Integer orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) return false;
        order.setOrderStatus(1);
        orderMapper.updateById(order);
        addLog(orderId, order.getOrderSn(), "设置订单已确认", null, null, order.getShopId());
        return true;
    }

    @Override
    public boolean setAdminNote(Integer orderId, String adminNote) {
        Order update = new Order();
        update.setOrderId(orderId);
        update.setAdminNote(adminNote);
        return orderMapper.updateById(update) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean splitStoreOrder(Integer orderId) {
        Order parent = orderMapper.selectById(orderId);
        if (parent == null || (parent.getIsStoreSplited() != null && parent.getIsStoreSplited() == 1)) return false;
        List<OrderItem> items = orderMapper.selectOrderItems(orderId);
        // 按店铺分组
        Map<Integer, List<OrderItem>> byShop = new LinkedHashMap<>();
        for (OrderItem item : items) {
            byShop.computeIfAbsent(item.getShopId() == null ? 0 : item.getShopId(), k -> new ArrayList<>()).add(item);
        }
        if (byShop.size() <= 1) return false; // 单店铺无需拆单
        for (Map.Entry<Integer, List<OrderItem>> entry : byShop.entrySet()) {
            Order sub = new Order();
            sub.setOrderSn(generateOrderSn());
            sub.setUserId(parent.getUserId());
            sub.setParentOrderId(orderId);
            sub.setParentOrderSn(parent.getOrderSn());
            sub.setOrderStatus(parent.getOrderStatus());
            sub.setShippingStatus(parent.getShippingStatus());
            sub.setPayStatus(parent.getPayStatus());
            sub.setAddTime(now());
            sub.setConsignee(parent.getConsignee());
            sub.setAddress(parent.getAddress() == null ? "" : parent.getAddress());
            sub.setRegionIds(parent.getRegionIds() == null ? "" : parent.getRegionIds());
            sub.setRegionNames(parent.getRegionNames() == null ? "" : parent.getRegionNames());
            sub.setOrderExtension("");
            sub.setOrderSource(parent.getOrderSource() == null ? "H5" : parent.getOrderSource());
            sub.setMobile(parent.getMobile());
            sub.setShopId(entry.getKey());
            sub.setIsDel(0);
            sub.setOrderType(parent.getOrderType());
            BigDecimal subAmount = BigDecimal.ZERO;
            for (OrderItem item : entry.getValue()) {
                subAmount = subAmount.add(item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            }
            sub.setProductAmount(subAmount);
            sub.setTotalAmount(subAmount);
            sub.setUnpaidAmount(parent.getPayStatus() >= 2 ? BigDecimal.ZERO : subAmount);
            orderMapper.insert(sub);
            for (OrderItem item : entry.getValue()) {
                OrderItem update = new OrderItem();
                update.setItemId(item.getItemId());
                update.setOrderId(sub.getOrderId());
                update.setOrderSn(sub.getOrderSn());
                orderItemMapper.updateById(update);
            }
            OrderSplitLog splitLog = new OrderSplitLog();
            splitLog.setParentOrderId(orderId);
            splitLog.setOrderId(sub.getOrderId());
            splitLog.setSplitTime(now());
            splitLog.setParentOrderData(toJson(parent));
            orderSplitLogMapper.insert(splitLog);
        }
        Order p = new Order();
        p.setOrderId(orderId);
        p.setIsStoreSplited(1);
        orderMapper.updateById(p);
        addLog(orderId, parent.getOrderSn(), "订单按店铺拆分", null, null, parent.getShopId());
        return true;
    }

    /** 取消已支付订单时回退库存 */
    private void restoreStock(Integer orderId) {
        List<OrderItem> items = orderMapper.selectOrderItems(orderId);
        for (OrderItem item : items) {
            int qty = item.getQuantity() == null ? 0 : item.getQuantity();
            if (item.getSkuId() != null && item.getSkuId() > 0) {
                productSkuMapper.update(null, Wrappers.<ProductSku>lambdaUpdate()
                        .eq(ProductSku::getSkuId, item.getSkuId())
                        .setSql("sku_stock = sku_stock + " + qty));
            } else {
                productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                        .eq(Product::getProductId, item.getProductId())
                        .setSql("product_stock = product_stock + " + qty));
            }
        }
    }

    // ==================== 售后 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean applyAftersale(Integer userId, AftersaleApplyDTO dto) {
        Order order = orderMapper.selectById(dto.getOrderId());
        if (order == null || !Objects.equals(order.getUserId(), userId)) {
            throw new IllegalStateException("订单不存在");
        }
        if (order.getOrderStatus() == null || order.getOrderStatus() < 1) {
            throw new IllegalStateException("订单未发货，不能申请售后");
        }
        Aftersales as = new Aftersales();
        as.setAftersaleType(dto.getAftersaleType() == null ? 1 : dto.getAftersaleType());
        as.setStatus(1);                     // 审核中
        as.setPics(toJson(dto.getPics()));
        as.setDescription(dto.getDescription() == null ? "" : dto.getDescription());
        as.setAftersaleReason(dto.getAftersaleReason() == null ? "" : dto.getAftersaleReason());
        as.setAddTime(now());
        as.setAftersalesSn(generateAftersaleSn());
        as.setOrderId(dto.getOrderId());
        as.setUserId(userId);
        as.setRefundAmount(dto.getRefundAmount() == null ? BigDecimal.ZERO : dto.getRefundAmount());
        as.setShopId(order.getShopId() == null ? 0 : order.getShopId());
        as.setVendorId(order.getVendorId());
        aftersalesMapper.insert(as);

        if (dto.getItems() != null) {
            for (Map<String, Object> item : dto.getItems()) {
                AftersalesItem ai = new AftersalesItem();
                ai.setAftersaleId(as.getAftersaleId());
                ai.setOrderItemId(toInt(item.get("order_item_id")));
                ai.setNumber(toInt(item.get("number")) == 0 ? 1 : toInt(item.get("number")));
                aftersalesItemMapper.insert(ai);
            }
        }
        AftersalesLog log = new AftersalesLog();
        log.setAftersaleId(as.getAftersaleId());
        log.setLogInfo("会员提交售后申请：" + as.getAftersaleReason());
        log.setAddTime(now());
        log.setUserName(String.valueOf(userId));
        aftersalesLogMapper.insert(log);
        return true;
    }

    @Override
    public Map<String, Object> aftersaleDetail(Integer aftersaleId, Integer userId) {
        Aftersales as = aftersalesMapper.selectById(aftersaleId);
        if (as == null || (userId != null && !Objects.equals(as.getUserId(), userId))) return null;
        Map<String, Object> result = new HashMap<>();
        result.put("aftersale", as);
        List<AftersalesItem> items = aftersalesItemMapper.selectList(
                Wrappers.<AftersalesItem>lambdaQuery().eq(AftersalesItem::getAftersaleId, aftersaleId));
        result.put("items", items);
        // 售后商品项关联订单项，供详情展示商品图片、名称、价格与购买数量
        List<Integer> orderItemIds = items.stream()
                .map(AftersalesItem::getOrderItemId)
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();
        List<OrderItem> orderItems = orderItemIds.isEmpty()
                ? List.of()
                : orderItemMapper.selectBatchIds(orderItemIds);
        result.put("orderItems", orderItems);
        result.put("logs", aftersalesLogMapper.selectList(
                Wrappers.<AftersalesLog>lambdaQuery().eq(AftersalesLog::getAftersaleId, aftersaleId)
                        .orderByDesc(AftersalesLog::getAddTime)
                        .orderByDesc(AftersalesLog::getLogId)));
        Order order = orderMapper.selectById(as.getOrderId());
        result.put("order", order);
        return result;
    }

    @Override
    public IPage<Aftersales> aftersaleList(Page<Aftersales> page, Integer userId, Integer status, Integer shopId) {
        return aftersaleList(page, userId, status, shopId, null, null, null, null);
    }

    @Override
    public IPage<Aftersales> aftersaleList(Page<Aftersales> page, Integer userId, Integer status, Integer shopId,
                                           Integer aftersaleType, String keyword, String sortField, String sortOrder) {
        // 订单号关键词：原版按订单号模糊检索，先查订单 id 再过滤售后
        List<Integer> orderIdsByKeyword = null;
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim();
            List<Order> matched = orderMapper.selectList(Wrappers.<Order>lambdaQuery()
                    .like(Order::getOrderSn, kw)
                    .select(Order::getOrderId));
            orderIdsByKeyword = matched.stream().map(Order::getOrderId).filter(Objects::nonNull).toList();
            if (orderIdsByKeyword.isEmpty()) {
                // 无匹配订单：返回空页，避免 SQL in () 报错
                page.setTotal(0);
                return page;
            }
        }
        final List<Integer> orderIds = orderIdsByKeyword;
        // 排序字段白名单，默认按申请时间倒序
        String sf = sortField == null ? "" : sortField;
        boolean asc = "asc".equalsIgnoreCase(sortOrder);
        var query = Wrappers.<Aftersales>lambdaQuery()
                .eq(userId != null && userId > 0, Aftersales::getUserId, userId)
                .eq(status != null && status > 0, Aftersales::getStatus, status)
                .eq(shopId != null && shopId > 0, Aftersales::getShopId, shopId)
                .eq(aftersaleType != null && aftersaleType > 0, Aftersales::getAftersaleType, aftersaleType)
                .in(orderIds != null, Aftersales::getOrderId, orderIds == null ? List.of() : orderIds);
        switch (sf) {
            case "orderId" -> query.orderBy(true, asc, Aftersales::getOrderId);
            case "aftersaleId" -> query.orderBy(true, asc, Aftersales::getAftersaleId);
            case "status" -> query.orderBy(true, asc, Aftersales::getStatus);
            default -> query.orderBy(true, asc, Aftersales::getAddTime);
        }
        IPage<Aftersales> result = aftersalesMapper.selectPage(page, query);
        attachAftersaleListMeta(result.getRecords());
        return result;
    }

    /** 售后列表补充订单编号/发货时间、申请人昵称与商品项（对齐原版卡片列表） */
    private void attachAftersaleListMeta(List<Aftersales> rows) {
        if (rows == null || rows.isEmpty()) return;
        List<Integer> aftersaleIds = rows.stream().map(Aftersales::getAftersaleId)
                .filter(Objects::nonNull).distinct().toList();
        List<Integer> orderIds = rows.stream().map(Aftersales::getOrderId)
                .filter(Objects::nonNull).distinct().toList();
        List<Integer> userIds = rows.stream().map(Aftersales::getUserId)
                .filter(Objects::nonNull).distinct().toList();

        Map<Integer, Order> orderMap = orderIds.isEmpty() ? Map.of()
                : orderMapper.selectBatchIds(orderIds).stream()
                .collect(Collectors.toMap(Order::getOrderId, o -> o, (a, b) -> a));
        Map<Integer, User> userMap = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getUserId, u -> u, (a, b) -> a));

        List<AftersalesItem> asItems = aftersaleIds.isEmpty() ? List.of()
                : aftersalesItemMapper.selectList(Wrappers.<AftersalesItem>lambdaQuery()
                .in(AftersalesItem::getAftersaleId, aftersaleIds));
        List<Integer> orderItemIds = asItems.stream().map(AftersalesItem::getOrderItemId)
                .filter(id -> id != null && id > 0).distinct().toList();
        Map<Integer, OrderItem> orderItemMap = orderItemIds.isEmpty() ? Map.of()
                : orderItemMapper.selectBatchIds(orderItemIds).stream()
                .collect(Collectors.toMap(OrderItem::getItemId, i -> i, (a, b) -> a));
        Map<Integer, List<Map<String, Object>>> itemsByAs = new HashMap<>();
        for (AftersalesItem asItem : asItems) {
            OrderItem oi = asItem.getOrderItemId() == null ? null : orderItemMap.get(asItem.getOrderItemId());
            Map<String, Object> card = new HashMap<>();
            card.put("aftersalesItemId", asItem.getAftersalesItemId());
            card.put("orderItemId", asItem.getOrderItemId());
            card.put("number", asItem.getNumber());
            if (oi != null) {
                card.put("productId", oi.getProductId());
                card.put("productName", oi.getProductName());
                card.put("productSn", oi.getProductSn());
                card.put("picThumb", oi.getPicThumb());
                card.put("price", oi.getPrice());
                card.put("quantity", oi.getQuantity());
                card.put("skuData", oi.getSkuData());
            }
            itemsByAs.computeIfAbsent(asItem.getAftersaleId(), k -> new ArrayList<>()).add(card);
        }

        for (Aftersales as : rows) {
            Order order = as.getOrderId() == null ? null : orderMap.get(as.getOrderId());
            if (order != null) {
                as.setOrderSn(order.getOrderSn());
                as.setShippingTime(order.getShippingTime());
            }
            User u = as.getUserId() == null ? null : userMap.get(as.getUserId());
            if (u != null) {
                as.setUserName(u.getNickname() != null && !u.getNickname().isEmpty()
                        ? u.getNickname() : u.getUsername());
            }
            as.setAftersalesItems(itemsByAs.getOrDefault(as.getAftersaleId(), List.of()));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean auditAftersale(Integer aftersaleId, Integer status, String reply,
                                  BigDecimal refundAmount, String returnAddress) {
        Aftersales as = aftersalesMapper.selectById(aftersaleId);
        if (as == null) return false;
        // 仅 审核中/审核通过待处理/审核拒绝 可再次审核；已完成、已取消不可再审核
        if (status == null || (status != 2 && status != 3 && status != 4)) return false;
        if (as.getStatus() != null && (as.getStatus() == 6 || as.getStatus() == 7)) return false;
        String trimmedReply = reply == null ? "" : reply.trim();
        String trimmedAddress = returnAddress == null ? "" : returnAddress.trim();
        if (refundAmount != null && refundAmount.compareTo(BigDecimal.ZERO) < 0) return false;
        // 拒绝必须说明原因；要求寄回必须给出退货地址
        if (status == 3 && trimmedReply.isEmpty()) return false;
        if (status == 4 && trimmedAddress.isEmpty()) return false;
        as.setStatus(status);
        as.setReply(trimmedReply);
        as.setAuditTime(now());
        if (refundAmount != null) as.setRefundAmount(refundAmount);
        if (returnAddress != null) as.setReturnAddress(trimmedAddress);
        aftersalesMapper.updateById(as);
        AftersalesLog log = new AftersalesLog();
        log.setAftersaleId(aftersaleId);
        log.setLogInfo(switch (status) {
            case 2 -> "售后审核通过" + (trimmedReply.isEmpty() ? "" : "：" + trimmedReply);
            case 4 -> "售后要求寄回商品" + (trimmedReply.isEmpty() ? "" : "：" + trimmedReply);
            default -> "售后审核拒绝：" + trimmedReply;
        });
        log.setAddTime(now());
        log.setRefundMoney(refundAmount == null ? BigDecimal.ZERO : refundAmount);
        aftersalesLogMapper.insert(log);
        return true;
    }

    @Override
    public boolean receiveAftersale(Integer aftersaleId) {
        Aftersales as = aftersalesMapper.selectById(aftersaleId);
        if (as == null) return false;
        // 仅「已寄回」状态可确认收货，确认后售后完成
        if (as.getStatus() == null || as.getStatus() != 5) return false;
        as.setStatus(6);
        as.setFinalTime(now());
        aftersalesMapper.updateById(as);
        aftersalesLogMapper.insert(aftersaleLog(aftersaleId, "售后确认收货，售后完成"));
        return true;
    }

    @Override
    public boolean completeAftersale(Integer aftersaleId, Integer adminId) {
        Aftersales as = aftersalesMapper.selectById(aftersaleId);
        if (as == null) return false;
        if (as.getStatus() == null || as.getStatus() == 6 || as.getStatus() == 7) return false;
        as.setStatus(6);                     // 已完成
        as.setFinalTime(now());
        aftersalesMapper.updateById(as);
        aftersalesLogMapper.insert(aftersaleLog(aftersaleId, "售后完结"));
        Order order = orderMapper.selectById(as.getOrderId());
        if (order != null) {
            addLog(order.getOrderId(), order.getOrderSn(), "售后完结", adminId, null, order.getShopId());
        }
        return true;
    }

    @Override
    public boolean aftersaleRecord(Integer aftersaleId, String logInfo, String adminName,
                                   BigDecimal refundMoney, Integer refundType, String refundDesc) {
        AftersalesLog log = new AftersalesLog();
        log.setAftersaleId(aftersaleId);
        log.setLogInfo(logInfo == null ? "" : logInfo);
        log.setAddTime(now());
        log.setAdminName(adminName == null ? "" : adminName);
        log.setRefundMoney(refundMoney == null ? BigDecimal.ZERO : refundMoney);
        log.setRefundType(refundType == null ? 0 : refundType);
        log.setRefundDesc(refundDesc == null ? "" : refundDesc);
        return aftersalesLogMapper.insert(log) > 0;
    }

    @Override
    public boolean cancelAftersale(Integer aftersaleId, Integer userId) {
        Aftersales as = aftersalesMapper.selectById(aftersaleId);
        if (as == null || (userId != null && !Objects.equals(as.getUserId(), userId))) return false;
        as.setStatus(7);                     // 已取消
        aftersalesMapper.updateById(as);
        aftersalesLogMapper.insert(aftersaleLog(aftersaleId, "会员取消售后申请"));
        return true;
    }

    private AftersalesLog aftersaleLog(Integer aftersaleId, String info) {
        AftersalesLog log = new AftersalesLog();
        log.setAftersaleId(aftersaleId);
        log.setLogInfo(info);
        log.setAddTime(now());
        return log;
    }


    // ==================== 订单导出 ====================

    @Override
    public Map<String, String> getExportItemList() {
        String integralName = configStore.raw("integralName");
        if (integralName == null || integralName.trim().isEmpty()) integralName = "积分";
        Map<String, String> list = new LinkedHashMap<>();
        list.put("orderSn", "订单编号");
        list.put("paySn", "支付编号");
        list.put("addTime", "下单时间");
        list.put("orderStatusName", "订单状态");
        list.put("payStatusName", "支付状态");
        list.put("shopTitle", "店铺名称");
        list.put("username", "会员名称");
        list.put("consignee", "收件人姓名");
        list.put("mobile", "收件人电话");
        list.put("address", "收件人地址");
        list.put("country", "国家");
        list.put("totalAmount", "订单总价");
        list.put("balance", "使用余额");
        list.put("discountAmount", "折扣");
        list.put("pointsAmount", integralName + "抵金额");
        list.put("couponAmount", "优惠券金额");
        list.put("payTime", "支付时间");
        list.put("payTypeId", "支付类型");
        list.put("paidAmount", "支付金额");
        list.put("shippingTime", "发货时间");
        list.put("shippingFee", "运费");
        list.put("logisticsName", "物流名称");
        list.put("trackingNo", "发货单号");
        list.put("buyerNote", "订单备注");
        list.put("adminNote", "商家备注");
        list.put("productInfo", "商品信息");
        list.put("shippingStatusName", "发货状态");
        list.put("productWeight", "总重量(KG)");
        list.put("usePoints", "使用" + integralName);
        return list;
    }

    @Override
    public Map<String, String> getExportItemInfo(String username) {
        Map<String, String> all = getExportItemList();
        Map<String, String> snakeToCamel = new LinkedHashMap<>();
        for (String camel : all.keySet()) snakeToCamel.put(toSnakeKey(camel), camel);
        Map<String, String> result = new LinkedHashMap<>();
        if (username == null || username.isBlank()) return result;
        String raw = adminUserMapper.selectOrderExport(username);
        for (String snake : parseExportItems(raw)) {
            String camel = snakeToCamel.get(snake);
            if (camel != null) result.put(camel, all.get(camel));
        }
        return result;
    }

    @Override
    public boolean saveExportItem(String username, List<String> exportItems) {
        if (username == null || username.isBlank()) return false;
        List<String> snakes = new ArrayList<>();
        if (exportItems != null) {
            for (String item : exportItems) {
                String snake = toSnakeKey(item);
                if (!snake.isEmpty()) snakes.add(snake);
            }
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(snakes);
        } catch (Exception e) {
            return false;
        }
        adminUserMapper.updateOrderExport(username, json);
        return true;
    }

    @Override
    public byte[] orderExport(OrderExportQueryDTO query) throws IOException {
        if (query == null) throw new IllegalArgumentException("导出栏目不能为空！");
        Map<String, String> all = getExportItemList();
        Map<String, String> snakeToCamel = new LinkedHashMap<>();
        for (String camel : all.keySet()) snakeToCamel.put(toSnakeKey(camel), camel);
        List<String> valid = new ArrayList<>();
        for (String snake : parseExportItems(query.getExportItem())) {
            if (snakeToCamel.containsKey(snake)) valid.add(snake);
        }
        if (valid.isEmpty()) throw new IllegalArgumentException("导出栏目不能为空！");

        int pageNum = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        int pageSize = query.getSize() == null || query.getSize() < 1 ? 99999 : query.getSize();
        int orderStatus = query.getOrderStatus() == null ? -1 : query.getOrderStatus();
        boolean deletedTab = orderStatus == -2;
        Integer statusFilter = orderStatus >= 0 ? orderStatus : null;
        Integer putStart = parseFilterTime(query.getAddStartTime(), false);
        Integer putEnd = parseFilterTime(query.getAddEndTime(), true);
        if (putStart == null || putEnd == null) {
            putStart = null;
            putEnd = null;
        }
        IPage<Order> result = adminList(new Page<>(pageNum, pageSize), query.getKeyword(), query.getUserId(),
                statusFilter,
                query.getPayStatus() != null && query.getPayStatus() >= 0 ? query.getPayStatus() : null,
                query.getShippingStatus() != null && query.getShippingStatus() >= 0 ? query.getShippingStatus() : null,
                query.getMobile(), query.getAddress(), query.getEmail(), null,
                query.getLogisticsId(), null, query.getShopId(), query.getVendorId(),
                putStart, putEnd, deletedTab ? 1 : 0,
                query.getSortField() == null ? "order_id" : query.getSortField(),
                "asc".equalsIgnoreCase(query.getSortOrder()) ? "asc" : "desc");
        List<Order> orders = result.getRecords();

        // 汇总导出需要的关联数据，避免逐行查询
        List<Integer> orderIds = new ArrayList<>();
        List<Integer> productIds = new ArrayList<>();
        List<Integer> skuIds = new ArrayList<>();
        Set<Integer> shopIds = new LinkedHashSet<>();
        for (Order o : orders) {
            if (o.getOrderId() != null) orderIds.add(o.getOrderId());
            if (o.getShopId() != null && o.getShopId() > 0) shopIds.add(o.getShopId());
            if (o.getItems() != null) {
                for (OrderItem item : o.getItems()) {
                    if (item.getProductId() != null) productIds.add(item.getProductId());
                    if (item.getSkuId() != null && item.getSkuId() > 0) skuIds.add(item.getSkuId());
                }
            }
        }
        Map<Integer, Paylog> latestPaylog = new HashMap<>();
        if (!orderIds.isEmpty()) {
            for (Paylog p : paylogMapper.selectList(Wrappers.<Paylog>lambdaQuery()
                    .in(Paylog::getOrderId, orderIds).orderByDesc(Paylog::getPaylogId))) {
                if (p.getOrderId() != null) latestPaylog.putIfAbsent(p.getOrderId(), p);
            }
        }
        Map<Integer, BigDecimal> productWeightMap = new HashMap<>();
        if (!productIds.isEmpty()) {
            for (Product prod : productMapper.selectList(Wrappers.<Product>lambdaQuery()
                    .select(Product::getProductId, Product::getProductWeight)
                    .in(Product::getProductId, new ArrayList<>(new LinkedHashSet<>(productIds))))) {
                productWeightMap.put(prod.getProductId(),
                        prod.getProductWeight() == null ? BigDecimal.ZERO : prod.getProductWeight());
            }
        }
        Map<Integer, String> skuValueMap = new HashMap<>();
        if (!skuIds.isEmpty()) {
            for (ProductSku sku : productSkuMapper.selectList(Wrappers.<ProductSku>lambdaQuery()
                    .select(ProductSku::getSkuId, ProductSku::getSkuValue)
                    .in(ProductSku::getSkuId, new ArrayList<>(new LinkedHashSet<>(skuIds))))) {
                skuValueMap.put(sku.getSkuId(), sku.getSkuValue() == null ? "" : sku.getSkuValue());
            }
        }
        Map<Integer, String> shopTitleMap = new HashMap<>();
        for (Integer shopId : shopIds) {
            String title = shopMapper.selectShopTitle(shopId);
            shopTitleMap.put(shopId, title == null ? "" : title);
        }
        String country = "";
        String regionSetting = configStore.raw("regionSetting");
        if (regionSetting != null && !regionSetting.trim().isEmpty()) {
            try {
                int regionId = Integer.parseInt(regionSetting.trim());
                Region region = regionMapper.selectById(regionId);
                if (region != null && region.getRegionName() != null) country = region.getRegionName();
            } catch (Exception ignored) {
                // 非数字配置时按空国家处理（对齐原版 region_id 查不到）
            }
        }

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("订单导出");
            // 表头：product_info 的 6 列固定放在最后
            List<String> headers = new ArrayList<>();
            for (String snake : valid) {
                if ("product_info".equals(snake)) continue;
                headers.add(all.get(snakeToCamel.get(snake)));
            }
            boolean hasProductInfo = valid.contains("product_info");
            if (hasProductInfo) {
                headers.add("商品名称");
                headers.add("商品规格");
                headers.add("商品编码");
                headers.add("商品数量");
                headers.add("售价");
                headers.add("小计");
            }
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.size(); i++) {
                headerRow.createCell(i).setCellValue(headers.get(i));
            }

            int rowIndex = 1;
            for (Order order : orders) {
                List<OrderItem> items = order.getItems() == null ? List.of() : order.getItems();
                if (items.isEmpty()) continue;
                BigDecimal totalProductWeight = BigDecimal.ZERO;
                for (OrderItem item : items) {
                    BigDecimal weight = item.getProductId() == null ? null : productWeightMap.get(item.getProductId());
                    if (weight != null) totalProductWeight = totalProductWeight.add(weight);
                }
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("order_sn", nvl(order.getOrderSn()));
                Paylog pay = latestPaylog.get(order.getOrderId());
                data.put("pay_sn", pay == null ? "" : nvl(pay.getPaySn()));
                data.put("add_time", formatTime(order.getAddTime()));
                data.put("order_status_name", ORDER_STATUS_MAP.getOrDefault(order.getOrderStatus(), ""));
                data.put("pay_status_name", PAY_STATUS_MAP.getOrDefault(order.getPayStatus(), ""));
                data.put("shop_title", order.getShopId() == null ? ""
                        : shopTitleMap.getOrDefault(order.getShopId(), ""));
                data.put("username", orderUserUsername(order));
                data.put("consignee", nvl(order.getConsignee()));
                data.put("mobile", nvl(order.getMobile()));
                data.put("address", userAddress(order));
                data.put("country", country);
                data.put("total_amount", amount(order.getTotalAmount()));
                data.put("balance", amount(order.getBalance()));
                data.put("discount_amount", amount(order.getDiscountAmount()));
                data.put("points_amount", amount(order.getPointsAmount()));
                data.put("coupon_amount", amount(order.getCouponAmount()));
                data.put("pay_time", formatTime(order.getPayTime()));
                data.put("pay_type_id", order.getPayTypeId());
                data.put("paid_amount", amount(order.getPaidAmount()));
                data.put("shipping_time", formatTime(order.getShippingTime()));
                data.put("shipping_fee", amount(order.getShippingFee()));
                data.put("logistics_name", nvl(order.getLogisticsName()));
                data.put("tracking_no", nvl(order.getTrackingNo()));
                data.put("buyer_note", nvl(order.getBuyerNote()));
                data.put("admin_note", nvl(order.getAdminNote()));
                data.put("shipping_status_name", SHIPPING_STATUS_MAP.getOrDefault(order.getShippingStatus(), ""));
                data.put("product_weight", totalProductWeight);
                data.put("use_points", order.getUsePoints() == null ? 0 : order.getUsePoints());

                for (OrderItem item : items) {
                    Row row = sheet.createRow(rowIndex++);
                    int col = 0;
                    for (String snake : valid) {
                        if ("product_info".equals(snake)) continue;
                        setCell(row.createCell(col++), data.get(snake));
                    }
                    if (hasProductInfo) {
                        setCell(row.createCell(col++), nvl(item.getProductName()));
                        String skuValue = item.getSkuId() == null ? "" : skuValueMap.getOrDefault(item.getSkuId(), "");
                        setCell(row.createCell(col++), skuValue);
                        setCell(row.createCell(col++), nvl(item.getProductSn()));
                        setCell(row.createCell(col++), item.getQuantity() == null ? 0 : item.getQuantity());
                        BigDecimal price = amount(item.getPrice());
                        setCell(row.createCell(col++), price);
                        BigDecimal quantity = BigDecimal.valueOf(item.getQuantity() == null ? 0 : item.getQuantity());
                        setCell(row.createCell(col++), price.multiply(quantity));
                    }
                }
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private String orderUserUsername(Order order) {
        Map<String, Object> user = order.getUser();
        if (user == null) return "";
        Object username = user.get("username");
        return username == null ? "" : String.valueOf(username);
    }

    private String userAddress(Order order) {
        String regionNames = order.getRegionNames();
        if (regionNames == null || regionNames.trim().isEmpty()) return "";
        List<String> names = new ArrayList<>();
        try {
            List<?> arr = objectMapper.readValue(regionNames, List.class);
            LinkedHashSet<String> unique = new LinkedHashSet<>();
            for (Object o : arr) if (o != null) unique.add(String.valueOf(o));
            names.addAll(unique);
        } catch (Exception ignored) {
            // 非 JSON 数组时按原串返回空地址（与原版 region_names 为空语义一致）
            return "";
        }
        String result = String.join(" ", names);
        if (!result.isEmpty() && order.getAddress() != null && !order.getAddress().isEmpty()) {
            result += " " + order.getAddress();
        }
        return result;
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }

    private static BigDecimal amount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String formatTime(Integer timestamp) {
        if (timestamp == null || timestamp <= 0) return "";
        return LocalDateTime.ofInstant(Instant.ofEpochSecond(timestamp), ZoneId.systemDefault()).format(TS_FMT);
    }

    private static void setCell(Cell cell, Object value) {
        if (value == null) {
            cell.setBlank();
        } else if (value instanceof BigDecimal d) {
            cell.setCellValue(d.doubleValue());
        } else if (value instanceof Number n) {
            cell.setCellValue(n.doubleValue());
        } else {
            cell.setCellValue(String.valueOf(value));
        }
    }

    private static String toSnakeKey(String key) {
        if (key == null) return "";
        String text = key.trim();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isUpperCase(c)) {
                if (sb.length() > 0) sb.append('_');
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** 解析导出栏目：支持 JSON 数组（历史存库）或逗号分隔串，统一转 snake_case */
    private List<String> parseExportItems(String raw) {
        List<String> result = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return result;
        String text = raw.trim();
        if (text.startsWith("[")) {
            try {
                List<?> arr = objectMapper.readValue(text, List.class);
                for (Object o : arr) {
                    if (o == null) continue;
                    String snake = toSnakeKey(String.valueOf(o));
                    if (!snake.isEmpty()) result.add(snake);
                }
            } catch (Exception ignored) {
                // 解析失败按空处理
            }
        } else {
            for (String part : text.split(",")) {
                String snake = toSnakeKey(part);
                if (!snake.isEmpty()) result.add(snake);
            }
        }
        return result;
    }

    /**
     * 下单时间筛选：支持秒级时间戳或 YYYY-MM-DD（对齐原版 Time::toTime + 结束日 + 86400）
     */
    private Integer parseFilterTime(String value, boolean endOfDay) {
        if (value == null || value.trim().isEmpty()) return null;
        String text = value.trim();
        try {
            if (text.matches("\\d{9,11}")) return Integer.valueOf(text);
            LocalDate date = LocalDate.parse(text.length() > 10 ? text.substring(0, 10) : text);
            LocalDateTime dt = endOfDay ? date.atTime(23, 59, 59) : date.atStartOfDay();
            return (int) dt.atZone(ZoneId.systemDefault()).toInstant().getEpochSecond();
        } catch (Exception ignored) {
            return null;
        }
    }

    // ==================== 私有工具 ====================

    /** 订单号：YmdHi + 8位随机数（对齐PHP creatNewOrderSn） */
    private String generateOrderSn() {
        return LocalDateTime.now().format(SN_FMT) + String.format("%08d", new Random().nextInt(100000000));
    }

    private String generatePaySn() {
        return "P" + System.currentTimeMillis() + String.format("%06d", new Random().nextInt(1000000));
    }

    private String generateAftersaleSn() {
        return "AS" + LocalDateTime.now().format(SN_FMT) + String.format("%06d", new Random().nextInt(1000000));
    }

    private UserAddress loadAddress(Integer userId, Integer addressId) {
        if (addressId != null && addressId > 0) {
            UserAddress a = userAddressMapper.selectById(addressId);
            if (a != null && Objects.equals(a.getUserId(), userId)) return a;
        }
        return userAddressMapper.selectOne(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getUserId, userId)
                .eq(UserAddress::getIsDefault, 1).last("limit 1"));
    }

    private int firstShopId(List<Map<String, Object>> carts) {
        return carts.isEmpty() ? 0 : toInt(carts.get(0).get("shop_id"));
    }

    private int stockOf(Map<String, Object> c) {
        Object skuStock = c.get("sku_stock");
        Object key = skuStock != null ? skuStock : c.get("product_stock");
        return key == null ? 0 : toInt(key);
    }

    private String payName(String payCode) {
        return switch (payCode) {
            case "wechat" -> "微信支付";
            case "alipay" -> "支付宝";
            case "offline" -> "线下支付";
            default -> payCode;
        };
    }

    private int now() {
        return (int) (System.currentTimeMillis() / 1000);
    }

    private int toInt(Object v) {
        if (v == null) return 0;
        if (v instanceof Number n) return n.intValue();
        try { return Integer.parseInt(v.toString()); } catch (Exception e) { return 0; }
    }

    private String toJson(Object v) {
        if (v == null) return "";
        try { return objectMapper.writeValueAsString(v); } catch (Exception e) { return String.valueOf(v); }
    }
}
