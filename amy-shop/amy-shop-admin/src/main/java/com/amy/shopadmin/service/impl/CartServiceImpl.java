package com.amy.shopadmin.service.impl;

import com.amy.shopadmin.common.ShopConfigStore;
import com.amy.shopadmin.domain.dto.CartAddDTO;
import com.amy.shopadmin.domain.entity.Aftersales;
import com.amy.shopadmin.domain.entity.Cart;
import com.amy.shopadmin.domain.entity.Coupon;
import com.amy.shopadmin.domain.entity.Order;
import com.amy.shopadmin.domain.entity.OrderItem;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.domain.entity.ProductAttributes;
import com.amy.shopadmin.domain.entity.ProductGift;
import com.amy.shopadmin.domain.entity.ProductPromotion;
import com.amy.shopadmin.domain.entity.ProductSku;
import com.amy.shopadmin.domain.entity.Promotion;
import com.amy.shopadmin.domain.entity.Seckill;
import com.amy.shopadmin.domain.entity.SeckillItem;
import com.amy.shopadmin.domain.entity.TimeDiscount;
import com.amy.shopadmin.domain.entity.TimeDiscountItem;
import com.amy.shopadmin.domain.entity.User;
import com.amy.shopadmin.domain.entity.UserCoupon;
import com.amy.shopadmin.domain.entity.UserRank;
import com.amy.shopadmin.mapper.AftersalesMapper;
import com.amy.shopadmin.mapper.CartMapper;
import com.amy.shopadmin.mapper.CouponMapper;
import com.amy.shopadmin.mapper.OrderItemMapper;
import com.amy.shopadmin.mapper.OrderMapper;
import com.amy.shopadmin.mapper.ProductAttributesMapper;
import com.amy.shopadmin.mapper.ProductGiftMapper;
import com.amy.shopadmin.mapper.ProductMapper;
import com.amy.shopadmin.mapper.ProductPromotionMapper;
import com.amy.shopadmin.mapper.ProductSkuMapper;
import com.amy.shopadmin.mapper.PromotionMapper;
import com.amy.shopadmin.mapper.SeckillItemMapper;
import com.amy.shopadmin.mapper.SeckillMapper;
import com.amy.shopadmin.mapper.ShopMapper;
import com.amy.shopadmin.mapper.TimeDiscountItemMapper;
import com.amy.shopadmin.mapper.TimeDiscountMapper;
import com.amy.shopadmin.mapper.UserCouponMapper;
import com.amy.shopadmin.mapper.UserMapper;
import com.amy.shopadmin.mapper.UserRankMapper;
import com.amy.shopadmin.service.ICartService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 购物车服务实现：对齐 Tigshop PHP CartService（购物车列表按店铺分组、营销优惠计算、
 * 附加属性费用、加入/修改/勾选/删除/清空）。
 */
@Service
@RequiredArgsConstructor
public class CartServiceImpl implements ICartService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final CartMapper cartMapper;
    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;
    private final ProductAttributesMapper productAttributesMapper;
    private final ShopMapper shopMapper;
    private final PromotionMapper promotionMapper;
    private final SeckillMapper seckillMapper;
    private final SeckillItemMapper seckillItemMapper;
    private final CouponMapper couponMapper;
    private final TimeDiscountMapper timeDiscountMapper;
    private final TimeDiscountItemMapper timeDiscountItemMapper;
    private final ProductPromotionMapper productPromotionMapper;
    private final ProductGiftMapper productGiftMapper;
    private final UserCouponMapper userCouponMapper;
    private final UserMapper userMapper;
    private final UserRankMapper userRankMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final AftersalesMapper aftersalesMapper;
    private final ShopConfigStore shopConfigStore;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // ------------------------------------------------------------------ 购物车列表

    @Override
    public Map<String, Object> cartList(Integer userId, Boolean isChecked, Integer type, Integer productId) {
        return buildCartView(userId, isChecked, type, productId, true, null);
    }

    @Override
    public Map<String, Object> checkoutCart(Integer userId, Integer flowType, boolean useDefaultCoupon,
                                            List<Integer> useCouponIds) {
        int ft = flowType == null ? 1 : flowType;
        Map<String, Object> view = buildCartView(userId, true, ft, null, useDefaultCoupon, useCouponIds);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("carts", view.get("cartList"));
        result.put("total", view.get("total"));
        return result;
    }

    @Override
    public boolean updateCartExtra(Integer userId, Integer cartId, String extraAttrIds) {
        if (cartId == null || cartId <= 0) return false;
        Cart cart = cartMapper.selectById(cartId);
        if (cart == null) return false;
        List<Map<String, Object>> list = normalizeExtraSkuData(extraAttrIds, cart.getProductId());
        Cart upd = new Cart();
        upd.setCartId(cartId);
        upd.setExtraSkuData(list.isEmpty() ? "" : toJson(list));
        return cartMapper.updateById(upd) > 0;
    }

    @Override
    public void checkProductLimit(Integer userId, Integer productId, int quantity, int cartId) {
        if (productId == null) return;
        Product product = productMapper.selectById(productId);
        if (product == null) return;
        checkProductLimitNumber(product, userId, quantity, cartId);
    }

    private Map<String, Object> buildCartView(Integer userId, Boolean isChecked, Integer type, Integer productId,
                                              boolean useDefaultCoupon, List<Integer> inputCouponIds) {
        int cartType = type == null ? 1 : type;
        boolean applyPromotions = cartType == 1;
        int now = now();
        List<Map<String, Object>> rows = cartMapper.selectCartList(userId, isChecked, cartType, productId);

        // 批量加载商品与 SKU
        Set<Integer> productIds = new LinkedHashSet<>();
        Set<Integer> skuIds = new LinkedHashSet<>();
        for (Map<String, Object> row : rows) {
            Integer pid = toInt(row.get("product_id"));
            if (pid != null && pid > 0) productIds.add(pid);
            Integer sid = toInt(row.get("sku_id"));
            if (sid != null && sid > 0) skuIds.add(sid);
        }
        Map<Integer, Product> productMap = new HashMap<>();
        if (!productIds.isEmpty()) {
            for (Product p : productMapper.selectBatchIds(productIds)) {
                productMap.put(p.getProductId(), p);
            }
        }
        Map<Integer, ProductSku> skuMap = new HashMap<>();
        if (!skuIds.isEmpty()) {
            for (ProductSku s : productSkuMapper.selectBatchIds(skuIds)) {
                skuMap.put(s.getSkuId(), s);
            }
        }

        // 会员等级折扣
        BigDecimal rankDiscount = null;
        if (userId != null) {
            User user = userMapper.selectById(userId);
            if (user != null && user.getRankId() != null && user.getRankId() > 0) {
                UserRank rank = userRankMapper.selectById(user.getRankId());
                if (rank != null && rank.getDiscount() != null && rank.getDiscount().compareTo(ZERO) > 0) {
                    rankDiscount = rank.getDiscount();
                }
            }
        }

        Map<Integer, Map<String, Object>> groups = new LinkedHashMap<>();
        Map<Integer, List<ItemState>> groupStates = new LinkedHashMap<>();
        Map<Integer, String> shopTitleCache = new HashMap<>();
        Map<Integer, Map<String, Object>> extraAllCache = new HashMap<>();
        Map<Integer, ItemState> stateByCartId = new HashMap<>();
        BigDecimal totalProductAmount = ZERO;
        int totalCount = 0;
        int checkedCount = 0;

        for (Map<String, Object> row : rows) {
            int cartId = intVal(row.get("cart_id"), 0);
            int qty = intVal(row.get("quantity"), 0);
            if (qty <= 0) {
                // 兜底清理异常数量
                if (cartId > 0) cartMapper.deleteById(cartId);
                continue;
            }
            Integer pid = toInt(row.get("product_id"));
            Product product = pid == null ? null : productMap.get(pid);
            if (product == null) continue;
            int skuId = intVal(row.get("sku_id"), 0);
            ProductSku sku = skuId > 0 ? skuMap.get(skuId) : null;
            int shopId = product.getShopId() == null ? 0 : product.getShopId();
            String shopTitle = shopTitleCache.computeIfAbsent(shopId, id -> {
                String title = shopMapper.selectShopTitle(id);
                return title == null ? "" : title;
            });

            int productStatus = product.getProductStatus() == null ? 0 : product.getProductStatus();
            SeckillItem seckillItem = activeSeckillItem(product.getProductId(), skuId, now);

            BigDecimal price = product.getProductPrice() == null ? ZERO : product.getProductPrice();
            if (skuId > 0 && sku != null && sku.getSkuPrice() != null && sku.getSkuPrice().compareTo(ZERO) > 0) {
                price = sku.getSkuPrice();
            }
            if (seckillItem != null && seckillItem.getSeckillStock() != null && seckillItem.getSeckillStock() > 0
                    && seckillItem.getSeckillPrice() != null) {
                price = seckillItem.getSeckillPrice();
            } else if (rankDiscount != null) {
                price = price.multiply(rankDiscount).divide(BigDecimal.TEN, 2, RoundingMode.HALF_UP);
            }
            price = price.setScale(2, RoundingMode.HALF_UP);
            int stock = seckillItem != null
                    ? (seckillItem.getSeckillStock() == null ? 0 : seckillItem.getSeckillStock())
                    : (skuId > 0
                        ? (sku == null || sku.getSkuStock() == null ? 0 : sku.getSkuStock())
                        : (product.getProductStock() == null ? 0 : product.getProductStock()));

            boolean itemChecked = intVal(row.get("is_checked"), 0) == 1;
            boolean disabled = false;
            if (stock == 0 || productStatus == 0) {
                disabled = true;
                if (itemChecked) {
                    updateCartCheckStatus(cartId, 0);
                    itemChecked = false;
                }
            }
            boolean hasSku = sku != null;
            if (hasSku && skuId == 0) {
                stock = 0;
                disabled = true;
                if (itemChecked) {
                    updateCartCheckStatus(cartId, 0);
                    itemChecked = false;
                }
            }

            BigDecimal subtotal = price.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);
            String rawExtra = strVal(row.get("extra_sku_data"));
            List<Map<String, Object>> extraSkuData = normalizeExtraSkuData(rawExtra, product.getProductId());
            BigDecimal itemServiceFee = ZERO;
            for (Map<String, Object> extra : extraSkuData) {
                BigDecimal attrPrice = dec(extra.get("attrPrice"));
                BigDecimal totalAttr = attrPrice.multiply(BigDecimal.valueOf(qty))
                        .setScale(2, RoundingMode.HALF_UP);
                extra.put("totalAttrPrice", totalAttr);
                itemServiceFee = itemServiceFee.add(totalAttr);
            }
            itemServiceFee = itemServiceFee.setScale(2, RoundingMode.HALF_UP);

            List<Map<String, Object>> skuData;
            if (sku != null) {
                skuData = parseSkuData(sku.getSkuData());
            } else {
                skuData = parseSkuData(strVal(row.get("sku_data")));
            }

            Map<String, Object> view = new LinkedHashMap<>();
            view.put("cartId", cartId);
            view.put("userId", userId);
            view.put("productId", product.getProductId());
            view.put("productSn", strVal(row.get("product_sn")));
            view.put("productName", product.getProductName());
            view.put("picThumb", strVal(row.get("pic_thumb")).isEmpty()
                    ? product.getPicThumb() : strVal(row.get("pic_thumb")));
            view.put("marketPrice", dec(row.get("market_price")));
            view.put("originalPrice", dec(row.get("original_price")));
            view.put("quantity", qty);
            view.put("skuId", skuId);
            view.put("skuData", skuData);
            view.put("extraSkuData", extraSkuData);
            view.put("productType", product.getProductType() == null ? 1 : product.getProductType());
            view.put("isChecked", itemChecked);
            view.put("shopId", shopId);
            view.put("type", intVal(row.get("type"), cartType));
            view.put("shopTitle", shopTitle);
            view.put("productWeight", product.getProductWeight() == null ? ZERO : product.getProductWeight());
            view.put("shippingTplId", product.getShippingTplId() == null ? 0 : product.getShippingTplId());
            view.put("freeShipping", product.getFreeShipping() == null ? 0 : product.getFreeShipping());
            view.put("noShipping", product.getNoShipping() == null ? 0 : product.getNoShipping());
            view.put("fixedShippingType", product.getFixedShippingType() == null ? 0 : product.getFixedShippingType());
            view.put("fixedShippingFee", product.getFixedShippingFee() == null ? ZERO : product.getFixedShippingFee());
            view.put("productStatus", productStatus);
            view.put("price", price);
            view.put("originPrice", price);
            view.put("subtotal", subtotal);
            view.put("stock", stock);
            view.put("isDisabled", disabled);
            view.put("hasSku", hasSku);
            view.put("serviceFee", itemServiceFee);
            view.put("cardGroupId", product.getCardGroupId() == null ? 0 : product.getCardGroupId());
            view.put("vendorId", product.getVendorId() == null ? 0 : product.getVendorId());
            view.put("vendorProductId", product.getVendorProductId() == null ? 0 : product.getVendorProductId());
            view.put("vendorProductSkuId",
                    sku != null && sku.getVendorProductSkuId() != null ? sku.getVendorProductSkuId() : 0);
            view.put("suppliersId", product.getSuppliersId() == null ? 0 : product.getSuppliersId());
            view.put("salesmanId", intVal(row.get("salesman_id"), 0));
            Map<String, Object> extraAll = extraAllCache.computeIfAbsent(product.getProductId(),
                    this::buildExtraAllData);
            view.put("extraSkuAllData", extraAll);

            ItemState state = new ItemState();
            state.view = view;
            state.cartId = cartId;
            state.productId = product.getProductId();
            state.skuId = skuId;
            state.quantity = qty;
            state.shopId = shopId;
            state.type = cartType;
            state.checked = itemChecked;
            state.disabled = disabled;
            state.price = price;
            state.originPrice = price;
            state.subtotal = subtotal;
            state.serviceFee = itemServiceFee;
            state.product = product;
            stateByCartId.put(cartId, state);

            Map<String, Object> group = groups.computeIfAbsent(shopId, id -> {
                Map<String, Object> g = new LinkedHashMap<>();
                g.put("shopId", id);
                g.put("shopTitle", shopTitle);
                g.put("noShipping", 1);
                g.put("hasFixedShipping", 0);
                g.put("fixedShippingFee", ZERO);
                g.put("isChecked", false);
                g.put("carts", new ArrayList<Map<String, Object>>());
                g.put("gift", new ArrayList<>());
                g.put("usedPromotions", new LinkedHashMap<>());
                g.put("enableUsePromotion", new LinkedHashMap<>());
                g.put("total", new LinkedHashMap<>());
                return g;
            });
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> groupCarts = (List<Map<String, Object>>) group.get("carts");
            groupCarts.add(view);
            List<ItemState> states = groupStates.computeIfAbsent(shopId, id -> new ArrayList<>());
            states.add(state);

            if (product.getNoShipping() != null && product.getNoShipping() == 0) {
                group.put("noShipping", 0);
            }
            if (product.getFixedShippingType() != null && product.getFixedShippingType() == 1) {
                if (product.getFixedShippingFee() != null && product.getFixedShippingFee().compareTo(ZERO) > 0) {
                    BigDecimal fee = dec(group.get("fixedShippingFee")).add(product.getFixedShippingFee());
                    group.put("fixedShippingFee", fee);
                }
                group.put("hasFixedShipping", 1);
            }

            totalCount += qty;
            if (itemChecked) {
                checkedCount += qty;
                totalProductAmount = totalProductAmount.add(subtotal);
            }
        }

        Map<String, Object> total = new LinkedHashMap<>();
        total.put("productAmount", totalProductAmount.setScale(2, RoundingMode.HALF_UP));
        total.put("checkedCount", checkedCount);
        total.put("discounts", ZERO);
        total.put("discountAfter", ZERO);
        total.put("totalCount", totalCount);
        total.put("discountCouponAmount", ZERO);
        total.put("discountDiscountAmount", ZERO);
        total.put("discountSeckillAmount", ZERO);
        total.put("discountProductPromotionAmount", ZERO);
        total.put("discountTimeDiscountAmount", ZERO);
        total.put("serviceFee", ZERO);

        if (applyPromotions) {
            buildCartPromotion(groups, groupStates, stateByCartId, total, userId, now,
                    useDefaultCoupon, inputCouponIds);
        } else {
            // 非普通订单流程（对齐 PHP buildCartPromotion 中 flow_type != 1）：不参与营销活动，仅计算附加属性服务费
            BigDecimal svc = ZERO;
            for (List<ItemState> states : groupStates.values()) {
                for (ItemState st : states) {
                    if (st.checked) svc = svc.add(st.serviceFee);
                }
            }
            svc = svc.setScale(2, RoundingMode.HALF_UP);
            total.put("serviceFee", svc);
            total.put("discountAfter", dec(total.get("productAmount")).add(svc).setScale(2, RoundingMode.HALF_UP));
            for (Map.Entry<Integer, Map<String, Object>> ge : groups.entrySet()) {
                Map<String, Object> gt = new LinkedHashMap<>();
                gt.put("discountCouponAmount", ZERO);
                gt.put("discountSeckillAmount", ZERO);
                gt.put("discountTimeDiscountAmount", ZERO);
                gt.put("discountProductPromotionAmount", ZERO);
                gt.put("discountDiscountAmount", ZERO);
                gt.put("discounts", ZERO);
                gt.put("couponIds", new ArrayList<Integer>());
                ge.getValue().put("total", gt);
            }
        }

        // 组选中状态
        for (Map.Entry<Integer, List<ItemState>> entry : groupStates.entrySet()) {
            Map<String, Object> group = groups.get(entry.getKey());
            boolean all = true;
            for (ItemState st : entry.getValue()) {
                if (!st.disabled && !st.checked) {
                    all = false;
                    break;
                }
            }
            group.put("isChecked", all);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("cartList", new ArrayList<>(groups.values()));
        result.put("total", total);
        return result;
    }

    // ------------------------------------------------------------------ 数量统计

    @Override
    public int cartCount(Integer userId, Boolean isChecked, Integer type) {
        List<Map<String, Object>> rows = cartMapper.selectCartList(userId, isChecked,
                type == null ? 1 : type, null);
        int total = 0;
        for (Map<String, Object> row : rows) {
            int qty = intVal(row.get("quantity"), 0);
            if (qty > 0) total += qty;
        }
        return total;
    }

    // ------------------------------------------------------------------ 加入购物车

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Cart addToCart(Integer userId, CartAddDTO dto) {
        if (dto == null || dto.getId() == null) {
            throw new IllegalStateException("商品不存在");
        }
        Product product = productMapper.selectById(dto.getId());
        if (product == null) {
            throw new IllegalStateException("商品不存在");
        }
        if (product.getProductStatus() != null && product.getProductStatus() == 0) {
            throw new IllegalStateException("该商品已下架！");
        }
        int cartType = resolveCartType(product, dto.getType());
        boolean quick = dto.getIsQuick() != null && dto.getIsQuick() == 1;

        // 规格项：支持单个 skuId 或 skuItem 数组
        List<int[]> entries = parseSkuEntries(dto);
        if (entries.isEmpty()) {
            entries.add(new int[]{dto.getSkuId() == null ? 0 : dto.getSkuId(),
                    dto.getNumber() == null ? 1 : dto.getNumber()});
        }
        for (int[] e : entries) {
            if (e[1] < 1) throw new IllegalStateException("商品数量错误！");
        }

        // 附加属性
        List<Map<String, Object>> extraList = normalizeExtraSkuData(dto.getExtraAttrIds(), product.getProductId());
        String extraJson = extraList.isEmpty() ? "" : toJson(extraList);

        // 已存在购物车（同商品同类型）
        List<Cart> existingCarts = cartMapper.selectList(Wrappers.<Cart>lambdaQuery()
                .eq(Cart::getUserId, userId)
                .eq(Cart::getProductId, product.getProductId())
                .eq(Cart::getType, cartType));
        Set<Integer> entrySkuSet = new HashSet<>();
        for (int[] e : entries) entrySkuSet.add(e[0]);
        Map<Integer, Integer> existingQtyBySku = new HashMap<>();
        List<Integer> deleteIds = new ArrayList<>();
        for (Cart c : existingCarts) {
            int sid = c.getSkuId() == null ? 0 : c.getSkuId();
            if (entrySkuSet.contains(sid)) {
                existingQtyBySku.merge(sid, c.getQuantity() == null ? 0 : c.getQuantity(), Integer::sum);
                deleteIds.add(c.getCartId());
            }
        }

        List<Cart> toInsert = new ArrayList<>();
        int totalRequestQty = 0;
        for (int[] e : entries) {
            int skuId = e[0];
            int reqQty = e[1];
            totalRequestQty += reqQty;
            ProductSku sku = null;
            if (skuId > 0) {
                sku = productSkuMapper.selectById(skuId);
                if (sku == null || !product.getProductId().equals(sku.getProductId())) {
                    throw new IllegalStateException("规格不存在");
                }
            }
            int existQty = quick ? 0 : existingQtyBySku.getOrDefault(skuId, 0);
            int newQty = reqQty + existQty;
            int stock = getProductStock(product, skuId, now());
            if (newQty > stock) {
                throw new IllegalStateException("商品:" + product.getProductName() + " 已加购总数达库存上限");
            }

            Cart cart = new Cart();
            cart.setUserId(userId);
            cart.setProductId(product.getProductId());
            cart.setProductSn(product.getProductSn());
            cart.setPicThumb(product.getPicThumb());
            cart.setMarketPrice(product.getMarketPrice());
            BigDecimal originalPrice = product.getProductPrice() == null ? ZERO : product.getProductPrice();
            if (sku != null && sku.getSkuPrice() != null && sku.getSkuPrice().compareTo(ZERO) > 0) {
                originalPrice = sku.getSkuPrice();
            }
            cart.setOriginalPrice(originalPrice);
            cart.setQuantity(newQty);
            cart.setSkuId(skuId);
            cart.setSkuData(toJson(sku != null ? parseSkuData(sku.getSkuData()) : skuItemFor(dto, skuId)));
            cart.setExtraSkuData(extraJson);
            cart.setProductType(product.getProductType() == null ? 1 : product.getProductType());
            cart.setIsChecked(1);
            cart.setShopId(product.getShopId() == null ? 0 : product.getShopId());
            cart.setType(cartType);
            cart.setSalesmanId(dto.getSalesmanId() == null ? 0 : dto.getSalesmanId());
            cart.setUpdateTime(now());
            toInsert.add(cart);
        }

        // 购买数量限制
        checkProductLimitNumber(product, userId, totalRequestQty + (quick ? 0 : sumValues(existingQtyBySku)));
        // 库存已逐项校验
        if (!deleteIds.isEmpty()) {
            cartMapper.deleteBatchIds(deleteIds);
        }
        if (quick) {
            // 立即购买时取消其他购物车项选中
            Cart upd = new Cart();
            upd.setIsChecked(0);
            cartMapper.update(upd, Wrappers.<Cart>lambdaUpdate()
                    .eq(Cart::getUserId, userId).eq(Cart::getType, cartType));
        }
        Cart last = null;
        for (Cart c : toInsert) {
            cartMapper.insert(c);
            last = c;
        }
        return last;
    }

    private List<int[]> parseSkuEntries(CartAddDTO dto) {
        List<int[]> entries = new ArrayList<>();
        Object skuItem = dto.getSkuItem();
        List<?> list = null;
        if (skuItem instanceof List<?> l && !l.isEmpty()) {
            list = l;
        } else if (skuItem instanceof Map<?, ?> m && !m.isEmpty()) {
            list = List.of(m);
        }
        if (list == null) return entries;
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> m)) continue;
            Integer sid = toInt(firstNonNull(m, "skuId", "sku_id", "id"));
            int qty = intVal(firstNonNull(m, "num", "number", "quantity"), 1);
            if (sid == null) sid = dto.getSkuId() == null ? 0 : dto.getSkuId();
            entries.add(new int[]{sid, qty});
        }
        return entries;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> skuItemFor(CartAddDTO dto, int skuId) {
        Object skuItem = dto.getSkuItem();
        List<Map<String, Object>> result = new ArrayList<>();
        if (skuItem instanceof Map<?, ?> m) {
            Integer sid = toInt(firstNonNull(m, "skuId", "sku_id", "id"));
            if (sid == null || sid == skuId) {
                result.add(normalizeSkuItemMap((Map<String, Object>) m));
            }
        } else if (skuItem instanceof List<?> list) {
            for (Object o : list) {
                if (!(o instanceof Map<?, ?> m)) continue;
                Integer sid = toInt(firstNonNull(m, "skuId", "sku_id", "id"));
                if (sid == null ? skuId == 0 : sid == skuId) {
                    result.add(normalizeSkuItemMap((Map<String, Object>) m));
                }
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> normalizeSkuItemMap(Map<String, Object> m) {
        Map<String, Object> out = new LinkedHashMap<>();
        Object name = firstNonNull(m, "name", "skuName", "sku_name");
        Object value = firstNonNull(m, "value", "skuValue", "sku_value");
        out.put("name", name == null ? "" : String.valueOf(name));
        out.put("value", value == null ? "" : String.valueOf(value));
        return out;
    }

    // ------------------------------------------------------------------ 更新勾选 / 数量 / 删除 / 清空

    @Override
    public boolean updateCheck(Integer userId, List<Map<String, Object>> data) {
        if (data == null) return false;
        Set<Integer> owned = new HashSet<>();
        for (Cart c : cartMapper.selectList(Wrappers.<Cart>lambdaQuery().eq(Cart::getUserId, userId))) {
            owned.add(c.getCartId());
        }
        for (Map<String, Object> item : data) {
            Integer cartId = toInt(firstNonNull(item, "cartId", "cart_id"));
            if (cartId == null || !owned.contains(cartId)) continue;
            Integer checked = toInt(firstNonNull(item, "isChecked", "is_checked"));
            Cart upd = new Cart();
            upd.setCartId(cartId);
            upd.setIsChecked(checked != null && checked == 1 ? 1 : 0);
            cartMapper.updateById(upd);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateQuantity(Integer userId, Integer cartId, Integer quantity) {
        if (cartId == null || cartId <= 0) {
            throw new IllegalStateException("购物车不存在此商品");
        }
        if (quantity == null || quantity < 1) {
            throw new IllegalStateException("商品数量错误！");
        }
        Cart cart = cartMapper.selectById(cartId);
        if (cart == null || !userId.equals(cart.getUserId())) {
            throw new IllegalStateException("购物车不存在此商品");
        }
        Product product = productMapper.selectById(cart.getProductId());
        if (product == null) {
            throw new IllegalStateException("商品不存在");
        }
        int skuId = cart.getSkuId() == null ? 0 : cart.getSkuId();
        int stock = getProductStock(product, skuId, now());
        if (stock < quantity) {
            throw new IllegalStateException("库存不足！");
        }
        int change = quantity - (cart.getQuantity() == null ? 0 : cart.getQuantity());
        checkProductLimitNumber(product, userId, change, cartId);
        Cart upd = new Cart();
        upd.setCartId(cartId);
        upd.setQuantity(quantity);
        upd.setUpdateTime(now());
        return cartMapper.updateById(upd) > 0;
    }

    @Override
    public boolean removeItems(Integer userId, List<Integer> cartIds) {
        if (cartIds == null || cartIds.isEmpty()) {
            throw new IllegalStateException("#id错误");
        }
        cartMapper.delete(Wrappers.<Cart>lambdaQuery()
                .eq(Cart::getUserId, userId)
                .in(Cart::getCartId, cartIds));
        return true;
    }

    @Override
    public boolean clear(Integer userId) {
        cartMapper.delete(Wrappers.<Cart>lambdaQuery()
                .eq(Cart::getUserId, userId)
                .eq(Cart::getType, 1));
        return true;
    }

    // ------------------------------------------------------------------ 营销计算

    private void buildCartPromotion(Map<Integer, Map<String, Object>> groups,
                                    Map<Integer, List<ItemState>> groupStates,
                                    Map<Integer, ItemState> stateByCartId,
                                    Map<String, Object> total,
                                    Integer userId, int now,
                                    boolean useDefaultCoupon, List<Integer> inputCouponIds) {
        for (Map.Entry<Integer, List<ItemState>> ge : groupStates.entrySet()) {
            int shopId = ge.getKey();
            List<ItemState> states = ge.getValue();
            Map<String, Object> group = groups.get(shopId);
            if (states.isEmpty()) continue;

            List<PromoInst> promos = loadPromotions(shopId, now);
            Map<Integer, PromoInst> promoById = new LinkedHashMap<>();
            for (PromoInst pi : promos) promoById.put(pi.promotionId, pi);

            LinkedHashMap<Integer, PromoGroup> promoGroups = new LinkedHashMap<>();
            for (ItemState st : states) {
                List<Map<String, Object>> activity = new ArrayList<>();
                for (PromoInst pi : promos) {
                    if (pi.data == null) continue;
                    if (!matchesPromotion(pi.promotion, st.productId, st.skuId, st.shopId)) continue;
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("promotionId", pi.promotionId);
                    entry.put("promotionName", pi.promotion.getPromotionName());
                    entry.put("type", pi.type);
                    entry.put("shopId", pi.promotion.getShopId());
                    entry.put("relationId", pi.promotion.getRelationId());
                    entry.put("range", pi.promotion.getRange());
                    entry.put("rangeData", parseJsonList(pi.promotion.getRangeData()));
                    entry.put("skuIds", pi.promotion.getSkuIds() == null ? null : parseJsonList(pi.promotion.getSkuIds()));
                    entry.put("isAvailable", pi.promotion.getIsAvailable());
                    entry.put("isDelete", pi.isDelete ? 1 : 0);
                    entry.put("startTime", pi.promotion.getStartTime());
                    entry.put("endTime", pi.promotion.getEndTime());
                    entry.put("data", pi.data);
                    activity.add(entry);

                    PromoGroup pg = promoGroups.computeIfAbsent(pi.promotionId, id -> {
                        PromoGroup g = new PromoGroup();
                        g.promotionId = pi.promotionId;
                        g.type = pi.type;
                        g.data = pi.data;
                        g.isDelete = pi.isDelete;
                        return g;
                    });
                    Map<String, Object> line = new LinkedHashMap<>();
                    line.put("cartId", st.cartId);
                    line.put("productId", st.productId);
                    line.put("skuId", st.skuId);
                    line.put("price", st.price);
                    line.put("originPrice", st.originPrice);
                    line.put("subtotal", st.subtotal);
                    line.put("quantity", st.quantity);
                    pg.list.put(st.cartId, line);
                    pg.totalQuantity += st.quantity;
                    pg.totalSubtotal = pg.totalSubtotal.add(st.subtotal);
                }
                st.activityInfo = activity;
            }

            // 优惠券：默认模式选金额最大的一张已领取券；非默认模式尊重入参
            List<Integer> useCouponIds = new ArrayList<>();
            if (!useDefaultCoupon && inputCouponIds != null) {
                useCouponIds.addAll(inputCouponIds);
            }
            PromoGroup maxCoupon = null;
            BigDecimal maxCouponAmount = ZERO;
            boolean usingCoupon = "1".equals(shopConfigStore.raw("useCoupon"));
            for (PromoGroup pg : promoGroups.values()) {
                if (pg.type != 2) continue;
                Integer couponId = toInt(pg.data.get("couponId"));
                boolean received = couponId != null && userHasCoupon(userId, couponId, now);
                pg.data.put("isReceive", received ? 1 : 0);
                if (useDefaultCoupon && received) {
                    ParseResult pr = parseCoupon(pg, pg.data);
                    if (pr != null && pr.amount != null) {
                        if (maxCoupon == null || pr.amount.compareTo(maxCouponAmount) > 0) {
                            maxCoupon = pg;
                            maxCouponAmount = pr.amount;
                        }
                    }
                }
            }
            if (useDefaultCoupon && maxCoupon != null) {
                Integer couponId = toInt(maxCoupon.data.get("couponId"));
                if (couponId != null) useCouponIds.add(couponId);
            }
            if (!usingCoupon) useCouponIds.clear();

            // 按活动顺序应用
            Map<Integer, Map<String, Object>> usedPromotion = new LinkedHashMap<>();
            Map<Integer, Map<String, Object>> enableUsePromotion = new LinkedHashMap<>();
            Map<Integer, Map<String, Object>> giftMap = new LinkedHashMap<>();

            for (ItemState st : states) {
                List<Map<String, Object>> remaining = new ArrayList<>();
                if (st.checked) {
                    for (Map<String, Object> entry : st.activityInfo) {
                        int promotionId = intVal(entry.get("promotionId"), 0);
                        PromoInst pi = promoById.get(promotionId);
                        PromoGroup pg = promoGroups.get(promotionId);
                        if (pi == null || pg == null) continue;
                        int ptype = pi.type;
                        ParseResult pr = parsePromotion(pg, ptype, pi.data);
                        if (ptype == 1) {
                            st.view.put("isSeckill", 1);
                        }
                        if (ptype == 2 && pr != null) {
                            enableUsePromotion.put(promotionId, pr.promotion);
                            Integer couponId = toInt(pi.data.get("couponId"));
                            if (useCouponIds.isEmpty() || couponId == null || !useCouponIds.contains(couponId)) {
                                remaining.add(entry);
                                continue;
                            }
                        }
                        if (pr == null) {
                            remaining.add(entry);
                            continue;
                        }
                        pr.promotion.put("promotionId", promotionId);
                        pr.promotion.put("type", ptype);
                        if (usedPromotion.containsKey(promotionId)) {
                            remaining.add(entry);
                            continue;
                        }
                        usedPromotion.put(promotionId, pr.promotion);
                        if (pr.gift != null) {
                            giftMap.put(promotionId, pr.gift);
                        }
                        for (Map.Entry<Integer, BigDecimal> ce : pr.cartPrices.entrySet()) {
                            ItemState target = stateByCartId.get(ce.getKey());
                            if (target == null) continue;
                            BigDecimal newPrice = ceil2(ce.getValue());
                            target.price = newPrice;
                            target.subtotal = newPrice.multiply(BigDecimal.valueOf(target.quantity))
                                    .setScale(2, RoundingMode.HALF_UP);
                            target.view.put("price", target.price);
                            target.view.put("subtotal", target.subtotal);
                            // 同步更新各活动组中的价格（供后续活动计算使用）
                            for (PromoGroup g2 : promoGroups.values()) {
                                Map<String, Object> line = g2.list.get(target.cartId);
                                if (line != null) line.put("price", target.price);
                            }
                        }
                        remaining.add(entry);
                    }
                }
                st.activityInfo = remaining;
                if (!remaining.isEmpty()) {
                    st.view.put("activityInfo", remaining);
                } else {
                    st.view.remove("activityInfo");
                }
            }

            // 赠品数量计算（每满规则）
            if (!giftMap.isEmpty()) {
                BigDecimal shopTotal = ZERO;
                for (ItemState st : states) {
                    if (st.checked) {
                        shopTotal = shopTotal.add(st.originPrice.multiply(BigDecimal.valueOf(st.quantity)));
                    }
                }
                for (Map<String, Object> gift : giftMap.values()) {
                    int rulesType = intVal(gift.get("rulesType"), 0);
                    if (rulesType == 0) {
                        BigDecimal minAmount = dec(gift.get("minAmount"));
                        int num = intVal(gift.get("num"), 1);
                        if (minAmount.compareTo(ZERO) > 0) {
                            int times = shopTotal.divideToIntegralValue(minAmount).intValue();
                            gift.put("num", times * num);
                        }
                    }
                }
            }
            group.put("gift", new ArrayList<>(giftMap.values()));
            group.put("usedPromotions", new LinkedHashMap<>(usedPromotion));
            group.put("enableUsePromotion", new LinkedHashMap<>(enableUsePromotion));

            // 店铺/全局优惠统计
            Map<String, Object> groupTotal = new LinkedHashMap<>();
            groupTotal.put("discountCouponAmount", ZERO);
            groupTotal.put("discountSeckillAmount", ZERO);
            groupTotal.put("discountTimeDiscountAmount", ZERO);
            groupTotal.put("discountProductPromotionAmount", ZERO);
            groupTotal.put("discountDiscountAmount", ZERO);
            groupTotal.put("discounts", ZERO);
            groupTotal.put("couponIds", new ArrayList<Integer>());
            BigDecimal groupDiscounts = ZERO;

            for (Map<String, Object> promo : usedPromotion.values()) {
                int ptype = intVal(promo.get("type"), 0);
                BigDecimal amt = dec(promo.get("amount"));
                BigDecimal effective = amt;
                if (ptype == 2) {
                    Integer couponId = toInt(promo.get("couponId"));
                    if (couponId != null && useCouponIds.contains(couponId)) {
                        @SuppressWarnings("unchecked")
                        List<Integer> cids = (List<Integer>) groupTotal.get("couponIds");
                        cids.add(couponId);
                        groupTotal.put("discountCouponAmount",
                                dec(groupTotal.get("discountCouponAmount")).add(amt));
                        total.put("discountCouponAmount",
                                dec(total.get("discountCouponAmount")).add(amt));
                    } else {
                        effective = ZERO;
                    }
                } else if (ptype == 1) {
                    groupTotal.put("discountSeckillAmount",
                            dec(groupTotal.get("discountSeckillAmount")).add(amt));
                    total.put("discountSeckillAmount",
                            dec(total.get("discountSeckillAmount")).add(amt));
                } else if (ptype == 6) {
                    groupTotal.put("discountTimeDiscountAmount",
                            dec(groupTotal.get("discountTimeDiscountAmount")).add(amt));
                    total.put("discountTimeDiscountAmount",
                            dec(total.get("discountTimeDiscountAmount")).add(amt));
                } else if (ptype == 3 || ptype == 4 || ptype == 5) {
                    groupTotal.put("discountProductPromotionAmount",
                            dec(groupTotal.get("discountProductPromotionAmount")).add(amt));
                    total.put("discountProductPromotionAmount",
                            dec(total.get("discountProductPromotionAmount")).add(amt));
                }
                if (ptype != 2) {
                    groupTotal.put("discountDiscountAmount",
                            dec(groupTotal.get("discountDiscountAmount")).add(amt));
                    total.put("discountDiscountAmount",
                            dec(total.get("discountDiscountAmount")).add(amt));
                }
                groupDiscounts = groupDiscounts.add(effective);
                total.put("discounts", dec(total.get("discounts")).add(effective));
            }
            groupTotal.put("discounts", groupDiscounts.setScale(2, RoundingMode.HALF_UP));
            group.put("total", groupTotal);
        }

        // 合计
        BigDecimal productAmount = dec(total.get("productAmount"));
        BigDecimal discounts = dec(total.get("discounts")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal discountAfter = productAmount.subtract(discounts);
        if (discountAfter.compareTo(ZERO) < 0) discountAfter = ZERO;
        BigDecimal couponAmount = dec(total.get("discountCouponAmount"));
        if (couponAmount.compareTo(productAmount) > 0) couponAmount = productAmount;
        if (discounts.compareTo(productAmount) > 0) discounts = productAmount;
        total.put("discountCouponAmount", couponAmount.setScale(2, RoundingMode.HALF_UP));
        total.put("discountDiscountAmount", dec(total.get("discountDiscountAmount")).setScale(2, RoundingMode.HALF_UP));
        total.put("discountSeckillAmount", dec(total.get("discountSeckillAmount")).setScale(2, RoundingMode.HALF_UP));
        total.put("discountProductPromotionAmount",
                dec(total.get("discountProductPromotionAmount")).setScale(2, RoundingMode.HALF_UP));
        total.put("discountTimeDiscountAmount",
                dec(total.get("discountTimeDiscountAmount")).setScale(2, RoundingMode.HALF_UP));
        total.put("discounts", discounts);
        total.put("discountAfter", discountAfter.setScale(2, RoundingMode.HALF_UP));

        // 附加属性服务费
        BigDecimal totalServiceFee = ZERO;
        for (List<ItemState> states : groupStates.values()) {
            for (ItemState st : states) {
                if (st.checked) {
                    totalServiceFee = totalServiceFee.add(st.serviceFee);
                }
            }
        }
        totalServiceFee = totalServiceFee.setScale(2, RoundingMode.HALF_UP);
        total.put("serviceFee", totalServiceFee);
        total.put("discountAfter", dec(total.get("discountAfter")).add(totalServiceFee)
                .setScale(2, RoundingMode.HALF_UP));
    }

    private List<PromoInst> loadPromotions(int shopId, int now) {
        List<Promotion> promotions = promotionMapper.selectList(new LambdaQueryWrapper<Promotion>()
                .eq(Promotion::getIsAvailable, 1)
                .eq(Promotion::getShopId, shopId)
                .eq(Promotion::getIsDelete, 0)
                .and(w -> w.and(q -> q.le(Promotion::getStartTime, now).ge(Promotion::getEndTime, now))
                        .or().eq(Promotion::getStartTime, 0).or().eq(Promotion::getEndTime, 0))
                .last("order by field(type, 1, 6, 2, 3, 4, 5)"));
        List<PromoInst> result = new ArrayList<>();
        for (Promotion p : promotions) {
            PromoInst pi = new PromoInst();
            pi.promotion = p;
            pi.promotionId = p.getPromotionId();
            pi.type = p.getType() == null ? 0 : p.getType();
            pi.isDelete = p.getIsDelete() != null && p.getIsDelete() == 1;
            pi.data = resolvePromoData(p);
            result.add(pi);
        }
        return result;
    }

    private Map<String, Object> resolvePromoData(Promotion p) {
        int type = p.getType() == null ? 0 : p.getType();
        if (p.getRelationId() == null) return null;
        if (type == 1) {
            Seckill s = seckillMapper.selectById(p.getRelationId());
            return s == null ? null : seckillData(s);
        }
        if (type == 2) {
            Coupon c = couponMapper.selectById(p.getRelationId());
            if (c == null || (c.getIsDelete() != null && c.getIsDelete() == 1)) return null;
            return couponData(c);
        }
        if (type == 6) {
            TimeDiscount d = timeDiscountMapper.selectById(p.getRelationId());
            return d == null ? null : timeDiscountData(d);
        }
        if (type == 3 || type == 4 || type == 5) {
            ProductPromotion pp = productPromotionMapper.selectById(p.getRelationId());
            return pp == null ? null : productPromotionData(pp);
        }
        return null;
    }

    private boolean matchesPromotion(Promotion p, int productId, int skuId, int productShopId) {
        if (p.getShopId() != null && p.getShopId() != productShopId) return false;
        Integer range = p.getRange();
        List<Object> rangeData = parseJsonList(p.getRangeData());
        if (range != null) {
            if (range == 3 && !containsInt(rangeData, productId)) return false;
            if (range == 4 && containsInt(rangeData, productId)) return false;
        }
        if (skuId > 0) {
            List<Object> skuIds = parseJsonList(p.getSkuIds());
            if (!skuIds.isEmpty() && !containsInt(skuIds, skuId)) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ 各活动 parsePrice

    private ParseResult parsePromotion(PromoGroup pg, int type, Map<String, Object> data) {
        if (type == 1) return parseSeckill(pg, data);
        if (type == 2) return parseCoupon(pg, data);
        if (type == 6) return parseTimeDiscount(pg, data);
        if (type == 3 || type == 4 || type == 5) return parseProductPromotion(pg, data);
        return null;
    }

    private ParseResult parseSeckill(PromoGroup pg, Map<String, Object> data) {
        Integer seckillId = toInt(data.get("seckillId"));
        if (seckillId == null) return null;
        ParseResult r = new ParseResult();
        Map<String, Object> promo = new LinkedHashMap<>(data);
        promo.put("amount", ZERO);
        r.promotion = promo;
        r.amount = ZERO;
        for (Map.Entry<Integer, Map<String, Object>> e : pg.list.entrySet()) {
            int skuId = intVal(e.getValue().get("skuId"), 0);
            SeckillItem item = seckillItemMapper.selectOne(new LambdaQueryWrapper<SeckillItem>()
                    .eq(SeckillItem::getSeckillId, seckillId)
                    .eq(SeckillItem::getProductId, intVal(e.getValue().get("productId"), 0))
                    .eq(SeckillItem::getSkuId, skuId)
                    .last("limit 1"));
            if (item != null && item.getSeckillPrice() != null) {
                r.cartPrices.put(e.getKey(), item.getSeckillPrice());
            }
        }
        return r.cartPrices.isEmpty() ? null : r;
    }

    private ParseResult parseCoupon(PromoGroup pg, Map<String, Object> data) {
        if (intVal(data.get("isReceive"), 0) != 1) return null;
        int couponUnit = intVal(data.get("couponUnit"), 1);
        int reduceType = intVal(data.get("reduceType"), 1);
        BigDecimal minOrder = dec(data.get("minOrderAmount"));
        boolean satisfied;
        if (couponUnit == 1) {
            satisfied = minOrder.compareTo(pg.totalSubtotal) <= 0 || reduceType == 2;
        } else {
            satisfied = minOrder.compareTo(BigDecimal.valueOf(pg.totalQuantity)) <= 0;
        }
        if (!satisfied) return null;

        Map<String, Object> coupon = new LinkedHashMap<>(data);
        ParseResult r = new ParseResult();
        BigDecimal priceAmount = ZERO;
        for (Map<String, Object> line : pg.list.values()) {
            priceAmount = priceAmount.add(dec(line.get("price"))
                    .multiply(BigDecimal.valueOf(intVal(line.get("quantity"), 0))));
        }
        priceAmount = priceAmount.setScale(2, RoundingMode.HALF_UP);

        int couponType = intVal(data.get("couponType"), 1);
        if (couponType == 1) {
            BigDecimal couponMoney = dec(data.get("couponMoney"));
            BigDecimal discount;
            if (priceAmount.subtract(couponMoney).compareTo(ZERO) <= 0) {
                discount = ZERO;
                coupon.put("amount", couponMoney);
            } else {
                coupon.put("amount", couponMoney);
                discount = priceAmount.subtract(couponMoney)
                        .divide(priceAmount, 10, RoundingMode.HALF_UP);
            }
            for (Map.Entry<Integer, Map<String, Object>> e : pg.list.entrySet()) {
                r.cartPrices.put(e.getKey(), discount.multiply(dec(e.getValue().get("price"))));
            }
        } else {
            BigDecimal couponDiscount = dec(data.get("couponDiscount"));
            BigDecimal discountRate = couponDiscount.divide(BigDecimal.TEN, 10, RoundingMode.HALF_UP);
            BigDecimal amount = ZERO;
            for (Map.Entry<Integer, Map<String, Object>> e : pg.list.entrySet()) {
                BigDecimal p = dec(e.getValue().get("price"));
                BigDecimal qty = BigDecimal.valueOf(intVal(e.getValue().get("quantity"), 0));
                BigDecimal np = p.multiply(discountRate);
                BigDecimal diff = p.subtract(np).setScale(2, RoundingMode.HALF_UP);
                amount = amount.add(diff.multiply(qty));
            }
            amount = amount.setScale(2, RoundingMode.HALF_UP);
            BigDecimal maxOrder = dec(data.get("maxOrderAmount"));
            boolean capped = false;
            if (maxOrder.compareTo(ZERO) > 0 && amount.compareTo(maxOrder) > 0) {
                amount = maxOrder;
                capped = true;
            }
            if (amount.compareTo(priceAmount) > 0) {
                amount = priceAmount;
                capped = true;
            }
            if (capped && priceAmount.compareTo(ZERO) > 0) {
                // 超出优惠上限/不超过商品总额：按实际优惠金额等比例分摊到每件商品
                BigDecimal discountedAmount = priceAmount.subtract(amount);
                for (Map.Entry<Integer, Map<String, Object>> e : pg.list.entrySet()) {
                    BigDecimal p = dec(e.getValue().get("price"));
                    r.cartPrices.put(e.getKey(), p.multiply(discountedAmount)
                            .divide(priceAmount, 10, RoundingMode.HALF_UP));
                }
            } else {
                for (Map.Entry<Integer, Map<String, Object>> e : pg.list.entrySet()) {
                    r.cartPrices.put(e.getKey(), dec(e.getValue().get("price")).multiply(discountRate));
                }
            }
            coupon.put("amount", amount);
        }
        r.promotion = coupon;
        r.amount = dec(coupon.get("amount")).setScale(2, RoundingMode.HALF_UP);
        return r;
    }

    private ParseResult parseTimeDiscount(PromoGroup pg, Map<String, Object> data) {
        Integer discountId = toInt(data.get("discountId"));
        if (discountId == null) return null;
        List<TimeDiscountItem> items = timeDiscountItemMapper.selectList(
                new LambdaQueryWrapper<TimeDiscountItem>().eq(TimeDiscountItem::getDiscountId, discountId));
        Map<String, Object> promo = new LinkedHashMap<>(data);
        List<Map<String, Object>> itemMaps = new ArrayList<>();
        for (TimeDiscountItem item : items) itemMaps.add(timeDiscountItemMap(item));
        promo.put("item", itemMaps);
        ParseResult r = new ParseResult();
        r.promotion = promo;
        BigDecimal amount = null;
        for (Map.Entry<Integer, Map<String, Object>> e : pg.list.entrySet()) {
            int skuId = intVal(e.getValue().get("skuId"), 0);
            BigDecimal price = dec(e.getValue().get("price"));
            BigDecimal newPrice = null;
            for (TimeDiscountItem item : items) {
                List<Object> skuIds = parseJsonList(item.getSkuIds());
                if (!containsInt(skuIds, skuId)) continue;
                BigDecimal value = item.getValue() == null ? ZERO : item.getValue();
                int dtype = item.getDiscountType() == null ? 0 : item.getDiscountType();
                if (dtype == 3) newPrice = value;
                else if (dtype == 2) newPrice = price.subtract(value);
                else if (dtype == 1) newPrice = price.multiply(value).divide(BigDecimal.TEN, 10, RoundingMode.HALF_UP);
            }
            if (newPrice != null) {
                r.cartPrices.put(e.getKey(), newPrice);
                BigDecimal qty = BigDecimal.valueOf(intVal(e.getValue().get("quantity"), 0));
                amount = price.subtract(newPrice).multiply(qty).max(ZERO).setScale(2, RoundingMode.HALF_UP);
            }
        }
        if (r.cartPrices.isEmpty()) return null;
        r.amount = amount == null ? ZERO : amount;
        promo.put("amount", r.amount);
        return r;
    }

    @SuppressWarnings("unchecked")
    private ParseResult parseProductPromotion(PromoGroup pg, Map<String, Object> data) {
        int unit = intVal(data.get("unit"), 1);
        BigDecimal compareData = unit == 1 ? pg.totalSubtotal : BigDecimal.valueOf(pg.totalQuantity);
        BigDecimal minOrderAmount = dec(data.get("minOrderAmount"));
        if (minOrderAmount.compareTo(compareData) > 0) return null;

        List<Map<String, Object>> typeData = new ArrayList<>();
        Object rawTypeData = data.get("promotionTypeData");
        if (rawTypeData instanceof List<?> l) {
            for (Object o : l) {
                if (o instanceof Map<?, ?> m) typeData.add((Map<String, Object>) m);
            }
        }
        Map<String, Object> rule = null;
        for (Map<String, Object> rd : typeData) {
            BigDecimal minAmount = dec(pick(rd, "minAmount", "min_amount"));
            if (minAmount.compareTo(compareData) <= 0) rule = rd;
        }
        if (rule == null) return null;

        Map<String, Object> promo = new LinkedHashMap<>(data);
        ParseResult r = new ParseResult();
        r.promotion = promo;
        BigDecimal priceAmount = ZERO;
        for (Map<String, Object> line : pg.list.values()) {
            priceAmount = priceAmount.add(dec(line.get("price"))
                    .multiply(BigDecimal.valueOf(intVal(line.get("quantity"), 0))));
        }
        priceAmount = priceAmount.setScale(2, RoundingMode.HALF_UP);

        int ptype = intVal(data.get("promotionType"), 0);
        if (ptype == 1 || ptype == 2) {
            BigDecimal proportion;
            if (ptype == 1) {
                BigDecimal reduce = dec(pick(rule, "reduce", "reduce_amount"));
                BigDecimal totalDiscount;
                if (intVal(data.get("rulesType"), 0) == 1) {
                    totalDiscount = reduce;
                } else {
                    BigDecimal minAmount = dec(pick(rule, "minAmount", "min_amount"));
                    if (minAmount.compareTo(ZERO) > 0) {
                        totalDiscount = compareData.divideToIntegralValue(minAmount).multiply(reduce);
                    } else {
                        totalDiscount = ZERO;
                    }
                }
                if (totalDiscount.compareTo(priceAmount) >= 0) {
                    r.amount = priceAmount;
                    promo.put("amount", priceAmount);
                    proportion = ZERO;
                } else {
                    r.amount = totalDiscount.max(ZERO).setScale(2, RoundingMode.HALF_UP);
                    promo.put("amount", r.amount);
                    proportion = priceAmount.compareTo(ZERO) > 0
                            ? priceAmount.subtract(totalDiscount).divide(priceAmount, 10, RoundingMode.HALF_UP)
                            : ZERO;
                }
            } else {
                BigDecimal reduce = dec(pick(rule, "reduce", "discount"));
                proportion = reduce.divide(BigDecimal.TEN, 10, RoundingMode.HALF_UP);
                BigDecimal amount = pg.totalSubtotal
                        .multiply(BigDecimal.ONE.subtract(proportion))
                        .setScale(2, RoundingMode.HALF_UP);
                if (amount.compareTo(priceAmount) >= 0) amount = priceAmount;
                amount = amount.max(ZERO);
                r.amount = amount;
                promo.put("amount", amount);
            }
            for (Map.Entry<Integer, Map<String, Object>> e : pg.list.entrySet()) {
                r.cartPrices.put(e.getKey(), proportion.multiply(dec(e.getValue().get("price"))));
            }
        } else {
            // 满赠
            promo.put("amount", ZERO);
            r.amount = ZERO;
            Integer giftId = toInt(pick(rule, "giftId", "gift_id"));
            ProductGift gift = giftId == null ? null : productGiftMapper.selectById(giftId);
            if (gift != null && (gift.getGiftStock() == null || gift.getGiftStock() > 0)) {
                Map<String, Object> giftMap = new LinkedHashMap<>();
                giftMap.put("giftId", gift.getGiftId());
                giftMap.put("giftName", gift.getGiftName());
                giftMap.put("productId", gift.getProductId());
                giftMap.put("skuId", gift.getSkuId() == null ? 0 : gift.getSkuId());
                giftMap.put("rulesType", data.get("rulesType"));
                giftMap.put("minAmount", pick(rule, "minAmount", "min_amount"));
                giftMap.put("num", intVal(firstNonNull(rule, "num", "giftNum", "gift_num"), 1));
                Product giftProduct = gift.getProductId() == null ? null : productMapper.selectById(gift.getProductId());
                if (giftProduct != null) {
                    giftMap.put("productName", giftProduct.getProductName());
                    giftMap.put("productSn", giftProduct.getProductSn());
                    giftMap.put("picThumb", giftProduct.getPicThumb());
                    giftMap.put("productType", giftProduct.getProductType());
                    giftMap.put("shopId", giftProduct.getShopId());
                }
                giftMap.put("type", 4);
                ProductSku giftSku = gift.getSkuId() == null || gift.getSkuId() <= 0
                        ? null : productSkuMapper.selectById(gift.getSkuId());
                giftMap.put("skuData", giftSku == null ? new ArrayList<>() : parseSkuData(giftSku.getSkuData()));
                r.gift = giftMap;
            }
        }
        return r;
    }

    // ------------------------------------------------------------------ 数据构建辅助

    private Map<String, Object> seckillData(Seckill s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("seckillId", s.getSeckillId());
        m.put("seckillName", s.getSeckillName());
        m.put("seckillStartTime", s.getSeckillStartTime());
        m.put("seckillEndTime", s.getSeckillEndTime());
        m.put("seckillLimitNum", s.getSeckillLimitNum());
        m.put("productId", s.getProductId());
        m.put("shopId", s.getShopId());
        return m;
    }

    private Map<String, Object> couponData(Coupon c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("couponId", c.getCouponId());
        m.put("couponName", c.getCouponName());
        m.put("couponMoney", c.getCouponMoney());
        m.put("couponDiscount", c.getCouponDiscount());
        m.put("couponDesc", c.getCouponDesc());
        m.put("couponType", c.getCouponType());
        m.put("sendRange", c.getSendRange());
        m.put("sendRangeData", parseJsonList(c.getSendRangeData()));
        m.put("minOrderAmount", c.getMinOrderAmount());
        m.put("sendStartDate", c.getSendStartDate());
        m.put("sendEndDate", c.getSendEndDate());
        m.put("sendType", c.getSendType());
        m.put("useDay", c.getUseDay());
        m.put("useStartDate", c.getUseStartDate());
        m.put("useEndDate", c.getUseEndDate());
        m.put("isShow", c.getIsShow());
        m.put("isGlobal", c.getIsGlobal());
        m.put("isNewUser", c.getIsNewUser());
        m.put("enabledClickGet", c.getEnabledClickGet());
        m.put("limitUserRank", parseJsonList(c.getLimitUserRank()));
        m.put("shopId", c.getShopId());
        m.put("isDelete", c.getIsDelete());
        m.put("limitNum", c.getLimitNum());
        m.put("delayDay", c.getDelayDay());
        m.put("sendNum", c.getSendNum());
        m.put("maxOrderAmount", c.getMaxOrderAmount());
        m.put("couponUnit", c.getCouponUnit());
        m.put("reduceType", c.getReduceType());
        m.put("addTime", c.getAddTime());
        m.put("promotionDesc", couponPromotionDesc(c));
        return m;
    }

    private String couponPromotionDesc(Coupon c) {
        int reduce = c.getReduceType() == null ? 0 : c.getReduceType();
        boolean money = c.getCouponType() != null && c.getCouponType() == 1;
        if (reduce == 1) {
            if (money) return "满" + plain(c.getMinOrderAmount()) + "元减" + plain(c.getCouponMoney());
            return "满" + plain(c.getMinOrderAmount()) + "元打" + plain(c.getCouponDiscount()) + "折";
        }
        if (reduce == 2) {
            if (money) return "立减" + plain(c.getCouponMoney());
            return "打" + plain(c.getCouponDiscount()) + "折";
        }
        return "";
    }

    private Map<String, Object> timeDiscountData(TimeDiscount d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("discountId", d.getDiscountId());
        m.put("promotionName", d.getPromotionName());
        m.put("startTime", d.getStartTime());
        m.put("endTime", d.getEndTime());
        m.put("shopId", d.getShopId());
        m.put("addTime", d.getAddTime());
        return m;
    }

    private Map<String, Object> timeDiscountItemMap(TimeDiscountItem item) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("itemId", item.getItemId());
        m.put("discountId", item.getDiscountId());
        m.put("startTime", item.getStartTime());
        m.put("endTime", item.getEndTime());
        m.put("productId", item.getProductId());
        m.put("skuIds", parseJsonList(item.getSkuIds()));
        m.put("value", item.getValue());
        m.put("discountType", item.getDiscountType());
        return m;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> productPromotionData(ProductPromotion pp) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("promotionId", pp.getPromotionId());
        m.put("promotionName", pp.getPromotionName());
        m.put("startTime", pp.getStartTime());
        m.put("endTime", pp.getEndTime());
        m.put("limitUserRank", parseJsonList(pp.getLimitUserRank()));
        m.put("range", pp.getRange());
        m.put("rangeData", parseJsonList(pp.getRangeData()));
        m.put("minOrderAmount", pp.getMinOrderAmount());
        m.put("maxOrderAmount", pp.getMaxOrderAmount());
        m.put("promotionType", pp.getPromotionType());
        m.put("isAvailable", pp.getIsAvailable());
        m.put("sortOrder", pp.getSortOrder());
        m.put("shopId", pp.getShopId());
        m.put("rulesType", pp.getRulesType());
        m.put("unit", pp.getUnit());
        List<Object> typeData = parseJsonList(pp.getPromotionTypeData());
        int ptype = pp.getPromotionType() == null ? 0 : pp.getPromotionType();
        if (ptype == 3) {
            for (Object o : typeData) {
                if (!(o instanceof Map<?, ?> rawMap)) continue;
                Map<String, Object> entry = (Map<String, Object>) rawMap;
                Integer giftId = toInt(pick(entry, "giftId", "gift_id"));
                if (giftId == null) continue;
                ProductGift gift = productGiftMapper.selectById(giftId);
                if (gift == null) continue;
                Map<String, Object> giftMap = new LinkedHashMap<>();
                giftMap.put("giftId", gift.getGiftId());
                giftMap.put("giftName", gift.getGiftName());
                giftMap.put("productId", gift.getProductId());
                giftMap.put("skuId", gift.getSkuId());
                giftMap.put("shopId", gift.getShopId());
                Product gp = gift.getProductId() == null ? null : productMapper.selectById(gift.getProductId());
                if (gp != null) {
                    Map<String, Object> info = new LinkedHashMap<>();
                    info.put("productName", gp.getProductName());
                    info.put("productPrice", gp.getProductPrice());
                    info.put("picThumb", gp.getPicThumb());
                    info.put("productSn", gp.getProductSn());
                    info.put("productType", gp.getProductType());
                    info.put("shopId", gp.getShopId());
                    info.put("productId", gp.getProductId());
                    ProductSku sku = gift.getSkuId() == null || gift.getSkuId() <= 0
                            ? null : productSkuMapper.selectById(gift.getSkuId());
                    if (sku != null) {
                        Map<String, Object> skuInfo = new LinkedHashMap<>();
                        skuInfo.put("skuData", parseJsonList(sku.getSkuData()));
                        skuInfo.put("skuSn", sku.getSkuSn());
                        skuInfo.put("skuPrice", sku.getSkuPrice());
                        giftMap.put("skuInfo", skuInfo);
                        if (sku.getSkuPrice() != null) info.put("productPrice", sku.getSkuPrice());
                    }
                    giftMap.put("productInfo", info);
                }
                entry.put("gift", giftMap);
            }
        }
        String prefix = pp.getRulesType() != null && pp.getRulesType() == 1 ? "" : "每";
        String unitText = pp.getUnit() != null && pp.getUnit() == 1 ? "元" : "件";
        List<Object> descList = new ArrayList<>();
        for (Object o : typeData) {
            if (!(o instanceof Map<?, ?> rawMap)) continue;
            Map<String, Object> entry = new LinkedHashMap<>((Map<String, Object>) rawMap);
            String minAmount = plain(dec(pick(entry, "minAmount", "min_amount")));
            String desc;
            if (ptype == 1) {
                desc = prefix + "满" + minAmount + unitText + "减"
                        + plain(dec(pick(entry, "reduce", "reduce_amount"))) + "元";
            } else if (ptype == 2) {
                desc = prefix + "满" + minAmount + unitText + "打"
                        + plain(dec(pick(entry, "reduce", "discount"))) + "折";
            } else {
                desc = prefix + "满" + minAmount + "送赠品："
                        + String.valueOf(pick(entry, "giftName", "gift_name"))
                        + "--数量" + plain(dec(pick(entry, "num", "gift_num")));
            }
            entry.put("desc", desc);
            descList.add(entry);
        }
        m.put("promotionTypeData", typeData);
        m.put("promotionDesc", descList);
        m.put("promotionTypeName", ptype == 1 ? "满减" : ptype == 2 ? "满折" : ptype == 3 ? "赠品" : "");
        return m;
    }

    // ------------------------------------------------------------------ 库存 / 限购 / 用户券

    private SeckillItem activeSeckillItem(Integer productId, int skuId, int now) {
        if (productId == null) return null;
        return seckillItemMapper.selectOne(new LambdaQueryWrapper<SeckillItem>()
                .eq(SeckillItem::getProductId, productId)
                .eq(SeckillItem::getSkuId, skuId)
                .le(SeckillItem::getSeckillStartTime, now)
                .ge(SeckillItem::getSeckillEndTime, now)
                .last("limit 1"));
    }

    /** 对齐 PHP ProductStockService::getProductStock（优先秒杀库存） */
    private int getProductStock(Product product, int skuId, int now) {
        SeckillItem seckillItem = activeSeckillItem(product.getProductId(), skuId, now);
        if (seckillItem != null) {
            return seckillItem.getSeckillStock() == null ? 0 : seckillItem.getSeckillStock();
        }
        if (skuId > 0) {
            ProductSku sku = productSkuMapper.selectById(skuId);
            if (sku != null && product.getProductId().equals(sku.getProductId())) {
                return sku.getSkuStock() == null ? 0 : sku.getSkuStock();
            }
        }
        return product.getProductStock() == null ? 0 : product.getProductStock();
    }

    private void checkProductLimitNumber(Product product, Integer userId, int quantity) {
        checkProductLimitNumber(product, userId, quantity, 0);
    }

    /** 对齐 PHP CartService::checkProductLimitNumber（限购商品） */
    private void checkProductLimitNumber(Product product, Integer userId, int quantity, int cartId) {
        if (product == null || product.getLimitNumber() == null || product.getLimitNumber() <= 0) return;
        if (userId == null) return;
        int limit = product.getLimitNumber();
        // 已购买数量：待付款/支付中/已支付，且订单处于待确认/已确认/处理中/已完成
        List<Integer> payStatus = List.of(0, 1, 2);
        List<Integer> orderStatus = List.of(0, 1, 2, 5);
        List<Order> orders = orderMapper.selectList(Wrappers.<Order>lambdaQuery()
                .eq(Order::getUserId, userId)
                .in(Order::getPayStatus, payStatus)
                .in(Order::getOrderStatus, orderStatus));
        int purchased = 0;
        if (!orders.isEmpty()) {
            List<Integer> orderIds = new ArrayList<>();
            for (Order o : orders) orderIds.add(o.getOrderId());
            List<Aftersales> aftersales = aftersalesMapper.selectList(Wrappers.<Aftersales>lambdaQuery()
                    .in(Aftersales::getOrderId, orderIds)
                    .eq(Aftersales::getStatus, 6));
            Set<Integer> exclude = new HashSet<>();
            for (Aftersales a : aftersales) exclude.add(a.getOrderId());
            List<Integer> validOrderIds = new ArrayList<>();
            for (Integer oid : orderIds) if (!exclude.contains(oid)) validOrderIds.add(oid);
            if (!validOrderIds.isEmpty()) {
                List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                        .in(OrderItem::getOrderId, validOrderIds)
                        .eq(OrderItem::getProductId, product.getProductId()));
                for (OrderItem it : items) purchased += it.getQuantity() == null ? 0 : it.getQuantity();
            }
        }
        int cartNum = 0;
        if (cartId > 0) {
            Cart c = cartMapper.selectById(cartId);
            if (c != null && c.getQuantity() != null) cartNum = c.getQuantity();
        } else {
            Cart c = cartMapper.selectOne(Wrappers.<Cart>lambdaQuery()
                    .eq(Cart::getUserId, userId)
                    .eq(Cart::getProductId, product.getProductId())
                    .last("limit 1"));
            if (c != null && c.getQuantity() != null) cartNum = c.getQuantity();
        }
        if (quantity > (limit - purchased - cartNum)) {
            if (cartId > 0) updateCartCheckStatus(cartId, 0);
            throw new IllegalStateException("您购买的" + product.getProductName() + "数量超过该商品购买限制，请减少数量再下单");
        }
    }

    private boolean userHasCoupon(Integer userId, Integer couponId, int now) {
        if (userId == null || couponId == null) return false;
        Long count = userCouponMapper.selectCount(Wrappers.<UserCoupon>lambdaQuery()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getCouponId, couponId)
                .eq(UserCoupon::getOrderId, 0)
                .le(UserCoupon::getStartDate, now)
                .ge(UserCoupon::getEndDate, now));
        return count != null && count > 0;
    }

    private int resolveCartType(Product product, Integer type) {
        if (type != null) {
            if (type == 2) return 2;
            if (type == 3) return 3;
            if (type == 4) return 4;
            if (type == 5) return 5;
        }
        int pt = product.getProductType() == null ? 1 : product.getProductType();
        return switch (pt) {
            case 2 -> 6;
            case 3 -> 8;
            case 4 -> 7;
            default -> 1;
        };
    }

    // ------------------------------------------------------------------ 数据结构与解析辅助

    private static class ItemState {
        Map<String, Object> view = new LinkedHashMap<>();
        int cartId;
        int productId;
        int skuId;
        int quantity;
        int shopId;
        int type;
        boolean checked;
        boolean disabled;
        BigDecimal price = ZERO;
        BigDecimal originPrice = ZERO;
        BigDecimal subtotal = ZERO;
        BigDecimal serviceFee = ZERO;
        Product product;
        List<Map<String, Object>> activityInfo = new ArrayList<>();
    }

    private static class PromoInst {
        Promotion promotion;
        int promotionId;
        int type;
        boolean isDelete;
        Map<String, Object> data;
    }

    private static class PromoGroup {
        int promotionId;
        int type;
        boolean isDelete;
        Map<String, Object> data;
        Map<Integer, Map<String, Object>> list = new LinkedHashMap<>();
        int totalQuantity;
        BigDecimal totalSubtotal = ZERO;
    }

    private static class ParseResult {
        BigDecimal amount;
        Map<String, Object> promotion;
        Map<Integer, BigDecimal> cartPrices = new LinkedHashMap<>();
        Map<String, Object> gift;
    }

    private void updateCartCheckStatus(int cartId, int checked) {
        Cart upd = new Cart();
        upd.setCartId(cartId);
        upd.setIsChecked(checked);
        cartMapper.updateById(upd);
    }

    private List<Map<String, Object>> parseSkuData(String raw) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (raw == null || raw.isBlank()) return result;
        try {
            Object parsed = objectMapper.readValue(raw, Object.class);
            if (parsed instanceof String s && (s.trim().startsWith("[") || s.trim().startsWith("{"))) {
                parsed = objectMapper.readValue(s, Object.class);
            }
            if (parsed instanceof List<?> list) {
                for (Object o : list) {
                    if (o instanceof Map<?, ?> m) {
                        Map<String, Object> out = new LinkedHashMap<>();
                        Object name = firstNonNull(m, "name", "skuName", "sku_name");
                        Object value = firstNonNull(m, "value", "skuValue", "sku_value");
                        out.put("name", name == null ? "" : String.valueOf(name));
                        out.put("value", value == null ? "" : String.valueOf(value));
                        result.add(out);
                    } else if (o != null) {
                        Map<String, Object> out = new LinkedHashMap<>();
                        out.put("name", "");
                        out.put("value", String.valueOf(o));
                        result.add(out);
                    }
                }
            }
        } catch (Exception ignored) {
            // 非 JSON 按空处理
        }
        return result;
    }

    /**
     * 标准化附加属性数据：兼容历史写入的属性id串（"1,2"）、JSON 数组（蛇形/驼峰字段）。
     */
    private List<Map<String, Object>> normalizeExtraSkuData(String raw, Integer productId) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (raw == null || raw.isBlank()) return result;
        String trimmed = raw.trim();
        List<Integer> ids = new ArrayList<>();
        Object parsed = null;
        try {
            parsed = objectMapper.readValue(trimmed, Object.class);
            if (parsed instanceof String s && (s.trim().startsWith("[") || s.trim().startsWith("{"))) {
                parsed = objectMapper.readValue(s, Object.class);
            }
        } catch (Exception ignored) {
            // 非 JSON，按逗号分隔 id 处理
        }
        if (parsed instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Map<?, ?> m) {
                    Map<String, Object> item = normalizeExtraItem(m);
                    if (item != null) result.add(item);
                } else {
                    Integer id = toInt(o);
                    if (id != null && id > 0) ids.add(id);
                }
            }
        } else if (parsed instanceof Map<?, ?> m) {
            Map<String, Object> item = normalizeExtraItem(m);
            if (item != null) result.add(item);
        } else if (parsed instanceof Number n) {
            if (n.intValue() > 0) ids.add(n.intValue());
        } else if (parsed instanceof String s) {
            for (String part : s.split(",")) {
                Integer id = toInt(part);
                if (id != null && id > 0) ids.add(id);
            }
        } else {
            for (String part : trimmed.split(",")) {
                Integer id = toInt(part);
                if (id != null && id > 0) ids.add(id);
            }
        }
        if (!ids.isEmpty()) {
            for (Integer id : ids) {
                ProductAttributes attr = productAttributesMapper.selectById(id);
                if (attr == null) continue;
                if (productId != null && attr.getProductId() != null && !productId.equals(attr.getProductId())) continue;
                result.add(extraItemMap(attr.getAttributesId(), attr.getAttrName(), attr.getAttrValue(),
                        attr.getAttrPrice() == null ? ZERO : attr.getAttrPrice()));
            }
        }
        return result;
    }

    private Map<String, Object> normalizeExtraItem(Map<?, ?> m) {
        Integer id = toInt(firstNonNull(m, "attributesId", "attributes_id", "attrId", "attr_id", "id"));
        String name = firstNonNull(m, "attrName", "attr_name", "name") == null ? ""
                : String.valueOf(firstNonNull(m, "attrName", "attr_name", "name"));
        String value = firstNonNull(m, "attrValue", "attr_value", "value") == null ? ""
                : String.valueOf(firstNonNull(m, "attrValue", "attr_value", "value"));
        BigDecimal price = toDecNullable(firstNonNull(m, "attrPrice", "attr_price", "price"));
        if ((price == null || name.isEmpty()) && id != null) {
            ProductAttributes attr = productAttributesMapper.selectById(id);
            if (attr != null) {
                if (name.isEmpty()) name = attr.getAttrName() == null ? "" : attr.getAttrName();
                if (value.isEmpty()) value = attr.getAttrValue() == null ? "" : attr.getAttrValue();
                if (price == null) price = attr.getAttrPrice();
            }
        }
        if (id == null && name.isEmpty() && value.isEmpty()) return null;
        return extraItemMap(id, name, value, price == null ? ZERO : price);
    }

    private Map<String, Object> extraItemMap(Integer id, String name, String value, BigDecimal price) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("attributesId", id == null ? 0 : id);
        item.put("attrName", name == null ? "" : name);
        item.put("attrValue", value == null ? "" : value);
        item.put("attrPrice", price);
        return item;
    }

    /**
     * 对齐 PHP ProductAttributesService::getAttrList($productId, '', 2)：
     * 返回 {normal: [], spe: [], extra: [{attrName, attrList: [{attributesId, attrName, attrValue, attrPrice}]}]}
     */
    private Map<String, Object> buildExtraAllData(Integer productId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("normal", new ArrayList<>());
        result.put("spe", new ArrayList<>());
        List<Map<String, Object>> extra = new ArrayList<>();
        List<ProductAttributes> attrs = productAttributesMapper.selectList(
                Wrappers.<ProductAttributes>lambdaQuery()
                        .eq(ProductAttributes::getProductId, productId)
                        .eq(ProductAttributes::getAttrType, 2));
        Map<String, List<Map<String, Object>>> grouped = new LinkedHashMap<>();
        for (ProductAttributes a : attrs) {
            String name = a.getAttrName() == null ? "" : a.getAttrName();
            grouped.computeIfAbsent(name, k -> new ArrayList<>())
                    .add(extraItemMap(a.getAttributesId(), name, a.getAttrValue(),
                            a.getAttrPrice() == null ? ZERO : a.getAttrPrice()));
        }
        for (Map.Entry<String, List<Map<String, Object>>> e : grouped.entrySet()) {
            Map<String, Object> group = new LinkedHashMap<>();
            group.put("attrName", e.getKey());
            group.put("attrList", e.getValue());
            extra.add(group);
        }
        result.put("extra", extra);
        return result;
    }

    private List<Object> parseJsonList(String raw) {
        if (raw == null || raw.isBlank()) return new ArrayList<>();
        try {
            Object parsed = objectMapper.readValue(raw, Object.class);
            if (parsed instanceof String s && (s.trim().startsWith("[") || s.trim().startsWith("{"))) {
                parsed = objectMapper.readValue(s, Object.class);
            }
            if (parsed instanceof List<?> list) return new ArrayList<>(list);
        } catch (Exception ignored) {
            // 非 JSON 按空列表处理
        }
        return new ArrayList<>();
    }

    private static boolean containsInt(List<Object> list, int value) {
        for (Object o : list) {
            Integer i = toInt(o);
            if (i != null && i == value) return true;
        }
        return false;
    }

    private int sumValues(Map<Integer, Integer> map) {
        int sum = 0;
        for (Integer v : map.values()) sum += v == null ? 0 : v;
        return sum;
    }

    private static Object firstNonNull(Map<?, ?> map, String... keys) {
        if (map == null) return null;
        for (String key : keys) {
            if (map.containsKey(key) && map.get(key) != null) return map.get(key);
        }
        return null;
    }

    private static Object pick(Map<String, Object> map, String key1, String key2) {
        if (map == null) return null;
        Object v = map.get(key1);
        if (v == null) v = map.get(key2);
        return v;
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

    private static BigDecimal toDecNullable(Object v) {
        if (v == null) return null;
        if (v instanceof BigDecimal b) return b;
        try {
            String s = String.valueOf(v).trim();
            if (s.isEmpty()) return null;
            return new BigDecimal(s);
        } catch (Exception e) {
            return null;
        }
    }

    private static BigDecimal dec(Object v) {
        BigDecimal d = toDecNullable(v);
        return d == null ? ZERO : d;
    }

    private static String strVal(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String plain(BigDecimal value) {
        if (value == null) return "0";
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() <= 0) return stripped.toBigInteger().toString();
        return stripped.toPlainString();
    }

    private static BigDecimal ceil2(BigDecimal value) {
        if (value == null) return ZERO;
        return value.multiply(HUNDRED).setScale(0, RoundingMode.CEILING)
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    private String toJson(Object v) {
        if (v == null) return "";
        try {
            return objectMapper.writeValueAsString(v);
        } catch (Exception e) {
            return String.valueOf(v);
        }
    }

    private int now() {
        return (int) (System.currentTimeMillis() / 1000);
    }
}
