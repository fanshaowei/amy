package com.amy.shopadmin.service.impl;

import com.amy.shopadmin.common.ShopConfigStore;
import com.amy.shopadmin.domain.dto.CheckoutDTO;
import com.amy.shopadmin.domain.entity.*;
import com.amy.shopadmin.mapper.*;
import com.amy.shopadmin.service.ICartService;
import com.amy.shopadmin.service.IOrderCheckService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.time.Instant;
import java.time.ZoneId;

/**
 * 提交订单页结算服务实现：对齐 Tigshop PHP Check / OrderCheckService / CartService / UserAddressService。
 *
 * <p>覆盖：结算页(index)、更新(update)、更新优惠券(updateCoupon)、提交(submit)、
 * 可用支付方式、店铺配送方式、发票回填(checkInvoice)、收货地址接口。</p>
 *
 * @author amy
 */
@Service
@RequiredArgsConstructor
public class OrderCheckServiceImpl implements IOrderCheckService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final DateTimeFormatter ORDER_SN_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmm");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ICartService cartService;
    private final UserMapper userMapper;
    private final UserAddressMapper userAddressMapper;
    private final UserRankMapper userRankMapper;
    private final UserCouponMapper userCouponMapper;
    private final CouponMapper couponMapper;
    private final ShopConfigStore configStore;
    private final RegionMapper regionMapper;
    private final ShippingTypeMapper shippingTypeMapper;
    private final ShippingTplMapper shippingTplMapper;
    private final ShippingTplInfoMapper shippingTplInfoMapper;
    private final MessageTemplateMapper messageTemplateMapper;
    private final UserAuthorizeMapper userAuthorizeMapper;
    private final UserInvoiceMapper userInvoiceMapper;
    private final OrderInvoiceMapper orderInvoiceMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderAmountDetailMapper orderAmountDetailMapper;
    private final OrderCouponDetailMapper orderCouponDetailMapper;
    private final OrderLogMapper orderLogMapper;
    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;
    private final ProductGiftMapper productGiftMapper;
    private final ProductInventoryLogMapper productInventoryLogMapper;
    private final ECardMapper eCardMapper;
    private final ECardGroupMapper eCardGroupMapper;
    private final SeckillItemMapper seckillItemMapper;
    private final UserPointsLogMapper userPointsLogMapper;
    private final UserBalanceLogMapper userBalanceLogMapper;
    private final ObjectMapper objectMapper;

    // ====================================================================== 请求上下文

    private static class Ctx {
        Integer userId;
        User user;
        int flowType = 1;
        Integer addressId = 0;
        UserAddress address;
        Integer payTypeId = 1;
        /** 入参配送方式（原始） */
        Map<String, Object> rawShippingType = new LinkedHashMap<>();
        /** 解析后的配送方式：shopId -> {typeId, shopId, typeName} */
        Map<Integer, Map<String, Object>> selectedShippingType = new LinkedHashMap<>();
        Integer usePoint = 0;
        BigDecimal useBalance = ZERO;
        boolean useBalanceOn = false;
        List<Integer> useCouponIds = new ArrayList<>();
        List<Integer> selectUserCouponIds = new ArrayList<>();
        String buyerNote = "";
        Map<String, Object> invoiceData = new LinkedHashMap<>();
        Map<String, Object> productExtra = new LinkedHashMap<>();
        /** 订单扩展信息（落库 JSON，键为 snake_case） */
        Map<String, Object> extension = new LinkedHashMap<>();
        List<Integer> userRegionIds = null;
    }

    /** 订单商品项草稿（下单写库用） */
    private static class ItemDraft {
        BigDecimal price = ZERO;
        int quantity = 1;
        Integer productId;
        String productName = "";
        String productSn = "";
        String picThumb = "";
        Integer skuId = 0;
        Object skuData = "";
        Integer productType = 1;
        Integer shopId = 0;
        Integer type = 1;
        String promotionDataJson = "[]";
        BigDecimal originPrice = ZERO;
        int isSeckill = 0;
        String extraSkuDataJson = "[]";
        Integer vendorProductId = 0;
        Integer vendorProductSkuId = 0;
        Integer vendorId = 0;
        Integer suppliersId = 0;
        String cardGroupName = "";
        int isGift = 0;
        /** 赠品活动数据（is_gift=1 时为 gift map） */
        Map<String, Object> giftMap;
        /** 卡密商品预分配卡券 */
        List<ECard> cards = new ArrayList<>();
        OrderItem inserted;
    }

    // ====================================================================== index / update / updateCoupon

    @Override
    public Map<String, Object> checkout(Integer userId, CheckoutDTO dto) {
        if (dto == null) dto = new CheckoutDTO();
        Ctx ctx = new Ctx();
        ctx.userId = userId;
        ctx.user = loadUser(userId);
        ctx.flowType = dto.getFlowType() == null ? 1 : dto.getFlowType();
        applyRawParams(ctx, dto);

        // 1. 购物车（默认最优优惠券）
        Map<String, Object> cart = cartService.checkoutCart(userId, ctx.flowType, true, null);
        List<Map<String, Object>> carts = cartsOf(cart);
        if (carts.isEmpty()) {
            throw new IllegalStateException("您还未选择商品！");
        }
        BigDecimal rawProductAmount = dec(cartTotalOf(cart).get("productAmount"));

        // 2. 初始化选择项（地址/支付/配送/积分/余额/券）
        initSet(ctx, dto, rawProductAmount);

        // 3. 收集默认选中的优惠券（used_promotions.type == 2）
        List<Integer> useCouponIds = new ArrayList<>();
        List<Integer> selectUserCouponIds = new ArrayList<>();
        for (Map<String, Object> store : carts) {
            Map<String, Object> used = mapOf(store.get("usedPromotions"));
            for (Object pv : used.values()) {
                Map<String, Object> promo = mapOf(pv);
                if (intVal(promo.get("type"), 0) != 2) continue;
                Integer couponId = toInt(promo.get("couponId"));
                if (couponId == null) continue;
                useCouponIds.add(couponId);
                int userCouponId = getUserCouponIdByCouponId(userId, couponId);
                if (userCouponId > 0) selectUserCouponIds.add(userCouponId);
            }
        }

        resolveShippingTypes(ctx, carts);
        Map<String, Object> total = getTotalFee(ctx, cart);
        Map<String, Object> couponList = getCouponListByPromotion(ctx, cart, useCouponIds, selectUserCouponIds);

        // item：对齐 PHP params（request()->only 字段 + 经校验后的 usePoint）
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("addressId", ctx.addressId);
        item.put("shippingType", shippingTypeOut(ctx));
        item.put("payTypeId", ctx.payTypeId);
        item.put("usePoint", ctx.usePoint);
        item.put("useBalance", dto.getUseBalance() == null ? ZERO : dto.getUseBalance());
        item.put("flowType", ctx.flowType);
        item.put("useCouponIds", dto.getUseCouponIds() == null ? new ArrayList<>() : dto.getUseCouponIds());
        item.put("selectUserCouponIds",
                dto.getSelectUserCouponIds() == null ? new ArrayList<>() : dto.getSelectUserCouponIds());
        item.put("productExtra", dto.getProductExtra() == null ? new LinkedHashMap<>() : dto.getProductExtra());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("addressList", checkoutAddressList(userId));
        result.put("availablePaymentType", availablePaymentTypes());
        result.put("storeShippingType", storeShippingTypes(ctx, carts));
        result.put("cartList", carts);
        result.put("total", total);
        result.put("balance", getUserBalance(ctx.user));
        result.put("points", getUserPoints(ctx.user));
        result.put("availablePoints", getOrderAvailablePoints(rawProductAmount, ctx.user));
        result.put("couponList", couponList);
        result.put("useCouponIds", useCouponIds);
        result.put("selectUserCouponIds", selectUserCouponIds);
        result.put("tmplIds", miniProgramTemplateIds());
        result.put("flowType", ctx.flowType);
        result.put("item", item);
        return result;
    }

    @Override
    public Map<String, Object> update(Integer userId, CheckoutDTO dto) {
        if (dto == null) dto = new CheckoutDTO();
        Ctx ctx = new Ctx();
        ctx.userId = userId;
        ctx.user = loadUser(userId);
        ctx.flowType = dto.getFlowType() == null ? 1 : dto.getFlowType();
        applyRawParams(ctx, dto);

        // 先按无附加属性更新前的购物车校验 usePoint
        List<Integer> couponIds = dto.getUseCouponIds() == null ? new ArrayList<>() : dto.getUseCouponIds();
        Map<String, Object> cart = cartService.checkoutCart(userId, ctx.flowType, false, couponIds);
        BigDecimal rawProductAmount = dec(cartTotalOf(cart).get("productAmount"));
        initSet(ctx, dto, rawProductAmount);

        // 附加属性变更：更新购物车 extra_sku_data
        boolean extraChanged = applyProductExtra(userId, dto.getProductExtra());
        if (extraChanged) {
            cart = cartService.checkoutCart(userId, ctx.flowType, false, couponIds);
        }
        List<Map<String, Object>> carts = cartsOf(cart);
        if (carts.isEmpty()) {
            throw new IllegalStateException("您还未选择商品！");
        }
        resolveShippingTypes(ctx, carts);
        Map<String, Object> total = getTotalFee(ctx, cart);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("storeShippingType", storeShippingTypes(ctx, carts));
        result.put("availablePaymentType", availablePaymentTypes());
        result.put("cartList", carts);
        result.put("total", total);
        result.put("availablePoints", getOrderAvailablePoints(rawProductAmount, ctx.user));
        result.put("addressList", checkoutAddressList(userId));
        return result;
    }

    @Override
    public Map<String, Object> updateCoupon(Integer userId, CheckoutDTO dto) {
        if (dto == null) dto = new CheckoutDTO();
        Ctx ctx = new Ctx();
        ctx.userId = userId;
        ctx.user = loadUser(userId);
        ctx.flowType = dto.getFlowType() == null ? 1 : dto.getFlowType();
        applyRawParams(ctx, dto);

        List<Integer> reqCouponIds = dto.getUseCouponIds() == null ? new ArrayList<>() : dto.getUseCouponIds();
        boolean useDefaultCoupon = dto.getUseDefaultCouponIds() != null && dto.getUseDefaultCouponIds() == 1
                && reqCouponIds.isEmpty();

        Map<String, Object> cart = cartService.checkoutCart(userId, ctx.flowType, useDefaultCoupon, reqCouponIds);
        List<Map<String, Object>> carts = cartsOf(cart);
        if (carts.isEmpty()) {
            throw new IllegalStateException("您还未选择商品！");
        }
        BigDecimal rawProductAmount = dec(cartTotalOf(cart).get("productAmount"));
        initSet(ctx, dto, rawProductAmount);

        List<Integer> useCouponIds = new ArrayList<>();
        List<Integer> selectUserCouponIds = new ArrayList<>();
        if (dto.getSelectUserCouponIds() != null) {
            selectUserCouponIds.addAll(dto.getSelectUserCouponIds());
        }
        if (useDefaultCoupon) {
            for (Map<String, Object> store : carts) {
                Map<String, Object> used = mapOf(store.get("usedPromotions"));
                for (Object pv : used.values()) {
                    Map<String, Object> promo = mapOf(pv);
                    if (intVal(promo.get("type"), 0) != 2) continue;
                    Integer couponId = toInt(promo.get("couponId"));
                    if (couponId == null) continue;
                    useCouponIds.add(couponId);
                    int userCouponId = getUserCouponIdByCouponId(userId, couponId);
                    if (userCouponId > 0) selectUserCouponIds.add(userCouponId);
                }
            }
        } else {
            useCouponIds.addAll(reqCouponIds);
        }

        resolveShippingTypes(ctx, carts);
        Map<String, Object> total = getTotalFee(ctx, cart);
        Map<String, Object> couponList = getCouponListByPromotion(ctx, cart, useCouponIds, selectUserCouponIds);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("couponList", couponList);
        result.put("useCouponIds", useCouponIds);
        result.put("selectUserCouponIds", selectUserCouponIds);
        result.put("cartList", carts);
        result.put("availablePoints", getOrderAvailablePoints(rawProductAmount, ctx.user));
        result.put("total", total);
        return result;
    }

    private void applyRawParams(Ctx ctx, CheckoutDTO dto) {
        ctx.addressId = dto.getAddressId() == null ? 0 : dto.getAddressId();
        ctx.payTypeId = dto.getPayTypeId() == null ? 1 : dto.getPayTypeId();
        ctx.rawShippingType = dto.getShippingType() == null ? new LinkedHashMap<>() : dto.getShippingType();
        parseSelectedShippingTypes(ctx, ctx.rawShippingType);
        ctx.useCouponIds = dto.getUseCouponIds() == null ? new ArrayList<>() : new ArrayList<>(dto.getUseCouponIds());
        ctx.selectUserCouponIds = dto.getSelectUserCouponIds() == null
                ? new ArrayList<>() : new ArrayList<>(dto.getSelectUserCouponIds());
        ctx.buyerNote = dto.getBuyerNote() == null ? "" : dto.getBuyerNote();
        ctx.invoiceData = dto.getInvoiceData() == null ? new LinkedHashMap<>() : dto.getInvoiceData();
        ctx.productExtra = dto.getProductExtra() == null ? new LinkedHashMap<>() : dto.getProductExtra();
    }

    /** 对齐 OrderCheckService::initSet（地址选中、支付/配送、积分校验、余额、券） */
    private void initSet(Ctx ctx, CheckoutDTO dto, BigDecimal rawProductAmount) {
        // 地址
        if (ctx.addressId != null && ctx.addressId > 0) {
            UserAddress addr = userAddressMapper.selectOne(Wrappers.<UserAddress>lambdaQuery()
                    .eq(UserAddress::getUserId, ctx.userId)
                    .eq(UserAddress::getAddressId, ctx.addressId)
                    .last("limit 1"));
            if (addr == null) throw new IllegalStateException("收货地址不存在");
            userAddressMapper.update(null, Wrappers.<UserAddress>lambdaUpdate()
                    .eq(UserAddress::getUserId, ctx.userId)
                    .eq(UserAddress::getAddressId, ctx.addressId)
                    .set(UserAddress::getIsSelected, 1));
            userAddressMapper.update(null, Wrappers.<UserAddress>lambdaUpdate()
                    .eq(UserAddress::getUserId, ctx.userId)
                    .ne(UserAddress::getAddressId, ctx.addressId)
                    .set(UserAddress::getIsSelected, 0));
            ctx.address = addr;
        }

        // 积分
        int point = dto.getUsePoint() == null ? 0 : dto.getUsePoint();
        if (point > 0) {
            int available = Math.min(getAmountValuePoints(rawProductAmount),
                    ctx.user.getPoints() == null ? 0 : ctx.user.getPoints());
            if (available < point) {
                throw new IllegalStateException(integralName() + "不足或超过超出单次使用上限");
            }
            ctx.usePoint = point;
        } else {
            ctx.usePoint = 0;
        }

        // 余额
        BigDecimal balance = dto.getUseBalance() == null ? ZERO : dto.getUseBalance();
        if (balance.compareTo(ZERO) > 0) {
            BigDecimal userBalance = getUserBalance(ctx.user);
            if (userBalance.compareTo(balance) < 0) balance = userBalance;
            ctx.useBalance = balance;
            ctx.useBalanceOn = true;
        } else {
            ctx.useBalance = ZERO;
            ctx.useBalanceOn = false;
        }
    }

    private boolean applyProductExtra(Integer userId, Map<String, Object> productExtra) {
        if (productExtra == null || productExtra.isEmpty()) return false;
        Integer cartId = toInt(firstNonNull(productExtra, "cartId", "cart_id"));
        Object attrIds = firstNonNull(productExtra, "extraAttrIds", "extra_attr_ids");
        if (cartId == null || cartId <= 0) return false;
        String ids = attrIds == null ? "" : String.valueOf(attrIds);
        cartService.updateCartExtra(userId, cartId, ids);
        return true;
    }

    // ====================================================================== 配送方式

    private void parseSelectedShippingTypes(Ctx ctx, Map<String, Object> raw) {
        ctx.selectedShippingType.clear();
        if (raw == null) return;
        for (Map.Entry<String, Object> e : raw.entrySet()) {
            Integer shopId = toInt(e.getKey());
            if (shopId == null) shopId = 0;
            Map<String, Object> val = mapOf(e.getValue());
            int typeId = 0;
            int shop = shopId;
            String typeName = "";
            if (!val.isEmpty()) {
                typeId = intVal(firstNonNull(val, "typeId", "type_id", "id", "shippingTypeId"), 0);
                shop = intVal(firstNonNull(val, "shopId", "shop_id"), shopId);
                Object tn = firstNonNull(val, "typeName", "type_name", "shippingTypeName");
                typeName = tn == null ? "" : String.valueOf(tn);
            } else if (e.getValue() instanceof Number n) {
                typeId = n.intValue();
            } else if (e.getValue() != null && !String.valueOf(e.getValue()).isBlank()) {
                typeId = intVal(e.getValue(), 0);
            }
            ctx.selectedShippingType.put(shop, shippingTypeNode(typeId, shop, typeName));
        }
    }

    private Map<String, Object> shippingTypeNode(int typeId, int shopId, String typeName) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("typeId", typeId);
        node.put("shopId", shopId);
        node.put("typeName", typeName == null ? "" : typeName);
        return node;
    }

    /** 若某店铺未指定配送方式，默认取该店第一个可用配送方式（对齐前端初始化逻辑） */
    private void resolveShippingTypes(Ctx ctx, List<Map<String, Object>> carts) {
        if (carts == null) return;
        for (Map<String, Object> store : carts) {
            int shopId = intVal(store.get("shopId"), 0);
            if (!ctx.selectedShippingType.containsKey(shopId)) {
                Map<String, Object> item = defaultShippingType(shopId);
                ctx.selectedShippingType.put(shopId, shippingTypeNode(intVal(item.get("shippingTypeId"), 1),
                        shopId, str(item.get("shippingTypeName"))));
            }
        }
    }

    private Map<String, Object> defaultShippingType(int shopId) {
        Map<String, Object> item = new LinkedHashMap<>();
        ShippingType st = shippingTypeMapper.selectById(1);
        String name = configStore.raw("defaultLogisticsName");
        if (name == null || name.isBlank()) {
            name = st != null && st.getShippingTypeName() != null && !st.getShippingTypeName().isBlank()
                    ? st.getShippingTypeName() : "默认快递";
        }
        item.put("shippingTypeId", 1);
        item.put("shopId", shopId);
        item.put("shippingTypeName", name);
        item.put("shippingDefaultId", st == null || st.getShippingDefaultId() == null ? 0 : st.getShippingDefaultId());
        item.put("shippingTypeDesc", st == null || st.getShippingTypeDesc() == null ? "" : st.getShippingTypeDesc());
        item.put("shippingTimeDesc", st == null || st.getShippingTimeDesc() == null ? "" : st.getShippingTimeDesc());
        item.put("isSupportCod", st == null || st.getIsSupportCod() == null ? 0 : st.getIsSupportCod());
        item.put("sortOrder", st == null || st.getSortOrder() == null ? 0 : st.getSortOrder());
        return item;
    }

    private Map<String, Object> shippingTypeOut(Ctx ctx) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<Integer, Map<String, Object>> e : ctx.selectedShippingType.entrySet()) {
            out.put(String.valueOf(e.getKey()), e.getValue());
        }
        return out;
    }

    @Override
    public Map<String, Object> storeShippingTypes(Integer userId, CheckoutDTO dto) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (userId == null) return result;
        int flowType = dto == null || dto.getFlowType() == null ? 1 : dto.getFlowType();
        Map<String, Object> cart = cartService.checkoutCart(userId, flowType, true, null);
        return storeShippingTypes(null, cartsOf(cart));
    }

    /** 各店铺可用配送方式（对齐 PHP OrderCheckService::getStoreShippingType） */
    private Map<String, Object> storeShippingTypes(Ctx ctx, List<Map<String, Object>> carts) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (carts == null) return result;
        for (Map<String, Object> store : carts) {
            int shopId = intVal(store.get("shopId"), 0);
            result.put(String.valueOf(shopId), List.of(defaultShippingType(shopId)));
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> availablePaymentTypes() {
        boolean useOffline = configInt("useOffline", 0) == 1;
        List<Map<String, Object>> list = new ArrayList<>();
        Map<String, Object> online = new LinkedHashMap<>();
        online.put("typeId", 1);
        online.put("typeName", "在线支付");
        online.put("disabled", false);
        online.put("disabledDesc", "");
        online.put("isShow", true);
        list.add(online);
        Map<String, Object> offline = new LinkedHashMap<>();
        offline.put("typeId", 3);
        offline.put("typeName", "线下支付");
        offline.put("disabled", false);
        offline.put("disabledDesc", "");
        offline.put("isShow", useOffline);
        list.add(offline);
        return list;
    }

    /** 对齐 UserAuthorizeService::checkUserIsAuthorize（authorize_type=1 是否存在授权记录） */
    @Override
    public boolean hasWechatAuthorize(Integer userId) {
        if (userId == null) return false;
        return userAuthorizeMapper.selectCount(Wrappers.<UserAuthorize>lambdaQuery()
                .eq(UserAuthorize::getUserId, userId)
                .eq(UserAuthorize::getAuthorizeType, 1)) > 0;
    }

    // ====================================================================== 金额 / 运费 / 积分

    private Map<String, Object> getTotalFee(Ctx ctx, Map<String, Object> cart) {
        Map<String, Object> cartTotal = cartTotalOf(cart);
        List<Map<String, Object>> carts = cartsOf(cart);
        Map<String, Object> total = new LinkedHashMap<>(cartTotal);
        total.put("paidAmount", ZERO);
        total.put("couponAmount", dec(cartTotal.get("discountCouponAmount")));
        total.put("serviceFee", dec(cartTotal.get("serviceFee")));
        total.put("discountAmount", dec(cartTotal.get("discountDiscountAmount")));
        total.put("exchangePoints", 0);
        total.put("pointsAmount", getPointValueAmount(ctx.usePoint));

        // 各店铺优惠统计
        Map<String, Object> extCoupon = new LinkedHashMap<>();
        Map<String, Object> extDiscount = new LinkedHashMap<>();
        for (Map<String, Object> store : carts) {
            int shopId = intVal(store.get("shopId"), 0);
            BigDecimal couponAmt = ZERO;
            BigDecimal discountAmt = ZERO;
            for (Object pv : mapOf(store.get("usedPromotions")).values()) {
                Map<String, Object> promo = mapOf(pv);
                BigDecimal amt = dec(promo.get("amount"));
                if (intVal(promo.get("type"), 0) == 2) couponAmt = couponAmt.add(amt);
                else discountAmt = discountAmt.add(amt);
            }
            extCoupon.put(String.valueOf(shopId), couponAmt);
            extDiscount.put(String.valueOf(shopId), discountAmt);
        }
        ctx.extension.put("coupon_amount", extCoupon);
        ctx.extension.put("discount_amount", extDiscount);

        // 积分兑换（flowType=3）：points_exchange 表当前为空/无兑换配置时不影响金额
        if (ctx.flowType == 3) {
            // TODO 后续接入 points_exchange 兑换配置后按 exchange_integral / points_deducted_amount 计算
        }

        // 运费
        resolveShippingTypes(ctx, carts);
        Map<String, Object> shippingFee = getShippingFee(ctx, cart);
        BigDecimal shippingTotal = dec(shippingFee.get("total"));
        Map<String, Object> storeShippingFee = mapOf(shippingFee.get("storeShippingFee"));
        total.put("shippingFee", shippingTotal);
        ctx.extension.put("shipping_fee", storeShippingFee);
        total.put("storeShippingFee", storeShippingFee);

        // 配送方式扩展信息
        Map<String, Object> extShippingType = new LinkedHashMap<>();
        for (Map.Entry<Integer, Map<String, Object>> e : ctx.selectedShippingType.entrySet()) {
            Map<String, Object> st = e.getValue();
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("type_id", intVal(st.get("typeId"), 0));
            node.put("type_name", str(st.get("typeName")));
            extShippingType.put(String.valueOf(e.getKey()), node);
        }
        ctx.extension.put("shipping_type", extShippingType);

        // 总金额
        BigDecimal totalAmount = dec(cartTotal.get("productAmount"))
                .add(shippingTotal)
                .add(dec(total.get("serviceFee")))
                .subtract(dec(total.get("pointsAmount")))
                .subtract(dec(total.get("discountAmount")))
                .subtract(dec(total.get("couponAmount")))
                .setScale(2, RoundingMode.HALF_UP);
        if (totalAmount.compareTo(ZERO) < 0) totalAmount = ZERO.setScale(2, RoundingMode.HALF_UP);
        total.put("totalAmount", totalAmount);
        total.put("orderSendPoint", getOrderSendPoint(totalAmount, ctx.user));

        // 余额
        if (ctx.useBalanceOn) {
            BigDecimal userBalance = getUserBalance(ctx.user);
            if (totalAmount.compareTo(userBalance) < 0) userBalance = totalAmount;
            total.put("balance", userBalance.setScale(2, RoundingMode.HALF_UP));
        } else {
            total.put("balance", ZERO.setScale(2, RoundingMode.HALF_UP));
        }
        BigDecimal unpaid = totalAmount.subtract(dec(total.get("balance"))).setScale(2, RoundingMode.HALF_UP);
        total.put("unpaidAmount", unpaid);
        return total;
    }

    /** 对齐 PHP OrderCheckService::getShippingFee（按件/按重阶梯运费 + 包邮 + 会员免邮 + 固定运费） */
    private Map<String, Object> getShippingFee(Ctx ctx, Map<String, Object> cart) {
        List<Map<String, Object>> carts = cartsOf(cart);
        BigDecimal cartProductAmount = dec(cartTotalOf(cart).get("productAmount"));
        List<Integer> regionIds = getRegionIds(ctx);

        boolean freeShipping = false;
        List<UserRank> ranks = userRankMapper.selectList(null);
        int userRankId = ctx.user.getRankId() == null ? 0 : ctx.user.getRankId();
        for (UserRank r : ranks) {
            if (r.getRankId() != null && r.getRankId() == userRankId
                    && r.getFreeShipping() != null && r.getFreeShipping() == 1) {
                freeShipping = true;
                break;
            }
        }

        Map<Integer, BigDecimal> storeShippingFee = new LinkedHashMap<>();
        Map<Integer, Map<Integer, TplAgg>> data = new LinkedHashMap<>();
        BigDecimal total = ZERO;
        for (Map<String, Object> store : carts) {
            int shopId = intVal(store.get("shopId"), 0);
            int noShipping = intVal(store.get("noShipping"), 1);
            storeShippingFee.put(shopId, ZERO);
            if (freeShipping || noShipping == 1) continue;
            int defaultTplId = getDefaultShippingTplId(shopId);
            List<Map<String, Object>> items = listOf(store.get("carts"));
            for (Map<String, Object> item : items) {
                BigDecimal fixedFee = dec(item.get("fixedShippingFee"));
                if (intVal(item.get("fixedShippingType"), 0) == 1) {
                    storeShippingFee.put(shopId, storeShippingFee.get(shopId).add(fixedFee));
                    total = total.add(fixedFee);
                    continue;
                }
                int tplId = intVal(item.get("shippingTplId"), 0);
                if (tplId <= 0) tplId = defaultTplId;
                TplAgg agg = data.computeIfAbsent(shopId, k -> new LinkedHashMap<>())
                        .computeIfAbsent(tplId, k -> new TplAgg());
                if (intVal(item.get("freeShipping"), 0) == 0) {
                    int qty = intVal(item.get("quantity"), 0);
                    agg.weight = agg.weight.add(dec(item.get("productWeight")).multiply(BigDecimal.valueOf(qty)));
                    agg.count += qty;
                }
            }
        }

        for (Map.Entry<Integer, Map<Integer, TplAgg>> shopEntry : data.entrySet()) {
            int shopId = shopEntry.getKey();
            Map<String, Object> selected = ctx.selectedShippingType.get(shopId);
            int typeId = selected == null ? 0 : intVal(selected.get("typeId"), 0);
            for (Map.Entry<Integer, TplAgg> tplEntry : shopEntry.getValue().entrySet()) {
                int tplId = tplEntry.getKey();
                TplAgg agg = tplEntry.getValue();
                List<ShippingTplInfo> infos = shippingTplInfoMapper.selectList(
                        new LambdaQueryWrapper<ShippingTplInfo>()
                                .eq(ShippingTplInfo::getShippingTypeId, typeId)
                                .eq(ShippingTplInfo::getShippingTplId, tplId)
                                .orderByAsc(ShippingTplInfo::getId));
                ShippingTplInfo tplInfo = null;
                for (ShippingTplInfo info : infos) {
                    if (info.getIsDefault() != null && info.getIsDefault() == 1) {
                        tplInfo = info;
                    } else if (fetchRegion(regionIds, info.getRegionData())) {
                        tplInfo = info;
                    }
                }
                if (tplInfo == null) continue;
                BigDecimal fee = agg.count > 0 ? dec(tplInfo.getStartPrice()) : ZERO;
                BigDecimal freePrice = dec(tplInfo.getFreePrice());
                boolean isFree = tplInfo.getIsFree() != null && tplInfo.getIsFree() == 1;
                if (cartProductAmount.compareTo(freePrice) >= 0 || isFree) {
                    fee = ZERO;
                } else {
                    int pricingType = tplInfo.getPricingType() == null ? 0 : tplInfo.getPricingType();
                    BigDecimal startNumber = dec(tplInfo.getStartNumber());
                    BigDecimal addNumber = dec(tplInfo.getAddNumber());
                    BigDecimal addPrice = dec(tplInfo.getAddPrice());
                    if (pricingType == 1) {
                        // 按件计费
                        BigDecimal diff = BigDecimal.valueOf(agg.count).subtract(startNumber);
                        if (diff.compareTo(ZERO) > 0 && addNumber.compareTo(ZERO) > 0) {
                            int n = diff.divideToIntegralValue(addNumber).intValue();
                            fee = fee.add(addPrice.multiply(BigDecimal.valueOf(n)));
                        }
                    } else if (pricingType == 2) {
                        // 按重量计费
                        BigDecimal diff = agg.weight.subtract(startNumber);
                        if (diff.compareTo(ZERO) > 0 && addNumber.compareTo(ZERO) > 0) {
                            int n = diff.divideToIntegralValue(addNumber).intValue() + 1;
                            fee = fee.add(addPrice.multiply(BigDecimal.valueOf(n)));
                        }
                    }
                }
                fee = fee.setScale(2, RoundingMode.HALF_UP);
                total = total.add(fee);
                storeShippingFee.put(shopId, storeShippingFee.getOrDefault(shopId, ZERO).add(fee));
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total.setScale(2, RoundingMode.HALF_UP));
        Map<String, Object> storeFeeOut = new LinkedHashMap<>();
        for (Map.Entry<Integer, BigDecimal> e : storeShippingFee.entrySet()) {
            storeFeeOut.put(String.valueOf(e.getKey()), e.getValue().setScale(2, RoundingMode.HALF_UP));
        }
        result.put("storeShippingFee", storeFeeOut);
        return result;
    }

    private static class TplAgg {
        BigDecimal weight = ZERO;
        int count = 0;
    }

    /** 对齐 PHP OrderCheckService::fetchRegion：用户地区与运费模板地区求交集 */
    private boolean fetchRegion(List<Integer> regionIds, String regionData) {
        if (regionIds == null || regionIds.isEmpty() || regionData == null || regionData.isBlank()) return false;
        List<Integer> ids = new ArrayList<>(regionIds);
        if (!ids.isEmpty() && String.valueOf(ids.get(0)).length() < 3) ids.remove(0);
        if (ids.isEmpty()) return false;
        Map<String, Object> rd = parseJsonMap(regionData);
        Object area = rd.get("area_regions");
        if (area == null) area = rd.get("areaRegions");
        if (!(area instanceof List<?> provinces) || provinces.isEmpty()) return false;
        for (Integer id : ids) {
            if (id == null) continue;
            for (Object province : provinces) {
                if (province instanceof List<?> sub) {
                    for (Object v : sub) {
                        if (looseIntEquals(v, id)) return true;
                    }
                } else if (looseIntEquals(province, id)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean looseIntEquals(Object v, Integer id) {
        if (v == null || id == null) return false;
        Integer i = toInt(v);
        return i != null && i.intValue() == id.intValue();
    }

    private int getDefaultShippingTplId(int shopId) {
        ShippingTpl tpl = shippingTplMapper.selectOne(new LambdaQueryWrapper<ShippingTpl>()
                .eq(ShippingTpl::getShopId, shopId)
                .eq(ShippingTpl::getIsDefault, 1)
                .last("limit 1"));
        return tpl == null || tpl.getShippingTplId() == null ? 0 : tpl.getShippingTplId();
    }

    private List<Integer> getRegionIds(Ctx ctx) {
        if (ctx.userRegionIds != null) return ctx.userRegionIds;
        UserAddress address = getSelectedAddress(ctx);
        ctx.userRegionIds = address == null ? new ArrayList<>() : parseRegionIds(address.getRegionIds());
        return ctx.userRegionIds;
    }

    private int getAmountValuePoints(BigDecimal amount) {
        int scale = configInt("integralScale", 0);
        if (scale <= 0 || amount == null) return 0;
        return amount.multiply(HUNDRED).divide(BigDecimal.valueOf(scale), 0, RoundingMode.DOWN).intValue();
    }

    private BigDecimal getPointValueAmount(int point) {
        int scale = configInt("integralScale", 0);
        if (scale <= 0 || point <= 0) return ZERO.setScale(2, RoundingMode.HALF_UP);
        return BigDecimal.valueOf(point).multiply(BigDecimal.valueOf(scale))
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    private int getOrderAvailablePoints(BigDecimal rawProductAmount, User user) {
        int avail = getAmountValuePoints(rawProductAmount);
        int points = user == null || user.getPoints() == null ? 0 : user.getPoints();
        return Math.min(avail, points);
    }

    private int getOrderSendPoint(BigDecimal orderMoney, User user) {
        String raw = configStore.raw("orderSendPoint");
        double rate = 0;
        try {
            if (raw != null && !raw.isBlank()) rate = Double.parseDouble(raw.trim());
        } catch (Exception ignored) {
        }
        double points = rate > 0 ? Math.ceil(rate * dec(orderMoney).doubleValue()) : 0;
        int rankPoint = 1;
        if (user != null && user.getRankId() != null) {
            UserRank rank = userRankMapper.selectById(user.getRankId());
            if (rank != null && rank.getRankPoint() != null) {
                String rp = rank.getRankPoint().trim();
                try {
                    rankPoint = (int) Double.parseDouble(rp);
                } catch (Exception ignored) {
                }
            }
        }
        return (int) Math.ceil(points * rankPoint);
    }

    private BigDecimal getUserBalance(User user) {
        if (user == null || user.getBalance() == null || user.getBalance().compareTo(ZERO) <= 0) return ZERO;
        return user.getBalance();
    }

    private int getUserPoints(User user) {
        if (user == null || user.getPoints() == null || user.getPoints() <= 0) return 0;
        return user.getPoints();
    }

    private User loadUser(Integer userId) {
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null) throw new IllegalStateException("会员不存在");
        return user;
    }

    // ====================================================================== 优惠券列表

    private Map<String, Object> getCouponListByPromotion(Ctx ctx, Map<String, Object> cart,
                                                         List<Integer> useCouponIds, List<Integer> selectUserCouponIds) {
        List<Map<String, Object>> enableCoupons = new ArrayList<>();
        List<Map<String, Object>> disableCoupons = new ArrayList<>();
        int now = now();
        List<Map<String, Object>> carts = cartsOf(cart);

        Map<Integer, Coupon> couponCache = new HashMap<>();
        for (Map<String, Object> store : carts) {
            int shopId = intVal(store.get("shopId"), 0);
            List<UserCoupon> userCoupons = userCouponMapper.selectList(Wrappers.<UserCoupon>lambdaQuery()
                    .eq(UserCoupon::getUserId, ctx.userId)
                    .eq(UserCoupon::getOrderId, 0)
                    .eq(UserCoupon::getUsedTime, 0)
                    .le(UserCoupon::getStartDate, now)
                    .ge(UserCoupon::getEndDate, now));
            Map<String, Object> enableUse = mapOf(store.get("enableUsePromotion"));
            for (UserCoupon uc : userCoupons) {
                Coupon coupon = couponCache.computeIfAbsent(uc.getCouponId(),
                        id -> id == null ? null : couponMapper.selectById(id));
                if (coupon == null) continue;
                Integer couponShopId = coupon.getShopId() == null ? 0 : coupon.getShopId();
                if (couponShopId != shopId) continue;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", coupon.getCouponId());
                item.put("couponName", coupon.getCouponName());
                item.put("couponType", coupon.getCouponType());
                item.put("minOrderAmount", coupon.getMinOrderAmount());
                item.put("couponDesc", coupon.getCouponDesc());
                item.put("couponMoney", coupon.getCouponMoney());
                item.put("isGlobal", coupon.getIsGlobal());
                item.put("couponDiscount", coupon.getCouponDiscount());
                item.put("shopId", couponShopId);
                item.put("endDate", formatTime(uc.getEndDate()));
                item.put("couponId", uc.getCouponId());
                item.put("userCouponId", uc.getId());
                item.put("disableReason", "");
                item.put("disabled", false);
                item.put("selected", false);

                boolean enabled = false;
                if (!enableUse.isEmpty()) {
                    for (Object pv : enableUse.values()) {
                        Map<String, Object> promo = mapOf(pv);
                        Integer promoCouponId = toInt(firstNonNull(promo, "couponId", "coupon_id"));
                        if (promoCouponId != null && promoCouponId.equals(uc.getCouponId())) {
                            boolean selected = useCouponIds != null && useCouponIds.contains(uc.getCouponId())
                                    && selectUserCouponIds != null && selectUserCouponIds.contains(uc.getId());
                            item.put("selected", selected);
                            enabled = true;
                            break;
                        }
                    }
                }
                if (enabled) enableCoupons.add(item);
                else {
                    item.put("disabled", true);
                    disableCoupons.add(item);
                }
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("enableCoupons", enableCoupons);
        result.put("disableCoupons", disableCoupons);
        return result;
    }

    private int getUserCouponIdByCouponId(Integer userId, Integer couponId) {
        if (userId == null || couponId == null) return 0;
        int now = now();
        UserCoupon uc = userCouponMapper.selectOne(Wrappers.<UserCoupon>lambdaQuery()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getCouponId, couponId)
                .eq(UserCoupon::getOrderId, 0)
                .le(UserCoupon::getStartDate, now)
                .ge(UserCoupon::getEndDate, now)
                .orderByDesc(UserCoupon::getId)
                .last("limit 1"));
        return uc == null || uc.getId() == null ? 0 : uc.getId();
    }

    private List<String> miniProgramTemplateIds() {
        List<MessageTemplate> templates = messageTemplateMapper.selectList(
                Wrappers.<MessageTemplate>lambdaQuery()
                        .eq(MessageTemplate::getType, 2)
                        .isNotNull(MessageTemplate::getTemplateId)
                        .ne(MessageTemplate::getTemplateId, ""));
        List<String> ids = new ArrayList<>();
        for (MessageTemplate t : templates) {
            if (t.getTemplateId() != null && !t.getTemplateId().isEmpty()) ids.add(t.getTemplateId());
        }
        return ids;
    }

    // ====================================================================== 发票信息

    @Override
    public Object checkInvoice(Integer userId, Integer invoiceType, Integer titleType) {
        if (userId == null) return Boolean.FALSE;
        int it = invoiceType == null ? 0 : invoiceType;
        int tt = titleType == null ? 0 : titleType;
        LambdaQueryWrapper<OrderInvoice> qw = Wrappers.<OrderInvoice>lambdaQuery()
                .eq(OrderInvoice::getUserId, userId)
                .eq(OrderInvoice::getStatus, 1);
        if (it != 0) qw.eq(OrderInvoice::getInvoiceType, it);
        if (tt != 0) qw.eq(OrderInvoice::getTitleType, tt);
        qw.orderByDesc(OrderInvoice::getId).last("limit 1");
        OrderInvoice orderInvoice = orderInvoiceMapper.selectOne(qw);
        if (orderInvoice != null) return orderInvoice;
        if (tt == 2) {
            UserInvoice userInvoice = userInvoiceMapper.selectOne(Wrappers.<UserInvoice>lambdaQuery()
                    .eq(UserInvoice::getUserId, userId)
                    .eq(UserInvoice::getStatus, 1)
                    .orderByDesc(UserInvoice::getInvoiceId)
                    .last("limit 1"));
            if (userInvoice != null) return userInvoice;
        }
        return Boolean.FALSE;
    }

    // ====================================================================== 提交订单

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submit(Integer userId, CheckoutDTO dto) {
        if (dto == null) dto = new CheckoutDTO();
        if ("1".equals(configStore.raw("closeOrder"))) {
            throw new IllegalStateException("商城正在维护已停止下单！");
        }
        Ctx ctx = new Ctx();
        ctx.userId = userId;
        ctx.user = loadUser(userId);
        ctx.flowType = dto.getFlowType() == null ? 1 : dto.getFlowType();
        applyRawParams(ctx, dto);

        List<Integer> couponIds = dto.getUseCouponIds() == null ? new ArrayList<>() : new ArrayList<>(dto.getUseCouponIds());
        Map<String, Object> cart = cartService.checkoutCart(userId, ctx.flowType, false, couponIds);
        List<Map<String, Object>> carts = cartsOf(cart);
        if (carts.isEmpty()) {
            throw new IllegalStateException("购物车不存在此商品");
        }
        BigDecimal rawProductAmount = dec(cartTotalOf(cart).get("productAmount"));
        initSet(ctx, dto, rawProductAmount);
        resolveShippingTypes(ctx, carts);

        UserAddress address = getSelectedAddress(ctx);
        if (address == null) throw new IllegalStateException("请选择收货地址");
        ctx.address = address;

        Map<String, Object> total = getTotalFee(ctx, cart);

        // 构建订单项草稿 + 校验
        List<ItemDraft> drafts = new ArrayList<>();
        List<Integer> cartIds = new ArrayList<>();
        List<Map<String, Object>> orderAmountDetailList = new ArrayList<>();
        List<Map<String, Object>> orderCouponDetailList = new ArrayList<>();
        int defaultVendorId = 0;
        Map<String, Object> extShippingFee = mapOf(ctx.extension.get("shipping_fee"));

        for (Map<String, Object> store : carts) {
            int shopId = intVal(store.get("shopId"), 0);
            Map<String, Object> storeTotal = mapOf(store.get("total"));
            Map<String, Object> amtDetail = new LinkedHashMap<>();
            amtDetail.put("shopId", shopId);
            amtDetail.put("discountAmount", dec(storeTotal.get("discountDiscountAmount")));
            amtDetail.put("couponAmount", dec(storeTotal.get("discountCouponAmount")));
            amtDetail.put("timeDiscountAmount", dec(storeTotal.get("discountTimeDiscountAmount")));
            Object shipFee = extShippingFee.get(String.valueOf(shopId));
            amtDetail.put("shippingFee", shipFee == null ? "" : shipFee);
            orderAmountDetailList.add(amtDetail);

            Object cidsObj = storeTotal.get("couponIds");
            if (cidsObj instanceof List<?> cidList) {
                for (Object cid : cidList) {
                    Integer couponId = toInt(cid);
                    if (couponId == null) continue;
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("shopId", shopId);
                    row.put("couponId", couponId);
                    orderCouponDetailList.add(row);
                }
            }

            for (Map<String, Object> v : listOf(store.get("carts"))) {
                String productName = str(v.get("productName"));
                if (intVal(v.get("productStatus"), 1) == 0) {
                    throw new IllegalStateException(productName + " 商品已下架~");
                }
                int qty = intVal(v.get("quantity"), 0);
                if (intVal(v.get("stock"), 0) < qty) {
                    throw new IllegalStateException(productName + " 商品库存不足~");
                }
                Integer productId = toInt(v.get("productId"));
                Integer cartId = toInt(v.get("cartId"));
                cartService.checkProductLimit(userId, productId, qty, cartId == null ? 0 : cartId);

                cartIds.add(cartId == null ? 0 : cartId);
                defaultVendorId = intVal(v.get("vendorId"), 0);

                ItemDraft d = new ItemDraft();
                d.price = dec(v.get("price"));
                d.quantity = qty;
                d.productId = productId;
                d.productName = productName;
                d.productSn = str(v.get("productSn"));
                d.picThumb = str(v.get("picThumb"));
                d.skuId = intVal(v.get("skuId"), 0);
                d.skuData = v.get("skuData") == null ? new ArrayList<>() : v.get("skuData");
                d.productType = intVal(v.get("productType"), 1);
                d.shopId = shopId;
                d.type = intVal(v.get("type"), ctx.flowType);
                Object act = v.get("activityInfo");
                d.promotionDataJson = act == null ? "[]" : toJson(act);
                d.originPrice = dec(v.get("originPrice"));
                d.isSeckill = intVal(v.get("isSeckill"), 0);
                Object extraVal = v.get("extraSkuData");
                d.extraSkuDataJson = extraVal == null ? "[]" : toJson(extraVal);
                d.vendorProductId = intVal(v.get("vendorProductId"), 0);
                d.vendorId = intVal(v.get("vendorId"), 0);
                d.vendorProductSkuId = intVal(v.get("vendorProductSkuId"), 0);
                d.suppliersId = intVal(v.get("suppliersId"), 0);
                d.cardGroupName = cardGroupName(intVal(v.get("cardGroupId"), 0));

                // 卡密商品分配电子卡券
                if (d.productType == 3) {
                    List<ECard> cards = getNewCards(intVal(v.get("cardGroupId"), 0), qty);
                    if (cards.size() < qty) {
                        throw new IllegalStateException("电子卡券库存不足");
                    }
                    d.cards = cards;
                }
                drafts.add(d);
            }

            // 赠品
            for (Object gv : listOf(store.get("gift"))) {
                Map<String, Object> gift = mapOf(gv);
                ItemDraft d = new ItemDraft();
                d.price = ZERO;
                d.quantity = intVal(gift.get("num"), 1);
                d.productId = toInt(gift.get("productId"));
                d.productName = str(gift.get("productName"));
                d.productSn = str(gift.get("productSn"));
                d.picThumb = str(gift.get("picThumb"));
                d.skuId = intVal(gift.get("skuId"), 0);
                d.skuData = gift.get("skuData") == null ? new ArrayList<>() : gift.get("skuData");
                d.productType = intVal(gift.get("productType"), 1);
                d.shopId = intVal(gift.get("shopId"), shopId);
                d.type = intVal(gift.get("type"), 4);
                d.isGift = 1;
                d.giftMap = gift;
                d.promotionDataJson = toJson(gift);
                drafts.add(d);
            }
        }

        // 生成唯一订单号
        String orderSn = generateOrderSn();

        User user = ctx.user;
        Order order = new Order();
        order.setOrderSn(orderSn);
        order.setUserId(userId);
        order.setOrderStatus(0);
        order.setShippingStatus(0);
        order.setPayStatus(0);
        order.setAddTime(now());
        order.setConsignee(address.getConsignee());
        order.setRegionIds(address.getRegionIds() == null ? "[]" : address.getRegionIds());
        order.setRegionNames(address.getRegionNames() == null ? "[]" : address.getRegionNames());
        order.setAddress(address.getAddress() == null ? "" : address.getAddress());
        order.setAddressData(toJson(addressSnakeMap(address)));
        order.setMobile(address.getMobile());
        order.setEmail(address.getEmail());
        order.setBuyerNote(ctx.buyerNote);
        order.setPayTypeId(ctx.payTypeId);
        order.setUsePoints(ctx.usePoint);
        order.setReferrerUserId(user.getReferrerUserId() == null ? 0 : user.getReferrerUserId());
        order.setShopId(0);
        order.setIsStoreSplited(0);
        order.setTotalAmount(dec(total.get("totalAmount")));
        order.setPaidAmount(dec(total.get("paidAmount")));
        order.setUnpaidAmount(dec(total.get("unpaidAmount")));
        order.setProductAmount(dec(total.get("productAmount")));
        order.setCouponAmount(dec(total.get("couponAmount")));
        order.setPointsAmount(dec(total.get("pointsAmount")));
        order.setBalance(dec(total.get("balance")));
        order.setServiceFee(dec(total.get("serviceFee")));
        order.setShippingFee(dec(total.get("shippingFee")));
        order.setInvoiceFee(ZERO);
        order.setDiscountAmount(dec(total.get("discountAmount")));
        order.setOrderExtension(toJson(ctx.extension));
        order.setOrderSource(normalizeOrderSource(dto.getOrderSource()));
        order.setInvoiceData(hasInvoiceType(ctx.invoiceData) ? toJson(invoiceDataSnake(ctx.invoiceData)) : "[]");
        order.setIsExchangeOrder(intVal(total.get("exchangePoints"), 0) > 0 ? 1 : 0);
        order.setOrderType(ctx.flowType);
        order.setVendorId(defaultVendorId);
        order.setIsDel(0);
        if (carts.size() == 1) {
            int shopId = intVal(carts.get(0).get("shopId"), 0);
            order.setShopId(shopId);
            Map<String, Object> st = ctx.selectedShippingType.get(shopId);
            order.setShippingTypeId(st == null ? 0 : intVal(st.get("typeId"), 0));
            order.setShippingTypeName(st == null ? "" : str(st.get("typeName")));
        }
        orderMapper.insert(order);

        // 扣积分
        if (ctx.usePoint != null && ctx.usePoint > 0) {
            decPoints(ctx.usePoint, userId, "订单支付扣除" + integralName());
        }
        // 扣余额
        if (order.getBalance().compareTo(ZERO) > 0) {
            decBalance(order.getBalance(), userId, "订单支付扣除余额");
        }

        // 清购物车
        if (!cartIds.isEmpty()) {
            List<Integer> validCartIds = cartIds.stream().filter(id -> id > 0).toList();
            if (!validCartIds.isEmpty()) {
                cartService.removeItems(userId, validCartIds);
            }
        }

        // 核销优惠券（仅在产生优惠券优惠时）
        if (order.getCouponAmount().compareTo(ZERO) > 0) {
            useCoupons(ctx.useCouponIds, userId, order.getOrderId());
        }

        // 写订单项 + 扣库存/加销量
        for (ItemDraft d : drafts) {
            OrderItem oi = new OrderItem();
            oi.setOrderId(order.getOrderId());
            oi.setOrderSn(order.getOrderSn());
            oi.setUserId(userId);
            oi.setPrice(d.price);
            oi.setQuantity(d.quantity);
            oi.setProductId(d.productId);
            oi.setProductName(d.productName);
            oi.setProductSn(d.productSn);
            oi.setPicThumb(d.picThumb);
            oi.setSkuId(d.skuId);
            oi.setSkuData(d.skuData instanceof String s && s.startsWith("[") ? s : toJson(d.skuData));
            oi.setDeliveryQuantity(0);
            oi.setProductType(d.productType);
            oi.setIsGift(d.isGift);
            oi.setShopId(d.shopId);
            oi.setOriginPrice(d.originPrice);
            oi.setPromotionData(d.promotionDataJson);
            oi.setIsSeckill(d.isSeckill);
            oi.setExtraSkuData(d.extraSkuDataJson);
            oi.setSuppliersId(d.suppliersId);
            oi.setCardGroupName(d.cardGroupName);
            oi.setVendorProductId(d.vendorProductId);
            oi.setVendorProductSkuId(d.vendorProductSkuId);
            oi.setVendorId(d.vendorId);
            orderItemMapper.insert(oi);
            d.inserted = oi;

            applyStockAndSales(d);
        }

        // 订单日志
        OrderLog orderLog = new OrderLog();
        orderLog.setOrderId(order.getOrderId());
        orderLog.setOrderSn(order.getOrderSn());
        orderLog.setDescription("会员提交订单");
        orderLog.setAdminId(0);
        orderLog.setUserId(userId);
        orderLog.setLogTime(now());
        orderLog.setShopId(order.getShopId());
        orderLogMapper.insert(orderLog);

        // 金额明细 / 优惠券明细
        if (order.getDiscountAmount().compareTo(ZERO) != 0 || order.getCouponAmount().compareTo(ZERO) != 0) {
            for (Map<String, Object> row : orderAmountDetailList) {
                OrderAmountDetail detail = new OrderAmountDetail();
                detail.setOrderId(order.getOrderId());
                detail.setShopId(intVal(row.get("shopId"), 0));
                Object sf = row.get("shippingFee");
                detail.setShippingFee(sf instanceof BigDecimal b ? b : dec(sf));
                detail.setDiscountAmount(dec(row.get("discountAmount")));
                detail.setCouponAmount(dec(row.get("couponAmount")));
                detail.setTimeDiscountAmount(dec(row.get("timeDiscountAmount")));
                orderAmountDetailMapper.insert(detail);
            }
        }
        if (order.getCouponAmount().compareTo(ZERO) > 0) {
            for (Map<String, Object> row : orderCouponDetailList) {
                OrderCouponDetail detail = new OrderCouponDetail();
                detail.setOrderId(order.getOrderId());
                detail.setShopId(intVal(row.get("shopId"), 0));
                detail.setCouponId(intVal(row.get("couponId"), 0));
                detail.setCouponFee(ZERO);
                orderCouponDetailMapper.insert(detail);
            }
        }

        // 发票申请
        if (hasInvoiceType(ctx.invoiceData)) {
            Map<String, Object> inv = ctx.invoiceData;
            int invoiceType = intVal(firstNonNull(inv, "invoiceType", "invoice_type"), 0);
            int titleType = intVal(firstNonNull(inv, "titleType", "title_type"), 1);
            if (invoiceType == 2) titleType = 2;
            OrderInvoice oi = new OrderInvoice();
            oi.setUserId(userId);
            oi.setOrderId(order.getOrderId());
            oi.setInvoiceType(invoiceType);
            oi.setStatus(0);
            oi.setTitleType(titleType);
            oi.setCompanyName(str(firstNonNull(inv, "companyName", "company_name")));
            oi.setCompanyCode(str(firstNonNull(inv, "companyCode", "company_code")));
            oi.setCompanyAddress(str(firstNonNull(inv, "companyAddress", "company_address")));
            oi.setCompanyPhone(str(firstNonNull(inv, "companyPhone", "company_phone")));
            oi.setCompanyBank(str(firstNonNull(inv, "companyBank", "company_bank")));
            oi.setCompanyAccount(str(firstNonNull(inv, "companyAccount", "company_account")));
            oi.setMobile(str(firstNonNull(inv, "mobile")));
            oi.setEmail(str(firstNonNull(inv, "email")));
            String invoiceContent = str(firstNonNull(inv, "invoiceContent", "invoice_content"));
            oi.setInvoiceContent(invoiceContent.isEmpty() ? "商品明细" : invoiceContent);
            oi.setAmount(order.getTotalAmount());
            oi.setAddTime(now());
            orderInvoiceMapper.insert(oi);
            if (oi.getId() != null) {
                Map<String, Object> invSnake = invoiceDataSnake(ctx.invoiceData);
                invSnake.put("user_id", userId);
                invSnake.put("status", 0);
                invSnake.put("order_id", order.getOrderId());
                invSnake.put("amount", order.getTotalAmount());
                invSnake.put("title_type", titleType);
                order.setInvoiceData(toJson(invSnake));
                orderMapper.updateById(order);
            }
        }

        // 未付款金额为 0：重算金额并置已支付、分配卡券
        if (order.getUnpaidAmount().compareTo(ZERO) <= 0) {
            BigDecimal totalAmount = order.getProductAmount()
                    .add(order.getServiceFee())
                    .add(order.getShippingFee())
                    .add(order.getInvoiceFee() == null ? ZERO : order.getInvoiceFee())
                    .subtract(order.getPointsAmount())
                    .subtract(order.getDiscountAmount())
                    .subtract(order.getCouponAmount());
            BigDecimal paidAmount = order.getBalance()
                    .add(order.getOnlinePaidAmount() == null ? ZERO : order.getOnlinePaidAmount())
                    .add(order.getOfflinePaidAmount() == null ? ZERO : order.getOfflinePaidAmount());
            BigDecimal unpaidAmount = totalAmount.subtract(paidAmount);
            if (unpaidAmount.compareTo(ZERO) < 0) unpaidAmount = ZERO;
            BigDecimal unrefundAmount = paidAmount.subtract(totalAmount);
            if (unrefundAmount.compareTo(ZERO) < 0) unrefundAmount = ZERO;
            order.setTotalAmount(totalAmount);
            order.setPaidAmount(paidAmount);
            order.setUnpaidAmount(unpaidAmount);
            order.setUnrefundAmount(unrefundAmount);
            orderMapper.updateById(order);

            if (unpaidAmount.compareTo(ZERO) <= 0
                    && intVal(order.getOrderStatus(), 0) == 0
                    && intVal(order.getPayStatus(), 0) == 0) {
                order.setPayStatus(2);
                order.setPayTime(now());
                if (intVal(order.getOrderStatus(), 0) == 0) order.setOrderStatus(1);
                orderMapper.updateById(order);
                // TODO orderSuccessPoint（orderSendPoint 配置为0，当前不产生积分）
            }

            // 分配电子卡券
            for (ItemDraft d : drafts) {
                if (d.cards == null || d.cards.isEmpty() || d.inserted == null) continue;
                for (ECard card : d.cards) {
                    ECard upd = new ECard();
                    upd.setCardId(card.getCardId());
                    upd.setIsUse(1);
                    upd.setOrderId(order.getOrderId());
                    upd.setOrderItemId(d.inserted.getItemId());
                    upd.setUpTime(now());
                    eCardMapper.updateById(upd);
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderId", order.getOrderId());
        result.put("orderSn", order.getOrderSn());
        result.put("unpaidAmount", order.getUnpaidAmount());
        result.put("returnType", order.getUnpaidAmount() != null
                && order.getUnpaidAmount().compareTo(ZERO) > 0 ? 1 : 2);
        return result;
    }

    /** 对齐 PHP OrderCheckService::submit 中每个订单项扣库存/加销量 */
    private void applyStockAndSales(ItemDraft d) {
        int qty = d.quantity;
        Integer pid = d.productId;
        int skuId = d.skuId == null ? 0 : d.skuId;
        int now = now();

        // 秒杀销量/库存
        if (pid != null) {
            SeckillItem si = activeSeckillItem(pid, skuId, now);
            if (si != null) {
                seckillItemMapper.update(null, Wrappers.<SeckillItem>lambdaUpdate()
                        .eq(SeckillItem::getRecId, si.getRecId())
                        .setSql("seckill_sales = seckill_sales + " + qty));
                int curStock = si.getSeckillStock() == null ? 0 : si.getSeckillStock();
                int decQty = Math.min(qty, curStock);
                if (decQty > 0) {
                    seckillItemMapper.update(null, Wrappers.<SeckillItem>lambdaUpdate()
                            .eq(SeckillItem::getRecId, si.getRecId())
                            .setSql("seckill_stock = seckill_stock - " + decQty));
                }
            }
            // 商品销量
            productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                    .eq(Product::getProductId, pid)
                    .setSql("virtual_sales = virtual_sales + " + qty));
        }

        // 赠品扣赠品库存，其它扣 SKU/商品库存
        Integer giftId = d.isGift == 1 && d.giftMap != null
                ? toInt(firstNonNull(d.giftMap, "giftId", "gift_id")) : null;
        if (giftId != null && giftId > 0) {
            productGiftMapper.update(null, Wrappers.<ProductGift>lambdaUpdate()
                    .eq(ProductGift::getGiftId, giftId)
                    .setSql("gift_stock = gift_stock - " + qty));
        } else if (skuId > 0) {
            ProductSku sku = productSkuMapper.selectById(skuId);
            Integer skuProductId = sku != null ? sku.getProductId() : pid;
            if (skuProductId != null) {
                Product p = productMapper.selectById(skuProductId);
                if (p != null && p.getProductStock() != null && p.getProductStock() > 0) {
                    int newStock = Math.max(p.getProductStock() - qty, 0);
                    productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                            .eq(Product::getProductId, skuProductId)
                            .set(Product::getProductStock, newStock));
                }
            }
            int oldSkuStock = sku == null || sku.getSkuStock() == null ? 0 : sku.getSkuStock();
            int diff = oldSkuStock - qty;
            ProductInventoryLog log = new ProductInventoryLog();
            log.setProductId(skuProductId == null ? 0 : skuProductId);
            log.setSpecId(skuId);
            log.setNumber(Math.abs(diff));
            log.setAddTime(now);
            log.setOldNumber(oldSkuStock);
            log.setType(2);
            log.setChangeNumber(qty);
            log.setChangeDesc("下单扣减库存");
            log.setShopId(d.shopId == null ? 0 : d.shopId);
            productInventoryLogMapper.insert(log);
            productSkuMapper.update(null, Wrappers.<ProductSku>lambdaUpdate()
                    .eq(ProductSku::getSkuId, skuId)
                    .setSql("sku_stock = sku_stock - " + qty));
        } else if (pid != null) {
            Product p = productMapper.selectById(pid);
            int oldStock = p == null || p.getProductStock() == null ? 0 : p.getProductStock();
            int diff = oldStock - qty;
            ProductInventoryLog log = new ProductInventoryLog();
            log.setProductId(pid);
            log.setSpecId(0);
            log.setNumber(diff);
            log.setAddTime(now);
            log.setOldNumber(oldStock);
            log.setType(2);
            log.setChangeNumber(qty);
            log.setChangeDesc("下单扣减库存");
            log.setShopId(d.shopId == null ? 0 : d.shopId);
            productInventoryLogMapper.insert(log);
            productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                    .eq(Product::getProductId, pid)
                    .setSql("product_stock = product_stock - " + qty));
        }
    }

    private SeckillItem activeSeckillItem(Integer productId, int skuId, int now) {
        if (productId == null) return null;
        return seckillItemMapper.selectOne(new LambdaQueryWrapper<SeckillItem>()
                .eq(SeckillItem::getProductId, productId)
                .eq(SeckillItem::getSkuId, skuId)
                .le(SeckillItem::getSeckillStartTime, now)
                .ge(SeckillItem::getSeckillEndTime, now)
                .last("limit 1"));
    }

    private String cardGroupName(int groupId) {
        if (groupId <= 0) return "";
        ECardGroup group = eCardGroupMapper.selectById(groupId);
        return group == null || group.getGroupName() == null ? "" : group.getGroupName();
    }

    private List<ECard> getNewCards(int groupId, int quantity) {
        if (groupId <= 0 || quantity <= 0) return new ArrayList<>();
        return eCardMapper.selectList(new LambdaQueryWrapper<ECard>()
                .eq(ECard::getGroupId, groupId)
                .eq(ECard::getIsUse, 0)
                .orderByDesc(ECard::getCardId)
                .last("limit " + quantity));
    }

    private void decPoints(int point, Integer userId, String desc) {
        UserPointsLog log = new UserPointsLog();
        log.setUserId(userId);
        log.setPoints(point);
        log.setChangeType(2);
        log.setChangeDesc(desc);
        log.setChangeTime(now());
        userPointsLogMapper.insert(log);
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getUserId, userId)
                .setSql("points = points - " + point));
    }

    private void decBalance(BigDecimal balance, Integer userId, String desc) {
        User u = userMapper.selectById(userId);
        if (u == null) return;
        BigDecimal oldBalance = u.getBalance() == null ? ZERO : u.getBalance();
        BigDecimal newBalance = oldBalance.subtract(balance).setScale(2, RoundingMode.HALF_UP);
        BigDecimal frozen = u.getFrozenBalance() == null ? ZERO : u.getFrozenBalance();
        UserBalanceLog log = new UserBalanceLog();
        log.setUserId(userId);
        log.setChangeDesc(desc);
        log.setBalance(balance);
        log.setChangeType(2);
        log.setNewBalance(newBalance);
        log.setNewFrozenBalance(frozen);
        log.setAfterFrozenBalance(frozen);
        log.setBeforeFrozenBalance(frozen);
        log.setChangeTime(now());
        userBalanceLogMapper.insert(log);
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getUserId, userId)
                .set(User::getBalance, newBalance));
    }

    private void useCoupons(List<Integer> couponIds, Integer userId, Integer orderId) {
        if (couponIds == null) return;
        for (Integer couponId : couponIds) {
            if (couponId == null) continue;
            UserCoupon uc = userCouponMapper.selectOne(Wrappers.<UserCoupon>lambdaQuery()
                    .eq(UserCoupon::getCouponId, couponId)
                    .eq(UserCoupon::getUserId, userId)
                    .eq(UserCoupon::getOrderId, 0)
                    .last("limit 1"));
            if (uc == null) {
                throw new IllegalStateException("优惠券不存在");
            }
            UserCoupon upd = new UserCoupon();
            upd.setId(uc.getId());
            upd.setUsedTime(now());
            upd.setOrderId(orderId);
            userCouponMapper.updateById(upd);
        }
    }

    private String normalizeOrderSource(String clientType) {
        if (clientType == null) return "";
        return switch (clientType.trim()) {
            case "pc", "wechat", "h5", "miniProgram", "android", "ios", "app" -> clientType.trim();
            default -> "";
        };
    }

    private String generateOrderSn() {
        String prefix = LocalDateTime.now().format(ORDER_SN_FMT);
        Random random = new Random();
        for (int i = 0; i < 20; i++) {
            String sn = prefix + String.format("%08d", random.nextInt(100000000));
            Long count = orderMapper.selectCount(Wrappers.<Order>lambdaQuery().eq(Order::getOrderSn, sn));
            if (count == null || count == 0) return sn;
        }
        return prefix + String.format("%08d", random.nextInt(100000000));
    }

    private boolean hasInvoiceType(Map<String, Object> invoiceData) {
        if (invoiceData == null || invoiceData.isEmpty()) return false;
        Object v = firstNonNull(invoiceData, "invoiceType", "invoice_type");
        return v != null && intVal(v, 0) != 0;
    }

    private Map<String, Object> addressSnakeMap(UserAddress a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("address_id", a.getAddressId());
        m.put("address_tag", a.getAddressTag());
        m.put("user_id", a.getUserId());
        m.put("consignee", a.getConsignee());
        m.put("email", a.getEmail());
        m.put("region_ids", parseRegionIds(a.getRegionIds()));
        m.put("region_names", parseRegionNames(a.getRegionNames()));
        m.put("region_name", joinRegionName(parseRegionNames(a.getRegionNames())));
        m.put("address", a.getAddress());
        m.put("postcode", a.getPostcode());
        m.put("telephone", a.getTelephone());
        m.put("mobile", a.getMobile());
        m.put("is_default", a.getIsDefault() == null ? 0 : a.getIsDefault());
        m.put("is_selected", a.getIsSelected() == null ? 0 : a.getIsSelected());
        return m;
    }

    private Map<String, Object> invoiceDataSnake(Map<String, Object> inv) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title_type", intVal(firstNonNull(inv, "titleType", "title_type"), 1));
        m.put("invoice_type", intVal(firstNonNull(inv, "invoiceType", "invoice_type"), 0));
        m.put("company_name", str(firstNonNull(inv, "companyName", "company_name")));
        m.put("mobile", str(firstNonNull(inv, "mobile")));
        m.put("email", str(firstNonNull(inv, "email")));
        m.put("company_code", str(firstNonNull(inv, "companyCode", "company_code")));
        m.put("company_address", str(firstNonNull(inv, "companyAddress", "company_address")));
        m.put("company_phone", str(firstNonNull(inv, "companyPhone", "company_phone")));
        m.put("company_bank", str(firstNonNull(inv, "companyBank", "company_bank")));
        m.put("company_account", str(firstNonNull(inv, "companyAccount", "company_account")));
        return m;
    }

    // ====================================================================== 收货地址

    @Override
    public List<Map<String, Object>> checkoutAddressList(Integer userId) {
        List<UserAddress> list = userAddressMapper.selectList(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getUserId, userId)
                .orderByDesc(UserAddress::getIsSelected)
                .orderByDesc(UserAddress::getAddressId)
                .last("limit 10"));
        List<Map<String, Object>> result = new ArrayList<>();
        for (UserAddress a : list) result.add(addressToMap(a));
        return result;
    }

    @Override
    public Map<String, Object> addressPage(Integer userId, Integer page, Integer size) {
        int p = page == null || page < 1 ? 1 : page;
        int s = size == null || size < 1 ? 15 : size;
        Page<UserAddress> pg = new Page<>(p, s);
        Page<UserAddress> res = userAddressMapper.selectPage(pg, Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getUserId, userId)
                .orderByDesc(UserAddress::getIsSelected)
                .orderByDesc(UserAddress::getAddressId));
        List<Map<String, Object>> records = new ArrayList<>();
        for (UserAddress a : res.getRecords()) records.add(addressToMap(a));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", records);
        result.put("total", res.getTotal());
        return result;
    }

    @Override
    public Map<String, Object> addressDetail(Integer userId, Integer addressId) {
        UserAddress address = userAddressMapper.selectOne(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getAddressId, addressId)
                .eq(UserAddress::getUserId, userId)
                .last("limit 1"));
        if (address == null) throw new IllegalStateException("收货地址不存在");
        return addressToMap(address);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer createAddress(Integer userId, Map<String, Object> body) {
        Map<String, Object> b = body == null ? new LinkedHashMap<>() : body;
        validateAddressContact(b);
        String addressText = str(firstNonNull(b, "address"));

        UserAddress a = new UserAddress();
        a.setUserId(userId);
        a.setConsignee(str(firstNonNull(b, "consignee")));
        a.setEmail(str(firstNonNull(b, "email")));
        a.setMobile(str(firstNonNull(b, "mobile")));
        a.setTelephone(str(firstNonNull(b, "telephone")));
        a.setPostcode(str(firstNonNull(b, "postcode")));
        a.setAddressTag(str(firstNonNull(b, "addressTag", "address_tag")));
        a.setAddress(addressText);
        List<Integer> regionIds = parseRegionIdList(firstNonNull(b, "regionIds", "region_ids"));
        a.setRegionIds(regionIds.isEmpty() ? "[]" : toJson(regionIds));
        List<String> names = regionIds.isEmpty() ? parseRegionNamesFromValue(firstNonNull(b, "regionNames", "region_names"))
                : lookupRegionNames(regionIds);
        a.setRegionNames(toJson(names));
        int isDefault = intVal(firstNonNull(b, "isDefault", "is_default"), 0);
        a.setIsDefault(isDefault == 1 ? 1 : 0);
        if (isDefault == 1) clearDefault(userId, null);
        userAddressMapper.insert(a);
        return a.getAddressId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer updateAddress(Integer userId, Map<String, Object> body) {
        Map<String, Object> b = body == null ? new LinkedHashMap<>() : body;
        Integer id = toInt(firstNonNull(b, "id", "addressId", "address_id"));
        if (id == null || id <= 0) throw new IllegalStateException("#id错误");
        UserAddress exist = userAddressMapper.selectOne(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getAddressId, id)
                .eq(UserAddress::getUserId, userId)
                .last("limit 1"));
        if (exist == null) throw new IllegalStateException("收货地址不存在");
        validateAddressContact(b);

        UserAddress upd = new UserAddress();
        upd.setAddressId(id);
        if (b.containsKey("consignee")) upd.setConsignee(str(b.get("consignee")));
        if (b.containsKey("email")) upd.setEmail(str(b.get("email")));
        if (b.containsKey("mobile")) upd.setMobile(str(b.get("mobile")));
        if (b.containsKey("telephone")) upd.setTelephone(str(b.get("telephone")));
        if (b.containsKey("postcode")) upd.setPostcode(str(b.get("postcode")));
        if (b.containsKey("addressTag") || b.containsKey("address_tag")) {
            upd.setAddressTag(str(firstNonNull(b, "addressTag", "address_tag")));
        }
        if (b.containsKey("address")) upd.setAddress(str(b.get("address")));
        if (b.containsKey("regionIds") || b.containsKey("region_ids")) {
            List<Integer> regionIds = parseRegionIdList(firstNonNull(b, "regionIds", "region_ids"));
            upd.setRegionIds(regionIds.isEmpty() ? "[]" : toJson(regionIds));
            List<String> names = regionIds.isEmpty() ? new ArrayList<>() : lookupRegionNames(regionIds);
            upd.setRegionNames(toJson(names));
        }
        if (b.containsKey("isDefault") || b.containsKey("is_default")) {
            int isDefault = intVal(firstNonNull(b, "isDefault", "is_default"), 0);
            upd.setIsDefault(isDefault == 1 ? 1 : 0);
            if (isDefault == 1) clearDefault(userId, id);
        }
        userAddressMapper.updateById(upd);
        return id;
    }

    @Override
    public void deleteAddress(Integer userId, Integer addressId) {
        if (addressId == null || addressId <= 0) throw new IllegalStateException("#id错误");
        UserAddress address = userAddressMapper.selectOne(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getAddressId, addressId)
                .eq(UserAddress::getUserId, userId)
                .last("limit 1"));
        if (address == null) throw new IllegalStateException("收货地址不存在或无权限删除");
        userAddressMapper.deleteById(addressId);
    }

    @Override
    public void setAddressSelected(Integer userId, Integer addressId) {
        if (userId == null) return;
        userAddressMapper.update(null, Wrappers.<UserAddress>lambdaUpdate()
                .eq(UserAddress::getUserId, userId)
                .set(UserAddress::getIsSelected, 0));
        if (addressId != null && addressId > 0) {
            userAddressMapper.update(null, Wrappers.<UserAddress>lambdaUpdate()
                    .eq(UserAddress::getUserId, userId)
                    .eq(UserAddress::getAddressId, addressId)
                    .set(UserAddress::getIsSelected, 1));
        }
    }

    private void clearDefault(Integer userId, Integer excludeId) {
        Wrappers.<UserAddress>lambdaUpdate();
        var update = Wrappers.<UserAddress>lambdaUpdate()
                .eq(UserAddress::getUserId, userId)
                .set(UserAddress::getIsDefault, 0);
        if (excludeId != null) update.ne(UserAddress::getAddressId, excludeId);
        userAddressMapper.update(null, update);
    }

    private void validateAddressContact(Map<String, Object> b) {
        String addressText = str(firstNonNull(b, "address"));
        if (addressText.isBlank()) throw new IllegalStateException("收货地址名称不能为空");
        if (addressText.length() > 100) throw new IllegalStateException("收货地址名称最多100个字符");
        // 对齐 ThinkPHP Validate：email/mobile 未配置 require，值为空串时跳过校验
        String rawMobile = str(firstNonNull(b, "mobile"));
        if (!rawMobile.isEmpty()) {
            String mobile = rawMobile.replaceAll("[^0-9]", "");
            if (!mobile.matches("^1[3-9]\\d{9}$")) {
                throw new IllegalStateException("手机号格式不正确");
            }
        }
        String rawEmail = str(firstNonNull(b, "email"));
        if (!rawEmail.isEmpty() && !rawEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalStateException("邮箱格式不正确");
        }
    }

    /** 获取当前选中地址（is_selected=1 优先，否则第一条） */
    private UserAddress getSelectedAddress(Ctx ctx) {
        if (ctx.address != null && ctx.addressId != null && ctx.addressId > 0) return ctx.address;
        UserAddress selected = userAddressMapper.selectOne(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getUserId, ctx.userId)
                .eq(UserAddress::getIsSelected, 1)
                .orderByDesc(UserAddress::getAddressId)
                .last("limit 1"));
        if (selected == null) {
            selected = userAddressMapper.selectOne(Wrappers.<UserAddress>lambdaQuery()
                    .eq(UserAddress::getUserId, ctx.userId)
                    .orderByDesc(UserAddress::getAddressId)
                    .last("limit 1"));
        }
        if (selected != null) {
            ctx.address = selected;
            ctx.addressId = selected.getAddressId();
        }
        return selected;
    }

    private List<String> lookupRegionNames(List<Integer> regionIds) {
        List<String> names = new ArrayList<>();
        if (regionIds == null || regionIds.isEmpty()) return names;
        Map<Integer, String> nameMap = new HashMap<>();
        List<Region> regions = regionMapper.selectBatchIds(regionIds);
        if (regions != null) {
            for (Region r : regions) {
                if (r.getRegionId() != null) nameMap.put(r.getRegionId(), r.getRegionName());
            }
        }
        for (Integer id : regionIds) {
            String name = nameMap.get(id);
            if (name != null) names.add(name);
        }
        return names;
    }

    private Map<String, Object> addressToMap(UserAddress a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("addressId", a.getAddressId());
        m.put("addressTag", a.getAddressTag() == null ? "" : a.getAddressTag());
        m.put("userId", a.getUserId());
        m.put("consignee", a.getConsignee());
        m.put("email", a.getEmail());
        List<Integer> regionIds = parseRegionIds(a.getRegionIds());
        List<String> regionNames = parseRegionNames(a.getRegionNames());
        m.put("regionIds", regionIds);
        m.put("regionNames", regionNames);
        m.put("regionName", joinRegionName(regionNames));
        m.put("address", a.getAddress());
        m.put("postcode", a.getPostcode());
        m.put("telephone", a.getTelephone());
        m.put("mobile", a.getMobile());
        m.put("isDefault", a.getIsDefault() == null ? 0 : a.getIsDefault());
        m.put("isSelected", a.getIsSelected() == null ? 0 : a.getIsSelected());
        return m;
    }

    private String joinRegionName(List<String> names) {
        if (names == null || names.isEmpty()) return "";
        List<String> copy = new ArrayList<>(names);
        if (copy.size() >= 2 && Objects.equals(copy.get(0), copy.get(1))) copy.remove(1);
        return String.join(" ", copy);
    }

    private List<Integer> parseRegionIds(String raw) {
        List<Integer> result = new ArrayList<>();
        if (raw == null || raw.isBlank()) return result;
        String trimmed = raw.trim();
        try {
            Object parsed = objectMapper.readValue(trimmed, Object.class);
            if (parsed instanceof List<?> list) {
                for (Object o : list) {
                    Integer id = toInt(o);
                    if (id != null) result.add(id);
                }
                return result;
            }
            if (parsed instanceof Number n) {
                result.add(n.intValue());
                return result;
            }
            if (parsed instanceof String s) {
                return parseRegionIdsLoose(s);
            }
        } catch (Exception ignored) {
        }
        return parseRegionIdsLoose(trimmed);
    }

    private List<Integer> parseRegionIdList(Object raw) {
        List<Integer> result = new ArrayList<>();
        if (raw == null) return result;
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                Integer id = toInt(o);
                if (id != null) result.add(id);
            }
            return result;
        }
        if (raw instanceof Number n) {
            result.add(n.intValue());
            return result;
        }
        return parseRegionIds(String.valueOf(raw));
    }

    private List<Integer> parseRegionIdsLoose(String raw) {
        List<Integer> result = new ArrayList<>();
        if (raw == null) return result;
        for (String part : raw.split("[,，\\s]+")) {
            Integer id = toInt(part.replaceAll("[\\[\\]\"']", ""));
            if (id != null) result.add(id);
        }
        return result;
    }

    private List<String> parseRegionNames(String raw) {
        if (raw == null || raw.isBlank()) return new ArrayList<>();
        String trimmed = raw.trim();
        try {
            Object parsed = objectMapper.readValue(trimmed, Object.class);
            if (parsed instanceof List<?> list) {
                List<String> names = new ArrayList<>();
                for (Object o : list) {
                    if (o != null) names.add(String.valueOf(o));
                }
                return names;
            }
            if (parsed instanceof String s) {
                return splitRegionNames(s);
            }
        } catch (Exception ignored) {
        }
        return splitRegionNames(trimmed);
    }

    private List<String> parseRegionNamesFromValue(Object raw) {
        if (raw == null) return new ArrayList<>();
        if (raw instanceof List<?> list) {
            List<String> names = new ArrayList<>();
            for (Object o : list) if (o != null) names.add(String.valueOf(o));
            return names;
        }
        return parseRegionNames(String.valueOf(raw));
    }

    private List<String> splitRegionNames(String s) {
        String cleaned = s.replaceAll("[\\[\\]\"]", "").trim();
        if (cleaned.isEmpty()) return new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (String part : cleaned.split("[,，]+")) {
            String p = part.trim();
            if (p.isEmpty()) continue;
            if (p.contains(" ")) names.addAll(Arrays.stream(p.split("\\s+")).filter(x -> !x.isEmpty()).toList());
            else names.add(p);
        }
        return names;
    }

    // ====================================================================== 通用工具

    private String formatTime(Integer ts) {
        if (ts == null || ts <= 0) return "";
        return TIME_FMT.format(Instant.ofEpochSecond(ts).atZone(ZoneId.systemDefault()));
    }

    private int configInt(String code, int def) {
        String raw = configStore.raw(code);
        if (raw == null || raw.isBlank()) return def;
        try {
            return (int) Double.parseDouble(raw.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private String integralName() {
        String name = configStore.raw("integralName");
        return name == null || name.isBlank() ? "积分" : name;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapOf(Object v) {
        if (v instanceof Map<?, ?> m) return (Map<String, Object>) m;
        return new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> cartsOf(Map<String, Object> cart) {
        Object v = cart == null ? null : cart.get("carts");
        if (v instanceof List<?> l) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object o : l) if (o instanceof Map<?, ?> m) out.add((Map<String, Object>) m);
            return out;
        }
        return new ArrayList<>();
    }

    private Map<String, Object> cartTotalOf(Map<String, Object> cart) {
        return mapOf(cart == null ? null : cart.get("total"));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> listOf(Object v) {
        if (v instanceof List<?> l) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object o : l) if (o instanceof Map<?, ?> m) out.add((Map<String, Object>) m);
            return out;
        }
        return new ArrayList<>();
    }

    private Map<String, Object> parseJsonMap(String raw) {
        if (raw == null || raw.isBlank()) return new LinkedHashMap<>();
        try {
            Object parsed = objectMapper.readValue(raw, Object.class);
            if (parsed instanceof String s && s.trim().startsWith("{")) {
                parsed = objectMapper.readValue(s, Object.class);
            }
            if (parsed instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked")
                Map<String, Object> out = (Map<String, Object>) m;
                return out;
            }
        } catch (Exception ignored) {
        }
        return new LinkedHashMap<>();
    }

    private String toJson(Object v) {
        if (v == null) return "[]";
        try {
            return objectMapper.writeValueAsString(v);
        } catch (Exception e) {
            return "[]";
        }
    }

    private static Object firstNonNull(Map<?, ?> map, String... keys) {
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
            String s = String.valueOf(v).trim();
            if (s.isEmpty()) return null;
            return new BigDecimal(s).intValue();
        } catch (Exception e) {
            return null;
        }
    }

    private static int intVal(Object v, int def) {
        Integer i = toInt(v);
        return i == null ? def : i;
    }

    private static BigDecimal dec(Object v) {
        if (v == null) return ZERO;
        if (v instanceof BigDecimal b) return b;
        try {
            String s = String.valueOf(v).trim();
            if (s.isEmpty()) return ZERO;
            return new BigDecimal(s);
        } catch (Exception e) {
            return ZERO;
        }
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private int now() {
        return (int) (System.currentTimeMillis() / 1000);
    }
}
