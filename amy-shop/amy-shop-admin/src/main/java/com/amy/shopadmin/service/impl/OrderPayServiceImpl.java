package com.amy.shopadmin.service.impl;

import com.amy.shopadmin.common.ShopConfigStore;
import com.amy.shopadmin.common.WechatPayV3Client;
import com.amy.shopadmin.domain.entity.*;
import com.amy.shopadmin.mapper.*;
import com.amy.shopadmin.service.IOrderPayService;
import com.amy.shopadmin.service.IOrderService;
import com.amy.shopadmin.service.ShopOrderViewService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 会员端订单支付（对齐 Tigshop PHP api/controller/order/Pay.php + PaymentService + PayLogService）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderPayServiceImpl implements IOrderPayService {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String FAIL_JSON = "{\"code\":\"FAIL\",\"message\":\"失败\"}";
    private static final String SUCCESS_JSON = "{\"code\":\"SUCCESS\",\"message\":\"支付成功\"}";

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductMapper productMapper;
    private final PaylogMapper paylogMapper;
    private final UserMapper userMapper;
    private final UserAuthorizeMapper userAuthorizeMapper;
    private final UserRankMapper userRankMapper;
    private final UserPointsLogMapper userPointsLogMapper;
    private final ECardMapper eCardMapper;
    private final ShopConfigStore configStore;
    private final ShopOrderViewService orderViewService;
    private final IOrderService orderService;
    private final WechatPayV3Client wechatPayV3Client;

    // ==================== 支付页信息 ====================

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> payInfo(Integer userId, Integer orderId, String clientType) {
        Order order = requirePayableOrder(userId, orderId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order", orderViewService.payView(order));
        List<String> rawPayments = availablePayments(clientType, order.getPayTypeId());
        result.put("paymentList", camelPayments(rawPayments));
        result.put("offlinePaymentList", offlinePaymentInfo(order, rawPayments));
        return result;
    }

    // ==================== 支付状态 / 流水 ====================

    @Override
    public Integer checkStatus(Integer orderId, Integer paylogId) {
        boolean hasOrder = orderId != null && orderId > 0;
        boolean hasLog = paylogId != null && paylogId > 0;
        if (!hasOrder && !hasLog) throw new IllegalStateException("参数缺失");
        int payStatus;
        if (hasOrder) {
            Order order = orderMapper.selectById(orderId);
            payStatus = order == null || order.getPayStatus() == null ? 0 : order.getPayStatus();
        } else {
            Paylog log = paylogMapper.selectById(paylogId);
            payStatus = log == null || log.getPayStatus() == null ? 0 : log.getPayStatus();
        }
        return payStatus > 0 ? 1 : 0;
    }

    @Override
    public Map<String, Object> payLog(Integer orderId) {
        if (orderId == null || orderId <= 0) throw new IllegalStateException("参数缺失");
        Paylog log = paylogMapper.selectOne(Wrappers.<Paylog>lambdaQuery()
                .eq(Paylog::getOrderId, orderId)
                .eq(Paylog::getPayStatus, 1)
                .orderByDesc(Paylog::getAddTime)
                .last("limit 1"));
        return log == null ? null : paylogView(log);
    }

    // ==================== 发起支付 ====================

    @Override
    public Map<String, Object> createPay(Integer userId, Integer orderId, String type, String code,
                                         String clientType, String clientIp, String baseUrl) {
        if (isBlank(type)) throw new IllegalStateException("未选择支付方式");
        Order order = requirePayableOrder(userId, orderId);

        // 小程序 wx.login code → openid（PHP：Pay::create 中 code 非空即换取）
        String openid = "";
        if (!isBlank(code)) {
            openid = wechatPayV3Client.codeToOpenid(code.trim());
        }

        Paylog paylog = createPaylog(order, type);

        // 客户端类型对齐 Util::getClientType：非白名单值返回空串
        String ct = normalizeClientType(clientType);
        Map<String, Object> payInfo;
        switch (type) {
            case "wechat" -> {
                if ("wechat".equals(ct) || "miniProgram".equals(ct)) {
                    if ("wechat".equals(ct)) {
                        openid = findJsapiOpenid(userId);
                    }
                }
                String domain = resolveDomain(baseUrl);
                String notifyUrl = domain + "/api/order/pay/notify";
                payInfo = wechatPayV3Client.wechatPay(ct, paylog.getPaySn(), order.getUnpaidAmount(),
                        openid, notifyUrl, clientIp);
            }
            case "alipay", "paypal", "yabanpay_wechat", "yabanpay_alipay",
                    "yunpay_wechat", "yunpay_alipay", "yunpay_yunshanfu" ->
                    throw new IllegalStateException("支付发起失败：暂未接入该支付方式");
            default -> throw new IllegalStateException("未选择支付方式");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderId", order.getOrderId());
        result.put("orderSn", order.getOrderSn());
        result.put("orderAmount", order.getUnpaidAmount());
        result.put("payInfo", payInfo);
        return result;
    }

    private String findJsapiOpenid(Integer userId) {
        if (userId == null) return "";
        UserAuthorize auth = userAuthorizeMapper.selectOne(Wrappers.<UserAuthorize>lambdaQuery()
                .eq(UserAuthorize::getUserId, userId)
                .eq(UserAuthorize::getAuthorizeType, 1)
                .last("limit 1"));
        return auth == null || auth.getOpenId() == null ? "" : auth.getOpenId();
    }

    private Paylog createPaylog(Order order, String payCode) {
        Paylog log = new Paylog();
        log.setPaySn(generatePaySn());
        log.setPayName(payCode);
        log.setOrderId(order.getOrderId());
        log.setOrderSn(order.getOrderSn());
        log.setOrderAmount(nz(order.getTotalAmount()));
        log.setOrderType(0);
        log.setPayAmount(nz(order.getUnpaidAmount()));
        log.setPayStatus(0);
        log.setPayCode(payCode);
        log.setAddTime(now());
        log.setTransactionId("");
        log.setNotifyData("");
        log.setRefundAmount(BigDecimal.ZERO);
        log.setTokenCode("");
        log.setAppid("");
        paylogMapper.insert(log);
        return log;
    }

    private String generatePaySn() {
        for (int i = 0; i < 20; i++) {
            String sn = WechatPayV3Client.randomStr(16);
            Long count = paylogMapper.selectCount(Wrappers.<Paylog>lambdaQuery().eq(Paylog::getPaySn, sn));
            if (count == null || count == 0) return sn;
        }
        return WechatPayV3Client.randomStr(16);
    }

    // ==================== 微信支付回调 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String wechatNotify(String body) {
        try {
            Map<String, Object> payload = parseMap(body);
            if (!"TRANSACTION.SUCCESS".equals(str(payload.get("event_type")))) {
                return FAIL_JSON;
            }
            Object resObj = payload.get("resource");
            if (!(resObj instanceof Map<?, ?> resource)) return FAIL_JSON;
            String dataJson = wechatPayV3Client.decryptResource(
                    str(resource.get("associated_data")),
                    str(resource.get("nonce")),
                    str(resource.get("ciphertext")));
            Map<String, Object> data = parseMap(dataJson);
            String outTradeNo = str(data.get("out_trade_no"));
            if (outTradeNo.isEmpty()) return FAIL_JSON;
            Map<String, Object> query = wechatPayV3Client.queryByOutTradeNo(outTradeNo);
            if (!"SUCCESS".equals(str(query.get("trade_state")))) {
                return FAIL_JSON;
            }
            String transactionId = str(query.get("transaction_id"));
            String appid = str(query.get("appid"));
            if (appid.isEmpty()) appid = str(query.get("sp_appid"));
            paySuccess(outTradeNo, transactionId, appid);
            return SUCCESS_JSON;
        } catch (Exception e) {
            log.error("微信支付回调处理失败：{}", e.getMessage(), e);
            throw new IllegalStateException(e.getMessage() == null ? "支付回调失败" : e.getMessage());
        }
    }

    /** 对齐 PaymentService::paySuccess（order_type=0 订单） */
    private void paySuccess(String paySn, String transactionId, String appid) {
        Paylog log = paylogMapper.selectOne(Wrappers.<Paylog>lambdaQuery()
                .eq(Paylog::getPaySn, paySn).last("limit 1"));
        if (log == null || Integer.valueOf(1).equals(log.getPayStatus())) return;

        log.setPayStatus(1);
        log.setTransactionId(transactionId == null ? "" : transactionId);
        log.setAppid(appid == null ? "" : appid);
        paylogMapper.updateById(log);

        if (log.getOrderId() == null || log.getOrderId() <= 0) return;
        if (log.getOrderType() != null && log.getOrderType() != 0) return;

        Order order = orderMapper.selectById(log.getOrderId());
        if (order == null) throw new IllegalStateException("订单不存在");

        // 1) out_trade_no + setPaidMoney：在线支付回写 online_paid_amount，线下支付回写 offline_paid_amount
        order.setOutTradeNo(log.getPaySn());
        BigDecimal payAmount = nz(log.getPayAmount());
        int payTypeId = intVal(order.getPayTypeId());
        if (payTypeId == 1) order.setOnlinePaidAmount(payAmount);
        if (payTypeId == 3) order.setOfflinePaidAmount(payAmount);

        // 2) updateOrderMoney：重算 total/paid/unpaid/unrefund
        BigDecimal totalAmount = nz(order.getProductAmount())
                .add(nz(order.getServiceFee()))
                .add(nz(order.getShippingFee()))
                .add(nz(order.getInvoiceFee()))
                .subtract(nz(order.getPointsAmount()))
                .subtract(nz(order.getDiscountAmount()))
                .subtract(nz(order.getCouponAmount()));
        BigDecimal paidAmount = nz(order.getBalance())
                .add(nz(order.getOnlinePaidAmount()))
                .add(nz(order.getOfflinePaidAmount()));
        BigDecimal unpaidAmount = totalAmount.subtract(paidAmount);
        if (unpaidAmount.signum() < 0) unpaidAmount = BigDecimal.ZERO;
        BigDecimal unrefundAmount = paidAmount.subtract(totalAmount);
        if (unrefundAmount.signum() < 0) unrefundAmount = BigDecimal.ZERO;
        order.setTotalAmount(totalAmount);
        order.setPaidAmount(paidAmount);
        order.setUnpaidAmount(unpaidAmount);
        order.setUnrefundAmount(unrefundAmount);
        orderMapper.updateById(order);

        // 3) 未付款金额为 0 且待确认/未支付 → setOrderPaid
        if (unpaidAmount.signum() <= 0 && intVal(order.getOrderStatus()) == 0 && intVal(order.getPayStatus()) == 0) {
            order.setPayStatus(2);
            order.setPayTime(now());
            order.setOrderStatus(1);
            orderMapper.updateById(order);
            orderSuccessPoint(order);
            splitStoreOrder(order);
            getCardByOrder(order);
            addOrderLog(order, "订单支付成功");
        }
    }

    // ==================== 支付成功后置逻辑 ====================

    /** 对齐 OrderService::orderSuccessPoint + getOrderSendPoint */
    private void orderSuccessPoint(Order order) {
        int points = getOrderSendPoint(order.getTotalAmount(), order.getUserId());
        if (points <= 0) return;
        String integralName = configStore.raw("integralName");
        if (integralName == null || integralName.isBlank()) integralName = "积分";
        UserPointsLog plog = new UserPointsLog();
        plog.setUserId(order.getUserId());
        plog.setPoints(points);
        plog.setChangeType(1);
        plog.setChangeDesc("下单送" + integralName);
        plog.setRelationType(1);
        plog.setRelationId(order.getOrderId());
        plog.setChangeTime(now());
        userPointsLogMapper.insert(plog);
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getUserId, order.getUserId())
                .setSql("points = points + " + points));
    }

    private int getOrderSendPoint(BigDecimal orderMoney, Integer userId) {
        String raw = configStore.raw("orderSendPoint");
        double rate = 0;
        try {
            if (raw != null && !raw.isBlank()) rate = Double.parseDouble(raw.trim());
        } catch (Exception ignored) {
        }
        double points = rate > 0 ? Math.ceil(rate * nz(orderMoney).doubleValue()) : 0;
        int rankPoint = 1;
        if (userId != null) {
            User user = userMapper.selectById(userId);
            if (user != null && user.getRankId() != null) {
                UserRank rank = userRankMapper.selectById(user.getRankId());
                if (rank != null && rank.getRankPoint() != null) {
                    try {
                        rankPoint = (int) Double.parseDouble(rank.getRankPoint().trim());
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        return (int) Math.ceil(points * rankPoint);
    }

    /** 对齐 OrderDetailService::splitStoreOrder：单店铺仅置 is_store_splited=1，多店铺走拆单 */
    private void splitStoreOrder(Order order) {
        if (order.getIsStoreSplited() != null && order.getIsStoreSplited() == 1) return;
        List<OrderItem> items = orderMapper.selectOrderItems(order.getOrderId());
        Set<Integer> shops = new HashSet<>();
        for (OrderItem item : items) shops.add(item.getShopId() == null ? 0 : item.getShopId());
        if (shops.size() <= 1) {
            Order upd = new Order();
            upd.setOrderId(order.getOrderId());
            upd.setIsStoreSplited(1);
            orderMapper.updateById(upd);
            return;
        }
        try {
            orderService.splitStoreOrder(order.getOrderId());
        } catch (Exception e) {
            log.warn("订单拆单失败 orderId={}：{}", order.getOrderId(), e.getMessage());
        }
    }

    /** 对齐 ECardService::getCardByOrder：卡密订单支付成功后按卡密组分配未使用卡券 */
    private void getCardByOrder(Order order) {
        if (order.getOrderType() == null || order.getOrderType() != 8) return;
        List<OrderItem> items = orderMapper.selectOrderItems(order.getOrderId());
        OrderItem target = null;
        for (OrderItem item : items) {
            if (item.getIsGift() == null || item.getIsGift() == 0) {
                target = item;
                break;
            }
        }
        if (target == null || target.getProductId() == null) return;
        Product product = productMapper.selectById(target.getProductId());
        if (product == null || product.getCardGroupId() == null || product.getCardGroupId() <= 0) return;
        int qty = target.getQuantity() == null ? 0 : target.getQuantity();
        if (qty <= 0) return;
        List<ECard> cards = eCardMapper.selectList(Wrappers.<ECard>lambdaQuery()
                .eq(ECard::getGroupId, product.getCardGroupId())
                .eq(ECard::getIsUse, 0)
                .orderByDesc(ECard::getCardId)
                .last("limit " + qty));
        for (ECard card : cards) {
            ECard upd = new ECard();
            upd.setCardId(card.getCardId());
            upd.setIsUse(1);
            upd.setOrderId(order.getOrderId());
            upd.setOrderItemId(target.getItemId());
            upd.setUpTime(now());
            eCardMapper.updateById(upd);
        }
    }

    private void addOrderLog(Order order, String description) {
        try {
            orderService.addLog(order.getOrderId(), order.getOrderSn(), description, null, null, order.getShopId());
        } catch (Exception ignored) {
        }
    }

    // ==================== 支付方式计算 ====================

    /** 对齐 PaymentService::getAvailablePayment + Pay::index 的订单 pay_type_id 过滤 */
    private List<String> availablePayments(String clientType, Integer payTypeId) {
        String platform = normalizeClientType(clientType);
        boolean miniOrWechat = "miniProgram".equals(platform) || "wechat".equals(platform);
        List<String> list = new ArrayList<>();
        if (configInt("useWechat") == 1) list.add("wechat");
        if (configInt("useAlipay") == 1 && !miniOrWechat) list.add("alipay");
        if (configInt("usePaypal") == 1) list.add("paypal");
        if (configInt("useYabanpay") == 1) {
            if (configInt("useYabanpayWechat") == 1) list.add("yabanpay_wechat");
            if (configInt("useYabanpayAlipay") == 1 && !miniOrWechat) list.add("yabanpay_alipay");
        }
        if (configInt("useYunpay") == 1) {
            list.add("yunpay_wechat");
            if (!miniOrWechat) list.add("yunpay_alipay");
        }
        if (configInt("useOffline") == 1) list.add("offline");

        int pt = payTypeId == null ? 0 : payTypeId;
        if (pt == 1) {
            list.remove("offline");
        } else if (pt == 3) {
            list.removeAll(List.of("wechat", "alipay", "paypal", "yabanpay_wechat", "yabanpay_alipay"));
        }
        return list;
    }

    /** PaymentService 下划线 → uniapp 小驼峰（yabanpay_wechat → yabanpayWechat） */
    private List<String> camelPayments(List<String> raw) {
        List<String> out = new ArrayList<>(raw.size());
        for (String v : raw) {
            String[] parts = v.split("_");
            StringBuilder sb = new StringBuilder(parts[0]);
            for (int i = 1; i < parts.length; i++) {
                if (parts[i].isEmpty()) continue;
                sb.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
            }
            out.add(sb.toString());
        }
        return out;
    }

    private Object offlinePaymentInfo(Order order, List<String> rawPayments) {
        if (!rawPayments.contains("offline")) return new ArrayList<>();
        String bank = configStore.raw("offlinePayBank");
        String company = configStore.raw("offlinePayCompany");
        String sn = order.getOrderSn() == null ? "" : order.getOrderSn();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("offlinePayBank", (bank == null ? "" : bank).replace("{$order_sn}", sn));
        m.put("offlinePayCompany", (company == null ? "" : company).replace("{$order_sn}", sn));
        return m;
    }

    // ==================== 公共校验 / 工具 ====================

    /** 对齐 OrderDetailService::getOrder + OrderStatusService::to_pay 检查 */
    private Order requirePayableOrder(Integer userId, Integer orderId) {
        if (orderId == null || orderId <= 0) throw new IllegalStateException("#缺少订单id");
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            Long child = orderMapper.selectCount(Wrappers.<Order>lambdaQuery().eq(Order::getParentOrderId, orderId));
            if (child != null && child > 0) throw new IllegalStateException("该订单已被拆分为多个订单");
            throw new IllegalStateException("订单不存在");
        }
        if (userId != null && !Objects.equals(order.getUserId(), userId)) {
            throw new IllegalStateException("无此订单操作权限");
        }
        if (intVal(order.getOrderStatus()) != 0) {
            throw new IllegalStateException("当前订单状态不可执行此操作");
        }
        return order;
    }

    private Map<String, Object> paylogView(Paylog log) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("paylogId", log.getPaylogId());
        m.put("paySn", log.getPaySn());
        m.put("payName", log.getPayName());
        m.put("orderId", log.getOrderId());
        m.put("orderSn", log.getOrderSn());
        m.put("orderAmount", log.getOrderAmount());
        m.put("orderType", log.getOrderType());
        m.put("payAmount", log.getPayAmount());
        m.put("payStatus", log.getPayStatus());
        m.put("payStatusName", payStatusName(log.getPayStatus()));
        m.put("payCode", log.getPayCode());
        m.put("addTime", formatTime(log.getAddTime()));
        m.put("transactionId", log.getTransactionId());
        m.put("notifyData", log.getNotifyData());
        m.put("refundAmount", log.getRefundAmount());
        m.put("tokenCode", log.getTokenCode());
        m.put("appid", log.getAppid());
        return m;
    }

    private String payStatusName(Integer status) {
        if (status == null) return "";
        return switch (status) {
            case 0 -> "待支付";
            case 1 -> "已支付";
            case 2 -> "支付失败";
            default -> "";
        };
    }

    /** PHP Config::get('x') 空值 → intval(null)=0；非数字按前缀数字语义近似 */
    private int configInt(String key) {
        String raw = configStore.raw(key);
        if (raw == null || raw.trim().isEmpty()) return 0;
        String s = raw.trim();
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            try {
                return (int) Double.parseDouble(s);
            } catch (Exception ignored) {
                return 0;
            }
        }
    }

    private String resolveDomain(String baseUrl) {
        String pcDomain = configStore.raw("pcDomain");
        String domain = pcDomain == null ? "" : pcDomain.trim();
        if (domain.isEmpty()) domain = baseUrl == null ? "" : baseUrl.trim();
        while (domain.endsWith("/")) domain = domain.substring(0, domain.length() - 1);
        return domain;
    }

    private String normalizeClientType(String clientType) {
        if (clientType == null) return "";
        String t = clientType.trim();
        return switch (t) {
            case "pc", "wechat", "h5", "miniProgram", "android", "ios", "app" -> t;
            default -> "";
        };
    }

    private static Map<String, Object> parseMap(String raw) {
        if (raw == null || raw.isBlank()) return new LinkedHashMap<>();
        try {
            return JSON.readValue(raw, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception e) {
            throw new IllegalStateException("报文格式错误");
        }
    }

    private static int now() {
        return (int) Instant.now().getEpochSecond();
    }

    private static String formatTime(Integer seconds) {
        if (seconds == null || seconds <= 0) return "";
        return TS_FMT.format(Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()));
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static int intVal(Integer v) {
        return v == null ? 0 : v;
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static boolean isBlank(String v) {
        return v == null || v.trim().isEmpty();
    }

    @SuppressWarnings("unused")
    private static BigDecimal scale2(BigDecimal v) {
        return nz(v).setScale(2, RoundingMode.HALF_UP);
    }
}
