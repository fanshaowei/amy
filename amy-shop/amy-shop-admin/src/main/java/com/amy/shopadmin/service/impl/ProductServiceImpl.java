package com.amy.shopadmin.service.impl;

import com.amy.shopadmin.domain.dto.ProductAttrGroupDTO;
import com.amy.shopadmin.domain.dto.ProductAttrItemDTO;
import com.amy.shopadmin.domain.entity.Coupon;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.domain.entity.ProductAttributes;
import com.amy.shopadmin.domain.entity.ProductGallery;
import com.amy.shopadmin.domain.entity.ProductInventoryLog;
import com.amy.shopadmin.domain.entity.ProductGift;
import com.amy.shopadmin.domain.entity.ProductPromotion;
import com.amy.shopadmin.domain.entity.ProductSku;
import com.amy.shopadmin.domain.entity.Promotion;
import com.amy.shopadmin.domain.entity.Seckill;
import com.amy.shopadmin.domain.entity.SeckillItem;
import com.amy.shopadmin.domain.entity.TimeDiscount;
import com.amy.shopadmin.domain.entity.TimeDiscountItem;
import com.amy.shopadmin.domain.entity.User;
import com.amy.shopadmin.domain.entity.UserRank;
import com.amy.shopadmin.mapper.CouponMapper;
import com.amy.shopadmin.mapper.ProductAttributesMapper;
import com.amy.shopadmin.mapper.ProductGalleryMapper;
import com.amy.shopadmin.mapper.ProductGiftMapper;
import com.amy.shopadmin.mapper.ProductInventoryLogMapper;
import com.amy.shopadmin.mapper.ProductPromotionMapper;
import com.amy.shopadmin.mapper.ProductMapper;
import com.amy.shopadmin.mapper.PromotionMapper;
import com.amy.shopadmin.mapper.SeckillItemMapper;
import com.amy.shopadmin.mapper.SeckillMapper;
import com.amy.shopadmin.mapper.ProductSkuMapper;
import com.amy.shopadmin.mapper.TimeDiscountItemMapper;
import com.amy.shopadmin.mapper.TimeDiscountMapper;
import com.amy.shopadmin.mapper.UserMapper;
import com.amy.shopadmin.mapper.UserRankMapper;
import com.amy.shopadmin.service.IProductService;
import com.amy.shopadmin.service.ShopOrderViewService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 商品服务实现：写主表 + SKU + 属性 + 相册 + 库存日志，复杂查询走XML */
@RequiredArgsConstructor
@Service
public class ProductServiceImpl extends ServiceImpl<ProductMapper, Product> implements IProductService {

    private final ProductSkuMapper productSkuMapper;
    private final ProductAttributesMapper productAttributesMapper;
    private final ProductGalleryMapper productGalleryMapper;
    private final ProductInventoryLogMapper productInventoryLogMapper;
    private final PromotionMapper promotionMapper;
    private final SeckillMapper seckillMapper;
    private final SeckillItemMapper seckillItemMapper;
    private final CouponMapper couponMapper;
    private final TimeDiscountMapper timeDiscountMapper;
    private final TimeDiscountItemMapper timeDiscountItemMapper;
    private final ProductPromotionMapper productPromotionMapper;
    private final ProductGiftMapper productGiftMapper;
    private final UserMapper userMapper;
    private final UserRankMapper userRankMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public IPage<Product> selectProductList(Page<Product> page, Product query, String keyword,
                                            Integer categoryId, Integer brandId, Integer shopId,
                                            Integer productStatus, Integer checkStatus, Integer isDelete,
                                            String sortField, String sortOrder, List<Integer> ids) {
        return baseMapper.selectProductList(page, query, keyword, categoryId, brandId,
                shopId, productStatus, checkStatus, isDelete, sortField, sortOrder, ids);
    }

    @Override
    public IPage<Product> selectOnSaleList(Page<Product> page, Product query, String keyword,
                                           Integer categoryId, List<Integer> categoryIds, Integer brandId,
                                           List<Integer> ids, String sortField, String sortOrder) {
        return baseMapper.selectOnSaleProductList(page, query, keyword, categoryId, categoryIds,
                brandId, ids, sortField, sortOrder);
    }

    @Override
    public Map<String, Object> getDetail(Integer productId) {
        Product product = getById(productId);
        if (product == null) {
            return null;
        }
        Map<String, Object> detail = new HashMap<>();
        detail.put("item", product);
        detail.put("attr_list", productAttributesMapper.selectList(
                Wrappers.<ProductAttributes>lambdaQuery()
                        .eq(ProductAttributes::getProductId, productId)
                        .orderByAsc(ProductAttributes::getAttributesId)));
        detail.put("product_list", productSkuMapper.selectSkuByProductId(productId));
        detail.put("img_list", productGalleryMapper.selectByProductId(productId));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer saveProduct(Product product, List<ProductSku> skuList,
                               Map<String, List<ProductAttrGroupDTO>> attrList, Integer shopId) {
        Integer productId = product.getProductId();
        if (productId == null || productId <= 0) {
            product.setAddTime(now());
            product.setLastUpdate(now());
            product.setIsDelete(0);
            if (product.getShopId() == null) {
                product.setShopId(shopId == null ? 0 : shopId);
            }
            save(product);
            productId = product.getProductId();
        } else {
            product.setLastUpdate(now());
            updateById(product);
        }

        // SKU：先删后插，保持与 PHP dealProductSpec 一致的"全量替换"语义
        productSkuMapper.delete(Wrappers.<ProductSku>lambdaQuery().eq(ProductSku::getProductId, productId));
        int totalStock = 0;
        if (skuList != null) {
            for (ProductSku sku : skuList) {
                sku.setSkuId(null);
                sku.setProductId(productId);
                productSkuMapper.insert(sku);
                totalStock += sku.getSkuStock() == null ? 0 : sku.getSkuStock();
                writeInventoryLog(productId, sku.getSkuId(), sku.getSkuStock(), shopId);
            }
        }
        if (skuList != null && !skuList.isEmpty()) {
            Product update = new Product();
            update.setProductId(productId);
            update.setProductStock(totalStock);
            updateById(update);
        }
        // 属性：同样"全量替换"；attrList 为 null 时保留原数据（兼容仅改主表/其他调用）
        if (attrList != null) {
            saveAttributes(productId, attrList);
        }
        return productId;
    }

    /** 保存商品属性：normal=0 普通属性 / spe=1 规格 / extra=2 附加规格 */
    private void saveAttributes(Integer productId, Map<String, List<ProductAttrGroupDTO>> attrList) {
        productAttributesMapper.delete(Wrappers.<ProductAttributes>lambdaQuery()
                .eq(ProductAttributes::getProductId, productId));
        saveAttrGroup(productId, attrList.get("normal"), 0);
        saveAttrGroup(productId, attrList.get("spe"), 1);
        saveAttrGroup(productId, attrList.get("extra"), 2);
    }

    private void saveAttrGroup(Integer productId, List<ProductAttrGroupDTO> groups, int attrType) {
        if (groups == null) {
            return;
        }
        for (ProductAttrGroupDTO group : groups) {
            if (group == null) {
                continue;
            }
            String groupName = group.getAttrName() == null ? "" : group.getAttrName().trim();
            if (groupName.isEmpty() || group.getAttrList() == null) {
                continue;
            }
            for (ProductAttrItemDTO item : group.getAttrList()) {
                if (item == null) {
                    continue;
                }
                String value = item.getAttrValue() == null ? "" : item.getAttrValue().trim();
                if (value.isEmpty()) {
                    continue;
                }
                ProductAttributes attr = new ProductAttributes();
                attr.setProductId(productId);
                attr.setAttrType(attrType);
                attr.setAttrName(groupName);
                attr.setAttrValue(value);
                BigDecimal price = item.getAttrPrice();
                attr.setAttrPrice(price != null && price.signum() >= 0 ? price : BigDecimal.ZERO);
                attr.setAttrColor(item.getAttrColor() == null ? "" : item.getAttrColor().trim());
                attr.setAttrPic(item.getAttrPic() == null ? "" : item.getAttrPic());
                attr.setAttrPicThumb(item.getAttrPicThumb() == null ? "" : item.getAttrPicThumb());
                productAttributesMapper.insert(attr);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer copyProduct(Integer productId) {
        Map<String, Object> detail = getDetail(productId);
        if (detail == null) {
            return null;
        }
        Product source = (Product) detail.get("item");
        Product copy = new Product();
        copy.setProductName(source.getProductName());
        copy.setProductSn(source.getProductSn() + "-copy-" + System.currentTimeMillis());
        copy.setProductPrice(source.getProductPrice());
        copy.setMarketPrice(source.getMarketPrice());
        copy.setCategoryId(source.getCategoryId());
        copy.setBrandId(source.getBrandId());
        copy.setShopId(source.getShopId());
        copy.setProductDesc(source.getProductDesc());
        copy.setProductBrief(source.getProductBrief());
        copy.setPicUrl(source.getPicUrl());
        copy.setPicThumb(source.getPicThumb());
        copy.setProductType(source.getProductType());
        copy.setProductWeight(source.getProductWeight());
        copy.setProductStatus(0);
        copy.setCheckStatus(0);
        copy.setIsDelete(0);
        copy.setProductStock(0);
        @SuppressWarnings("unchecked")
        List<ProductSku> sourceSkus = (List<ProductSku>) detail.get("product_list");
        Integer newId = saveProduct(copy, sourceSkus, null, source.getShopId());
        // 复制属性（属性随商品保存）
        @SuppressWarnings("unchecked")
        List<ProductAttributes> sourceAttrs = (List<ProductAttributes>) detail.get("attr_list");
        if (sourceAttrs != null) {
            for (ProductAttributes attr : sourceAttrs) {
                attr.setAttributesId(null);
                attr.setProductId(newId);
                productAttributesMapper.insert(attr);
            }
        }
        return newId;
    }

    @Override
    public boolean audit(Integer productId, Integer checkStatus, String checkReason) {
        Product update = new Product();
        update.setProductId(productId);
        update.setCheckStatus(checkStatus);
        update.setCheckReason(checkReason);
        // 审核不通过强制下架
        if (checkStatus != null && checkStatus != 1) {
            update.setProductStatus(0);
        }
        return updateById(update);
    }

    @Override
    public boolean setDelete(Integer productId, Integer isDelete) {
        Product update = new Product();
        update.setProductId(productId);
        update.setIsDelete(isDelete);
        return updateById(update);
    }

    @Override
    public boolean setDeleteBatch(List<Integer> productIds, Integer isDelete) {
        Product update = new Product();
        update.setIsDelete(isDelete);
        return update(update, Wrappers.<Product>lambdaUpdate().in(Product::getProductId, productIds));
    }

    @Override
    public int countWaitingChecked(Integer shopId) {
        return baseMapper.countWaitingChecked(shopId);
    }

    @Override
    public List<String> searchNames(String keyword, Integer limit) {
        return baseMapper.selectProductNamesForSearch(keyword, limit == null ? 10 : limit);
    }

    @Override
    public ProductSku getSkuById(Integer skuId) {
        return productSkuMapper.selectById(skuId);
    }

    @Override
    public Map<String, Object> getProductSkuDetail(Integer productId, Integer skuId) {
        return getProductSkuDetail(productId, skuId, null, null, false);
    }

    /**
     * 对齐 PHP ProductDetailService::getProductSkuDetail：SKU价格/库存 + 会员等级折扣 +
     * 附加属性加价 + 商品参与的全部有效营销活动（秒杀/限时折扣/优惠券/满减满折满赠）。
     */
    @Override
    public Map<String, Object> getProductSkuDetail(Integer productId, Integer skuId, Integer userId,
                                                   String extraAttrIds, boolean excludeActivity) {
        Product product = getById(productId);
        if (product == null) return null;
        int sid = skuId == null ? 0 : skuId;
        BigDecimal price = product.getProductPrice() == null ? BigDecimal.ZERO : product.getProductPrice();
        int stock = product.getProductStock() == null ? 0 : product.getProductStock();
        if (sid > 0) {
            ProductSku sku = productSkuMapper.selectById(sid);
            if (sku != null && productId.equals(sku.getProductId())) {
                if (sku.getSkuPrice() != null) price = sku.getSkuPrice();
                stock = sku.getSkuStock() == null ? 0 : sku.getSkuStock();
            }
        }
        // 会员等级折扣：price = round(price * discount / 10, 2)
        if (userId != null) {
            User user = userMapper.selectById(userId);
            if (user != null && user.getRankId() != null) {
                UserRank rank = userRankMapper.selectById(user.getRankId());
                if (rank != null && rank.getDiscount() != null && rank.getDiscount().compareTo(BigDecimal.ZERO) > 0) {
                    price = price.multiply(rank.getDiscount()).divide(BigDecimal.TEN, 2, RoundingMode.HALF_UP);
                }
            }
        }
        // 附加属性加价
        BigDecimal attrPrice = BigDecimal.ZERO;
        if (extraAttrIds != null && !extraAttrIds.isBlank()) {
            List<Integer> attrIds = new ArrayList<>();
            for (String part : extraAttrIds.split(",")) {
                try {
                    int v = Integer.parseInt(part.trim());
                    if (v > 0) attrIds.add(v);
                } catch (NumberFormatException ignored) {
                    // 忽略非法属性id
                }
            }
            if (!attrIds.isEmpty()) {
                for (ProductAttributes attr : productAttributesMapper.selectBatchIds(attrIds)) {
                    if (attr.getAttrPrice() != null) attrPrice = attrPrice.add(attr.getAttrPrice());
                }
            }
        }
        // 营销活动
        List<Map<String, Object>> promotionList = new ArrayList<>();
        BigDecimal newPrice = null;
        if (!excludeActivity) {
            int now = (int) (System.currentTimeMillis() / 1000);
            int shopId = product.getShopId() == null ? 0 : product.getShopId();
            List<Promotion> promotions = promotionMapper.selectList(new LambdaQueryWrapper<Promotion>()
                    .eq(Promotion::getIsAvailable, 1)
                    .eq(Promotion::getShopId, shopId)
                    .and(w -> w.and(q -> q.le(Promotion::getStartTime, now).ge(Promotion::getEndTime, now))
                            .or().eq(Promotion::getStartTime, 0).or().eq(Promotion::getEndTime, 0))
                    .last("order by field(type, 1, 6, 2, 3, 4, 5)"));
            for (Promotion p : promotions) {
                if (!matchesPromotion(p, productId, sid)) continue;
                int type = p.getType() == null ? 0 : p.getType();
                Map<String, Object> row = promotionRow(p);
                Map<String, Object> data = null;
                if (type == 1) {
                    Seckill seckill = p.getRelationId() == null ? null : seckillMapper.selectById(p.getRelationId());
                    if (seckill == null) continue;
                    data = seckillData(seckill);
                    SeckillItem item = seckillItemMapper.selectOne(new LambdaQueryWrapper<SeckillItem>()
                            .eq(SeckillItem::getSeckillId, p.getRelationId())
                            .eq(SeckillItem::getSkuId, sid)
                            .last("limit 1"));
                    if (item != null) {
                        data.put("item", toMap(item));
                        if (item.getSeckillPrice() != null) newPrice = item.getSeckillPrice();
                        stock = item.getSeckillStock() == null ? 0 : item.getSeckillStock();
                    }
                } else if (type == 6) {
                    TimeDiscount discount = p.getRelationId() == null ? null : timeDiscountMapper.selectById(p.getRelationId());
                    if (discount == null) continue;
                    data = timeDiscountData(discount);
                    TimeDiscountItem item = timeDiscountItemMapper.selectOne(new LambdaQueryWrapper<TimeDiscountItem>()
                            .eq(TimeDiscountItem::getDiscountId, p.getRelationId())
                            .eq(TimeDiscountItem::getProductId, productId)
                            .last("limit 1"));
                    if (item != null) {
                        Map<String, Object> itemMap = timeDiscountItemMap(item);
                        BigDecimal np = timeDiscountPrice(price, sid, item);
                        itemMap.put("discount_price", price.subtract(np).max(BigDecimal.ZERO));
                        data.put("item", itemMap);
                        if (np.compareTo(BigDecimal.ZERO) > 0) newPrice = np;
                    }
                } else if (type == 2) {
                    Coupon coupon = p.getRelationId() == null ? null : couponMapper.selectById(p.getRelationId());
                    if (coupon == null || (coupon.getIsDelete() != null && coupon.getIsDelete() == 1)) continue;
                    data = couponData(coupon);
                } else if (type == 3 || type == 4 || type == 5) {
                    ProductPromotion pp = p.getRelationId() == null ? null : productPromotionMapper.selectById(p.getRelationId());
                    if (pp == null) continue;
                    data = productPromotionData(pp);
                }
                if (data == null) continue;
                row.put("data", data);
                promotionList.add(row);
            }
        }
        BigDecimal finalPrice = price.add(attrPrice);
        BigDecimal originPrice = null;
        if (newPrice != null && newPrice.compareTo(BigDecimal.ZERO) > 0) {
            originPrice = finalPrice;
            finalPrice = newPrice.add(attrPrice);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("origin_price", originPrice);
        result.put("price", finalPrice);
        result.put("stock", Math.max(stock, 0));
        result.put("promotion", promotionList);
        result.put("product_id", productId);
        return result;
    }

    private boolean matchesPromotion(Promotion p, Integer productId, int skuId) {
        Integer range = p.getRange();
        List<Object> rangeData = parseJsonList(p.getRangeData());
        if (range != null) {
            if (range == 3 && !rangeData.contains(productId)) return false;
            if (range == 4 && rangeData.contains(productId)) return false;
        }
        if (skuId > 0) {
            List<Object> skuIds = parseJsonList(p.getSkuIds());
            if (!skuIds.isEmpty() && !skuIds.contains(skuId)) return false;
        }
        return true;
    }

    private Map<String, Object> promotionRow(Promotion p) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("promotionId", p.getPromotionId());
        row.put("promotionName", p.getPromotionName());
        row.put("startTime", p.getStartTime() == null || p.getStartTime() == 0 ? "" : ShopOrderViewService.formatTime(p.getStartTime()));
        row.put("endTime", p.getEndTime() == null || p.getEndTime() == 0 ? "" : ShopOrderViewService.formatTime(p.getEndTime()));
        row.put("type", p.getType());
        row.put("shopId", p.getShopId());
        row.put("relationId", p.getRelationId());
        row.put("range", p.getRange());
        row.put("rangeData", parseJsonList(p.getRangeData()));
        row.put("skuIds", p.getSkuIds() == null ? null : parseJsonList(p.getSkuIds()));
        row.put("isAvailable", p.getIsAvailable());
        row.put("isDelete", p.getIsDelete());
        return row;
    }

    private Map<String, Object> seckillData(Seckill s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("seckillId", s.getSeckillId());
        m.put("seckillName", s.getSeckillName());
        m.put("seckillStartTime", ShopOrderViewService.formatTime(s.getSeckillStartTime()));
        m.put("seckillEndTime", ShopOrderViewService.formatTime(s.getSeckillEndTime()));
        m.put("seckillLimitNum", s.getSeckillLimitNum());
        m.put("productId", s.getProductId());
        m.put("shopId", s.getShopId());
        return m;
    }

    private Map<String, Object> timeDiscountData(TimeDiscount d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("discountId", d.getDiscountId());
        m.put("promotionName", d.getPromotionName());
        m.put("startTime", ShopOrderViewService.formatTime(d.getStartTime()));
        m.put("endTime", ShopOrderViewService.formatTime(d.getEndTime()));
        m.put("shopId", d.getShopId());
        m.put("addTime", d.getAddTime());
        int now = (int) (System.currentTimeMillis() / 1000);
        String statusName;
        if ((d.getStartTime() != null && d.getStartTime() > 0) || (d.getEndTime() != null && d.getEndTime() > 0)) {
            if (d.getStartTime() != null && now < d.getStartTime()) statusName = "活动未开始";
            else if (d.getEndTime() != null && now > d.getEndTime()) statusName = "活动已结束";
            else statusName = "活动进行中";
        } else {
            statusName = "--";
        }
        m.put("statusName", statusName);
        return m;
    }

    private Map<String, Object> timeDiscountItemMap(TimeDiscountItem item) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("itemId", item.getItemId());
        m.put("discountId", item.getDiscountId());
        m.put("startTime", ShopOrderViewService.formatTime(item.getStartTime()));
        m.put("endTime", ShopOrderViewService.formatTime(item.getEndTime()));
        m.put("productId", item.getProductId());
        m.put("skuIds", parseJsonList(item.getSkuIds()));
        m.put("value", item.getValue());
        m.put("discountType", item.getDiscountType());
        return m;
    }

    private BigDecimal timeDiscountPrice(BigDecimal price, int skuId, TimeDiscountItem item) {
        List<Object> skuIds = parseJsonList(item.getSkuIds());
        if (!skuIds.contains(skuId)) return price;
        BigDecimal value = item.getValue() == null ? BigDecimal.ZERO : item.getValue();
        int type = item.getDiscountType() == null ? 0 : item.getDiscountType();
        if (type == 3) return value;
        if (type == 2) return price.subtract(value).max(BigDecimal.ZERO);
        if (type == 1) return price.multiply(value).divide(BigDecimal.TEN, 2, RoundingMode.HALF_UP);
        return price;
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
        m.put("sendStartDate", ShopOrderViewService.formatTime(c.getSendStartDate()));
        m.put("sendEndDate", ShopOrderViewService.formatTime(c.getSendEndDate()));
        m.put("sendType", c.getSendType());
        m.put("useDay", c.getUseDay());
        m.put("useStartDate", ShopOrderViewService.formatTime(c.getUseStartDate()));
        m.put("useEndDate", ShopOrderViewService.formatTime(c.getUseEndDate()));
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
        m.put("addTime", ShopOrderViewService.formatTime(c.getAddTime()));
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

    @SuppressWarnings("unchecked")
    private Map<String, Object> productPromotionData(ProductPromotion pp) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("promotionId", pp.getPromotionId());
        m.put("promotionName", pp.getPromotionName());
        m.put("startTime", ShopOrderViewService.formatTime(pp.getStartTime()));
        m.put("endTime", ShopOrderViewService.formatTime(pp.getEndTime()));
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
                Integer giftId = toInteger(pick(entry, "giftId", "gift_id"));
                if (giftId == null) continue;
                ProductGift gift = productGiftMapper.selectById(giftId);
                if (gift == null) continue;
                Map<String, Object> giftMap = toMap(gift);
                Product gp = gift.getProductId() == null ? null : getById(gift.getProductId());
                if (gp != null) {
                    Map<String, Object> info = new LinkedHashMap<>();
                    info.put("productName", gp.getProductName());
                    info.put("productPrice", gp.getProductPrice());
                    info.put("picThumb", gp.getPicThumb());
                    info.put("productSn", gp.getProductSn());
                    info.put("productType", gp.getProductType());
                    info.put("shopId", gp.getShopId());
                    info.put("productId", gp.getProductId());
                    ProductSku sku = gift.getSkuId() == null || gift.getSkuId() <= 0 ? null : productSkuMapper.selectById(gift.getSkuId());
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
        // promotionDesc：由 promotionTypeData 逐项附加 desc 文案
        String prefix = pp.getRulesType() != null && pp.getRulesType() == 1 ? "" : "每";
        String unitText = pp.getUnit() != null && pp.getUnit() == 1 ? "元" : "件";
        List<Object> descList = new ArrayList<>();
        for (Object o : typeData) {
            if (!(o instanceof Map<?, ?> rawMap)) continue;
            Map<String, Object> entry = new LinkedHashMap<>((Map<String, Object>) rawMap);
            String minAmount = plain(toBigDecimal(pick(entry, "minAmount", "min_amount")));
            String desc;
            if (ptype == 1) {
                desc = prefix + "满" + minAmount + unitText + "减" + plain(toBigDecimal(pick(entry, "reduce", "reduce_amount"))) + "元";
            } else if (ptype == 2) {
                desc = prefix + "满" + minAmount + unitText + "打" + plain(toBigDecimal(pick(entry, "reduce", "discount"))) + "折";
            } else {
                desc = prefix + "满" + minAmount + "送赠品：" + String.valueOf(pick(entry, "giftName", "gift_name"))
                        + "--数量" + plain(toBigDecimal(pick(entry, "num", "gift_num")));
            }
            entry.put("desc", desc);
            descList.add(entry);
        }
        m.put("promotionTypeData", typeData);
        m.put("promotionDesc", descList);
        String typeName = ptype == 1 ? "满减" : ptype == 2 ? "满折" : ptype == 3 ? "赠品" : "";
        m.put("promotionTypeName", typeName);
        return m;
    }

    private static Object pick(Map<String, Object> map, String key1, String key2) {
        if (map == null) return null;
        Object v = map.get(key1);
        if (v == null) v = map.get(key2);
        return v;
    }

    private static Integer toInteger(Object v) {
        if (v == null) return null;
        try {
            if (v instanceof Number n) return n.intValue();
            return Integer.valueOf(String.valueOf(v).trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static BigDecimal toBigDecimal(Object v) {
        if (v == null) return BigDecimal.ZERO;
        try {
            return new BigDecimal(String.valueOf(v).trim());
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    /** floatval 风格：去尾随0 */
    private static String plain(BigDecimal value) {
        if (value == null) return "0";
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() <= 0) return stripped.toBigInteger().toString();
        return stripped.toPlainString();
    }

    private List<Object> parseJsonList(String raw) {
        if (raw == null || raw.isBlank()) return new ArrayList<>();
        try {
            Object parsed = objectMapper.readValue(raw, Object.class);
            if (parsed instanceof List<?> list) return new ArrayList<>(list);
        } catch (Exception ignored) {
            // 非 JSON 按空列表处理
        }
        return new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toMap(Object bean) {
        Map<String, Object> map = objectMapper.convertValue(bean, LinkedHashMap.class);
        map.remove("params");
        return map;
    }

    /** 记录库存变动日志（对应 PHP create 里的库存日志写入） */
    private void writeInventoryLog(Integer productId, Integer skuId, Integer stock, Integer shopId) {
        ProductInventoryLog log = new ProductInventoryLog();
        log.setProductId(productId);
        log.setSpecId(skuId == null ? 0 : skuId);
        log.setNumber(stock == null ? 0 : stock);
        log.setOldNumber(0);
        log.setType(1);
        log.setChangeNumber(stock == null ? 0 : stock);
        log.setChangeDesc("库存新增");
        log.setAddTime(now());
        log.setShopId(shopId == null ? 0 : shopId);
        productInventoryLogMapper.insert(log);
    }

    private int now() {
        return (int) (System.currentTimeMillis() / 1000);
    }
}
