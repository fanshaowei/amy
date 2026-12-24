package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.core.web.page.TableSupport;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.domain.entity.Category;
import com.amy.shopadmin.domain.entity.CollectProduct;
import com.amy.shopadmin.domain.entity.Comment;
import com.amy.shopadmin.domain.entity.Coupon;
import com.amy.shopadmin.domain.entity.ECard;
import com.amy.shopadmin.domain.entity.Order;
import com.amy.shopadmin.domain.entity.Feedback;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.domain.entity.ProductAttributes;
import com.amy.shopadmin.domain.entity.ProductGallery;
import com.amy.shopadmin.domain.entity.ProductServices;
import com.amy.shopadmin.domain.entity.Seckill;
import com.amy.shopadmin.domain.entity.ProductSku;
import com.amy.shopadmin.domain.entity.User;
import com.amy.shopadmin.domain.entity.UserCoupon;
import com.amy.shopadmin.mapper.CollectProductMapper;
import com.amy.shopadmin.mapper.CommentMapper;
import com.amy.shopadmin.mapper.CouponMapper;
import com.amy.shopadmin.mapper.ECardMapper;
import com.amy.shopadmin.mapper.OrderItemMapper;
import com.amy.shopadmin.mapper.OrderMapper;
import com.amy.shopadmin.mapper.FeedbackMapper;
import com.amy.shopadmin.mapper.ProductAttributesMapper;
import com.amy.shopadmin.mapper.ProductGalleryMapper;
import com.amy.shopadmin.mapper.ProductMapper;
import com.amy.shopadmin.mapper.ProductRelatedMapper;
import com.amy.shopadmin.mapper.ProductServicesMapper;
import com.amy.shopadmin.mapper.SeckillMapper;
import com.amy.shopadmin.mapper.UserCouponMapper;
import com.amy.shopadmin.mapper.ProductSkuMapper;
import com.amy.shopadmin.mapper.UserMapper;
import com.amy.shopadmin.service.ICategoryService;
import com.amy.shopadmin.service.ShopOrderViewService;
import com.amy.shopadmin.service.IProductService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 前台商品浏览（uniapp）：对齐 /product/product/* */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/product/product")
public class ApiProductController {

    private final IProductService productService;
    private final ICategoryService categoryService;
    private final ShopTokenService tokenService;
    private final UserMapper userMapper;
    private final ProductSkuMapper productSkuMapper;
    private final ProductMapper productMapper;
    private final ProductGalleryMapper productGalleryMapper;
    private final ProductAttributesMapper productAttributesMapper;
    private final ProductServicesMapper productServicesMapper;
    private final CommentMapper commentMapper;
    private final CollectProductMapper collectProductMapper;
    private final FeedbackMapper feedbackMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;
    private final SeckillMapper seckillMapper;
    private final ECardMapper eCardMapper;
    private final ProductRelatedMapper productRelatedMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 商品详情 /product/product/detail（对齐 PHP Product::detail + ProductDetailService） */
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestParam(required = false) Integer id,
                                         @RequestParam(required = false) Integer sku_id,
                                         @RequestParam(required = false) String sn) {
        Integer productId = id;
        if ((productId == null || productId <= 0) && sn != null && !sn.isEmpty()) {
            Product bySn = productService.getOne(com.baomidou.mybatisplus.core.toolkit.Wrappers
                    .<Product>lambdaQuery().eq(Product::getProductSn, sn));
            if (bySn == null) return R.fail("商品不存在");
            productId = bySn.getProductId();
            sku_id = null;
        }
        if (productId == null || productId <= 0) return R.fail("商品不存在");
        Product product = productService.getById(productId);
        if (product == null || (product.getIsDelete() != null && product.getIsDelete() == 1)) {
            return R.fail("商品不存在");
        }
        Map<String, Object> item = toMap(product);
        item.remove("productServiceIds");
        item.remove("productRelated");
        item.put("product_service_ids", parseIntList(product.getProductServiceIds()));
        item.put("product_related", parseRawJsonList(product.getProductRelated()));
        // 秒杀：进行中的秒杀活动
        int nowSec = (int) (System.currentTimeMillis() / 1000);
        Seckill activeSeckill = seckillMapper.selectOne(new LambdaQueryWrapper<Seckill>()
                .eq(Seckill::getProductId, productId)
                .le(Seckill::getSeckillStartTime, nowSec)
                .ge(Seckill::getSeckillEndTime, nowSec)
                .last("limit 1"));
        if (activeSeckill != null) {
            item.put("is_seckill", 1);
            item.put("seckill_end_time", activeSeckill.getSeckillEndTime());
        } else {
            item.put("is_seckill", 0);
        }
        // 付费内容：已支付购买过才可见（对齐 ProductDetailService::getDetail）
        Integer viewerId = tokenService.getUserIdFromHeader(auth);
        int isBuy = 0;
        if (viewerId != null) {
            Long bought = orderMapper.selectCount(new LambdaQueryWrapper<Order>()
                    .eq(Order::getUserId, viewerId)
                    .eq(Order::getPayStatus, 2)
                    .eq(Order::getIsDel, 0)
                    .inSql(Order::getOrderId, "select order_id from order_item where product_id = " + productId));
            if (bought != null && bought > 0) isBuy = 1;
        }
        item.put("is_buy", isBuy);
        item.remove("paidContent");
        Object paidContent = "";
        String rawPaid = product.getPaidContent();
        if (isBuy == 1 && rawPaid != null && !rawPaid.isBlank()) {
            String trimmed = rawPaid.trim();
            if (trimmed.startsWith("[")) {
                paidContent = ShopOrderViewService.parseJsonArray(trimmed);
            } else {
                Map<String, Object> textBlock = new LinkedHashMap<>();
                textBlock.put("html", rawPaid);
                textBlock.put("type", "text");
                paidContent = List.of(textBlock);
            }
        }
        item.put("paid_content", paidContent);
        // 卡密商品库存按未使用卡密数量
        if (product.getProductType() != null && product.getProductType() == 3 && product.getCardGroupId() != null) {
            Long cardCount = eCardMapper.selectCount(new LambdaQueryWrapper<ECard>()
                    .eq(ECard::getGroupId, product.getCardGroupId())
                    .eq(ECard::getIsUse, 0));
            item.put("product_stock", cardCount == null ? 0 : cardCount.intValue());
        }
        // 添加浏览记录（对齐 PHP Product::detail：登录会员浏览详情时写入 history_product_ids）
        if (viewerId != null) recordHistory(viewerId, productId);

        List<ProductSku> skuEntities = productSkuMapper.selectSkuByProductId(productId);
        List<Map<String, Object>> skuList = new ArrayList<>(skuEntities.size());
        for (ProductSku sku : skuEntities) {
            Map<String, Object> row = toMap(sku);
            row.put("skuData", parseJsonList(row.get("skuData")));
            skuList.add(row);
        }
        List<Map<String, Object>> picList = new ArrayList<>();
        for (ProductGallery gallery : productGalleryMapper.selectByProductId(productId)) {
            Map<String, Object> row = toMap(gallery);
            // 对齐 ProductGalleryService::getProductGalleryList：前台隐藏源图
            row.remove("picOriginal");
            picList.add(row);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("item", item);
        data.put("desc_arr", parseDescArr(product.getProductDesc()));
        data.put("sku_list", skuList);
        data.put("pic_list", picList);
        data.put("video_list", productMapper.selectVideos(productId));
        data.put("attr_list", loadAttrList(productId));
        data.put("rank_detail", loadRankDetail(productId));
        data.put("seckill_detail", List.of());
        data.put("service_list", loadServiceList(product.getProductServiceIds()));
        data.put("checked_value", selectSkuValues(sku_id, skuList));
        data.put("consultation_total", feedbackMapper.selectCount(new LambdaQueryWrapper<Feedback>()
                .eq(Feedback::getProductId, productId)));
        return R.ok(data);
    }

    /** 对齐 ProductAttributesService::getAttrList：normal / spe / extra 按属性名分组 */
    private Map<String, Object> loadAttrList(Integer productId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("normal", List.of());
        result.put("spe", List.of());
        result.put("extra", List.of());
        String[] types = {"normal", "spe", "extra"};
        List<ProductAttributes> attrs = productAttributesMapper.selectList(
                new LambdaQueryWrapper<ProductAttributes>()
                        .eq(ProductAttributes::getProductId, productId)
                        .orderByAsc(ProductAttributes::getAttributesId));
        Map<String, Map<String, List<Map<String, Object>>>> grouped = new LinkedHashMap<>();
        for (ProductAttributes attr : attrs) {
            int type = attr.getAttrType() == null ? 0 : attr.getAttrType();
            if (type < 0 || type > 2) continue;
            String typeKey = types[type];
            String name = attr.getAttrName() == null ? "" : attr.getAttrName();
            grouped.computeIfAbsent(typeKey, k -> new LinkedHashMap<>())
                    .computeIfAbsent(name, k -> new ArrayList<>())
                    .add(toMap(attr));
        }
        grouped.forEach((typeKey, byName) -> {
            List<Map<String, Object>> groups = new ArrayList<>();
            byName.forEach((name, list) -> {
                Map<String, Object> group = new LinkedHashMap<>();
                group.put("attr_name", name);
                group.put("attr_list", list);
                groups.add(group);
            });
            result.put(typeKey, groups);
        });
        return result;
    }

    /** 对齐 ProductServices::getServiceList：默认开启的服务按排序输出 */
    private List<Map<String, Object>> loadServiceList(String serviceIdsJson) {
        List<Integer> ids = parseIntList(serviceIdsJson);
        if (ids.isEmpty()) return List.of();
        List<ProductServices> services = productServicesMapper.selectList(
                new LambdaQueryWrapper<ProductServices>()
                        .in(ProductServices::getProductServiceId, ids)
                        .eq(ProductServices::getDefaultOn, 1)
                        .orderByAsc(ProductServices::getSortOrder)
                        .orderByAsc(ProductServices::getProductServiceId));
        List<Map<String, Object>> result = new ArrayList<>(services.size());
        for (ProductServices service : services) result.add(toMap(service));
        return result;
    }

    /** 对齐 CommentService::getProductCommentRankDetail */
    private Map<String, Object> loadRankDetail(Integer productId) {
        List<Integer> ids = productIdsWithRelated(productId);
        if (ids.isEmpty()) {
            Map<String, Object> empty = new LinkedHashMap<>();
            empty.put("total", 0);
            empty.put("average_rank", 0);
            empty.put("good_percent", 0);
            return empty;
        }
        List<Comment> comments = commentMapper.selectList(new LambdaQueryWrapper<Comment>()
                .in(Comment::getProductId, ids));
        int total = comments.size();
        int sum = 0;
        int good = 0;
        for (Comment comment : comments) {
            int rank = comment.getCommentRank() == null ? 0 : comment.getCommentRank();
            sum += rank;
            if (rank >= 4) good++;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("average_rank", total == 0 ? 0 : sum / total);
        result.put("good_percent", total == 0 ? 0 : good * 100 / total);
        return result;
    }

    /** 对齐 ProductService::getProductDescArr：按分割标记拆分为图文数组 */
    private List<Map<String, Object>> parseDescArr(String html) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (html == null || html.isEmpty()) return result;
        java.util.regex.Pattern imgPattern = java.util.regex.Pattern
                .compile("<img.*?src=[\"']+(.*?)[\"']+", java.util.regex.Pattern.CASE_INSENSITIVE);
        for (String part : html.split("<div data-division=1></div>", -1)) {
            Map<String, Object> row = new LinkedHashMap<>();
            if (part.contains("desc-pic-item")) {
                java.util.regex.Matcher matcher = imgPattern.matcher(part);
                row.put("type", "pic");
                row.put("pic", matcher.find() ? matcher.group(1) : "");
            } else {
                row.put("type", "text");
            }
            row.put("html", part);
            result.add(row);
        }
        return result;
    }

    /** 对齐 ProductDetailService::getSelectValue：按 sku_id 返回 ["属性名:属性值", ...] */
    private List<String> selectSkuValues(Integer skuId, List<Map<String, Object>> skuList) {
        if (skuId == null || skuId <= 0) return List.of();
        for (Map<String, Object> sku : skuList) {
            Object id = sku.get("skuId");
            if (id == null || !skuId.equals(((Number) id).intValue())) continue;
            List<String> values = new ArrayList<>();
            for (Map<String, Object> pair : parseJsonList(sku.get("skuData"))) {
                values.add(String.valueOf(pair.get("name")) + ":" + String.valueOf(pair.get("value")));
            }
            return values;
        }
        return List.of();
    }

    /** 记录最近浏览：去重后置顶，最多保留 20 条（对齐 PHP UserInfoService::historyProductRecord） */
    private void recordHistory(Integer userId, Integer productId) {
        if (userId == null || productId == null || productId <= 0) return;
        try {
            User user = userMapper.selectById(userId);
            if (user == null) return;
            List<Integer> ids = new ArrayList<>();
            String raw = user.getHistoryProductIds();
            if (raw != null && !raw.isBlank()) {
                String s = raw.replace("[", "").replace("]", "").replace("\"", "").trim();
                if (!s.isEmpty()) {
                    for (String part : s.split(",")) {
                        try {
                            ids.add(Integer.valueOf(part.trim()));
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
            ids.removeIf(id -> id.equals(productId));
            ids.add(0, productId);
            if (ids.size() > 20) ids = new ArrayList<>(ids.subList(0, 20));
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < ids.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(ids.get(i));
            }
            sb.append("]");
            User update = new User();
            update.setUserId(userId);
            update.setHistoryProductIds(sb.toString());
            userMapper.updateById(update);
        } catch (Exception ignored) {
            // 浏览记录失败不影响商品详情
        }
    }

    private Map<String, Object> toMap(Object bean) {
        Map<String, Object> map = objectMapper.convertValue(bean,
                new TypeReference<LinkedHashMap<String, Object>>() {
                });
        map.remove("params");
        return map;
    }

    /** 解析原始 JSON 数组（如关联商品 ID 列表），保留下标/数字元素，不做对象过滤 */
    private List<Object> parseRawJsonList(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            Object parsed = objectMapper.readValue(raw, Object.class);
            if (parsed instanceof List<?> list) return new ArrayList<>(list);
        } catch (Exception ignored) {
            // 非 JSON 按空列表处理
        }
        return List.of();
    }

    private List<Map<String, Object>> parseJsonList(Object raw) {
        Object parsed = raw;
        if (raw instanceof String s) {
            if (s.isBlank()) return List.of();
            try {
                parsed = objectMapper.readValue(s, Object.class);
            } catch (Exception ignored) {
                return List.of();
            }
        }
        if (parsed instanceof List<?> list) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object element : list) {
                if (element instanceof Map<?, ?> m) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    m.forEach((k, v) -> row.put(String.valueOf(k), v));
                    out.add(row);
                }
            }
            return out;
        }
        return List.of();
    }

    private List<Integer> parseIntList(String raw) {
        List<Integer> result = new ArrayList<>();
        if (raw == null || raw.isBlank()) return result;
        try {
            Object parsed = objectMapper.readValue(raw, Object.class);
            if (parsed instanceof List<?> list) {
                for (Object element : list) {
                    int value = toInt(element);
                    if (value > 0) result.add(value);
                }
            }
        } catch (Exception ignored) {
            // 非 JSON 文本按空处理
        }
        return result;
    }

    /** 商品列表 /product/product/list（对齐 Product::list：records / total / waitingCheckedCount） */
    @GetMapping("/list")
    public R<Map<String, Object>> list(@RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) Integer categoryId,
                                       @RequestParam(required = false) Integer brandId,
                                       @RequestParam(required = false) String ids,
                                       @RequestParam(required = false) String introType,
                                       @RequestParam(required = false) Integer shopId,
                                       @RequestParam(required = false) Integer page,
                                       @RequestParam(required = false) Integer size,
                                       @RequestParam(required = false) String sortField,
                                       @RequestParam(required = false) String sortOrder) {
        int pageNum = page == null || page < 1 ? 1 : page;
        int pageSize = size == null || size < 1 ? 15 : Math.min(size, 100);
        Product query = new Product();
        if (shopId != null && shopId >= 0) query.setShopId(shopId);
        applyIntroType(query, introType);
        List<Integer> idList = parseIds(ids);
        if (ids != null && !ids.trim().isEmpty() && idList.isEmpty()) {
            // 对齐 Product::list 严格校验 ids 非法
            return R.fail("参数ids非法");
        }
        // 对齐 filterQuery：category_id 展开为 catAllChildIds(category_id)（含自身与可见子分类）
        List<Integer> categoryIds = categoryId != null && categoryId > 0
                ? categoryIdsWithChildren(categoryId) : null;
        Page<Product> result = new Page<>(pageNum, pageSize);
        String field = safeSortField(sortField);
        String order = "asc".equalsIgnoreCase(sortOrder) ? "asc" : "desc";
        productService.selectOnSaleList(result, query, keyword, categoryId, categoryIds, brandId,
                idList, field, order);
        List<Product> records = new ArrayList<>(result.getRecords());
        if (!idList.isEmpty()) {
            // 原版 Product::list：ids 存在时按 FIELD(product_id, ids) 保序
            Map<Integer, Integer> orderMap = new HashMap<>();
            for (int i = 0; i < idList.size(); i++) orderMap.putIfAbsent(idList.get(i), i);
            records.sort(Comparator.comparingInt(item ->
                    orderMap.getOrDefault(item.getProductId(), Integer.MAX_VALUE)));
        }
        // 对齐 ProductService::getFilterResult：附带 productSku、price、isSeckill、seckillEndTime
        Map<Integer, List<ProductSku>> skuMap = new HashMap<>();
        if (!records.isEmpty()) {
            List<Integer> productIds = new ArrayList<>();
            for (Product product : records) {
                if (product.getProductId() != null) productIds.add(product.getProductId());
            }
            if (!productIds.isEmpty()) {
                List<ProductSku> skus = productSkuMapper.selectList(new LambdaQueryWrapper<ProductSku>()
                        .in(ProductSku::getProductId, productIds)
                        .orderByAsc(ProductSku::getSkuId));
                for (ProductSku sku : skus) {
                    skuMap.computeIfAbsent(sku.getProductId(), k -> new ArrayList<>()).add(sku);
                }
            }
        }
        List<Map<String, Object>> recordList = new ArrayList<>(records.size());
        for (Product product : records) {
            Map<String, Object> row = objectMapper.convertValue(product,
                    new TypeReference<LinkedHashMap<String, Object>>() {
                    });
            row.remove("params");
            List<ProductSku> skus = skuMap.getOrDefault(product.getProductId(), List.of());
            Integer firstSkuId = skus.isEmpty() ? 0 : skus.get(0).getSkuId();
            Map<String, Object> availability = productService.getProductSkuDetail(product.getProductId(), firstSkuId);
            row.put("price", availability == null ? product.getProductPrice() : availability.get("price"));
            row.put("is_seckill", availability == null ? 0 : availability.getOrDefault("is_seckill", 0));
            row.put("seckill_end_time", availability == null ? "" : availability.getOrDefault("seckill_end_time", ""));
            List<Map<String, Object>> skuPayload = new ArrayList<>(skus.size());
            for (ProductSku sku : skus) {
                Map<String, Object> skuRow = objectMapper.convertValue(sku,
                        new TypeReference<LinkedHashMap<String, Object>>() {
                        });
                skuRow.remove("params");
                skuPayload.add(skuRow);
            }
            row.put("productSku", skuPayload);
            recordList.add(row);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", recordList);
        data.put("total", result.getTotal());
        data.put("waiting_checked_count", 0);
        return R.ok(data);
    }

    /** 收集分类自身及全部 is_show=1 子分类 id（对齐 CategoryService::catAllChildIds） */
    private List<Integer> categoryIdsWithChildren(Integer categoryId) {
        List<Category> rows = categoryService.list(new LambdaQueryWrapper<Category>()
                .eq(Category::getIsShow, 1));
        Map<Integer, List<Integer>> childrenByParent = new HashMap<>();
        for (Category row : rows) {
            int parentId = row.getParentId() == null ? 0 : row.getParentId();
            if (row.getCategoryId() != null && row.getCategoryId() != parentId) {
                childrenByParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(row.getCategoryId());
            }
        }
        Set<Integer> collected = new LinkedHashSet<>();
        collectCategoryIds(categoryId, childrenByParent, collected);
        if (collected.isEmpty()) collected.add(categoryId);
        return new ArrayList<>(collected);
    }

    private void collectCategoryIds(Integer categoryId, Map<Integer, List<Integer>> childrenByParent,
                                    Set<Integer> collected) {
        if (categoryId == null || !collected.add(categoryId)) return;
        for (Integer child : childrenByParent.getOrDefault(categoryId, List.of())) {
            collectCategoryIds(child, childrenByParent, collected);
        }
    }

    /** SKU可用性 /product/product/getProductAvailability：对齐 PHP 仅返回 origin_price/price/stock/promotion */
    @GetMapping("/getProductAvailability")
    public R<Map<String, Object>> availability(@RequestHeader(value = "Authorization", required = false) String auth,
                                               @RequestParam Integer id,
                                               @RequestParam(required = false) Integer sku_id,
                                               @RequestParam(value = "skuId", required = false) Integer skuId,
                                               @RequestParam(required = false) String extraAttrIds,
                                               @RequestParam(required = false) String extra_attr_ids) {
        Integer userId = tokenService.getUserIdFromHeader(auth);
        String attrs = extraAttrIds != null ? extraAttrIds : extra_attr_ids;
        Integer sid = sku_id != null ? sku_id : skuId;
        Map<String, Object> detail = productService.getProductSkuDetail(id, sid, userId, attrs, false);
        Map<String, Object> result = new LinkedHashMap<>();
        if (detail == null) return R.ok(result);
        for (String key : List.of("origin_price", "price", "stock", "promotion")) {
            result.put(key, detail.get(key));
        }
        return R.ok(result);
    }

    private Map<String, Object> availabilityPayload(Integer productId, Integer skuId) {
        Map<String, Object> detail = productService.getProductSkuDetail(productId, skuId);
        Map<String, Object> result = new LinkedHashMap<>();
        if (detail == null) return result;
        for (String key : List.of("origin_price", "price", "stock", "promotion")) {
            result.put(key, detail.get(key));
        }
        return result;
    }

    /** 批量SKU可用性 /product/product/getBatchProductAvailability */
    @GetMapping("/getBatchProductAvailability")
    public R<Map<String, Object>> batchAvailability(@RequestParam String skuIds) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (String sid : skuIds.split(",")) {
            try {
                Integer skuId = Integer.valueOf(sid.trim());
                ProductSku sku = productService.getSkuById(skuId);
                if (sku != null) {
                    result.put(sid.trim(), availabilityPayload(sku.getProductId(), skuId));
                }
            } catch (NumberFormatException ignored) {
                // 跳过非法sku id
            }
        }
        return R.ok(result);
    }

    /** 批量价格 /product/product/getPriceInBatches */
    @PostMapping("/getPriceInBatches")
    public R<List<Map<String, Object>>> priceInBatches(@RequestBody List<Map<String, Object>> products) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (products == null) return R.ok(result);
        for (Map<String, Object> item : products) {
            Integer productId = toInt(item.get("productId"));
            Integer skuId = toInt(item.get("skuId"));
            Map<String, Object> availability = productService.getProductSkuDetail(productId, skuId);
            if (availability != null) {
                availability.put("sku_id", skuId);
                availability.put("product_id", productId);
                result.add(availability);
            }
        }
        return R.ok(result);
    }

    /** 订单金额计算 /product/product/getProductAmount */
    @PostMapping("/getProductAmount")
    public R<Map<String, Object>> getProductAmount(@RequestParam Integer id,
                                                   @RequestBody List<Map<String, Object>> sku_item) {
        int count = 0;
        java.math.BigDecimal total = java.math.BigDecimal.ZERO;
        if (sku_item != null) {
            for (Map<String, Object> item : sku_item) {
                Integer skuId = toInt(item.get("sku_id"));
                Integer num = toInt(item.get("num"));
                Map<String, Object> detail = productService.getProductSkuDetail(id, skuId);
                if (detail != null) {
                    count += num;
                    java.math.BigDecimal price = (java.math.BigDecimal) detail.get("price");
                    total = total.add(price.multiply(java.math.BigDecimal.valueOf(num)));
                }
            }
        }
        return R.ok(Map.of("count", count, "total", total));
    }

    /** 是否收藏 /product/product/isCollect（对齐 ProductDetailService::getIsCollect） */
    @GetMapping("/isCollect")
    public R<Boolean> isCollect(@RequestHeader(value = "Authorization", required = false) String auth,
                               @RequestParam(required = false) Integer id) {
        Integer userId = tokenService.getUserIdFromHeader(auth);
        if (userId == null || id == null || id <= 0) return R.ok(false);
        Long count = collectProductMapper.selectCount(new LambdaQueryWrapper<CollectProduct>()
                .eq(CollectProduct::getUserId, userId)
                .eq(CollectProduct::getProductId, id));
        return R.ok(count != null && count > 0);
    }

    /** 商品优惠券列表 /product/product/getCoupon（对齐 Product::getCouponList） */
    @GetMapping("/getCoupon")
    public R<List<Map<String, Object>>> getCoupon(@RequestHeader(value = "Authorization", required = false) String auth,
                                                  @RequestParam(required = false) Integer id) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (id == null || id <= 0) return R.ok(result);
        Product product = productMapper.selectById(id);
        if (product == null) return R.ok(result);
        Integer userId = tokenService.getUserIdFromHeader(auth);
        int now = (int) (System.currentTimeMillis() / 1000);
        int shopId = product.getShopId() == null ? 0 : product.getShopId();
        List<Coupon> coupons = couponMapper.selectList(new LambdaQueryWrapper<Coupon>()
                .eq(Coupon::getShopId, shopId)
                .eq(Coupon::getIsShow, 1)
                .eq(Coupon::getIsDelete, 0)
                .and(w -> w.and(q -> q.le(Coupon::getUseStartDate, now).ge(Coupon::getUseEndDate, now))
                        .or().eq(Coupon::getSendType, 0)));
        java.util.Set<Integer> receivedIds = new java.util.HashSet<>();
        if (userId != null) {
            List<UserCoupon> userCoupons = userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                    .eq(UserCoupon::getUserId, userId)
                    .and(w -> w.eq(UserCoupon::getUsedTime, 0).or().isNull(UserCoupon::getUsedTime)));
            for (UserCoupon uc : userCoupons) {
                if (uc.getCouponId() != null) receivedIds.add(uc.getCouponId());
            }
        }
        List<Map<String, Object>> unclaimed = new ArrayList<>();
        List<Map<String, Object>> claimed = new ArrayList<>();
        for (Coupon coupon : coupons) {
            List<Integer> rangeData = parseIntList(coupon.getSendRangeData());
            int sendRange = coupon.getSendRange() == null ? 0 : coupon.getSendRange();
            if (sendRange == 3 && !rangeData.contains(id)) continue;
            if (sendRange == 4 && rangeData.contains(id)) continue;
            Map<String, Object> row = couponPayloadForProduct(coupon);
            long receiveNum = 0;
            if (userId != null) {
                Long cnt = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                        .eq(UserCoupon::getCouponId, coupon.getCouponId())
                        .eq(UserCoupon::getUserId, userId));
                receiveNum = cnt == null ? 0 : cnt;
            }
            row.put("receiveNum", receiveNum);
            boolean received = userId != null && receivedIds.contains(coupon.getCouponId());
            row.put("isReceive", received ? 1 : 0);
            if (received) claimed.add(row); else unclaimed.add(row);
        }
        result.addAll(unclaimed);
        result.addAll(claimed);
        return R.ok(result);
    }

    private Map<String, Object> couponPayloadForProduct(Coupon c) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("couponId", c.getCouponId());
        item.put("couponName", c.getCouponName());
        item.put("couponMoney", formatAmount(c.getCouponMoney()));
        item.put("couponDiscount", formatAmount(c.getCouponDiscount()));
        item.put("couponDesc", c.getCouponDesc());
        item.put("couponType", c.getCouponType());
        item.put("sendRange", c.getSendRange());
        item.put("sendRangeData", parseIntList(c.getSendRangeData()));
        item.put("minOrderAmount", formatAmount(c.getMinOrderAmount()));
        item.put("sendStartDate", formatDate(c.getSendStartDate()));
        item.put("sendEndDate", formatDate(c.getSendEndDate()));
        item.put("sendType", c.getSendType());
        item.put("useDay", c.getUseDay());
        item.put("useStartDate", formatDate(c.getUseStartDate()));
        item.put("useEndDate", formatDate(c.getUseEndDate()));
        item.put("isShow", c.getIsShow());
        item.put("isGlobal", c.getIsGlobal());
        item.put("isNewUser", c.getIsNewUser());
        item.put("enabledClickGet", c.getEnabledClickGet());
        item.put("limitUserRank", parseIntList(c.getLimitUserRank()));
        item.put("shopId", c.getShopId());
        item.put("isDelete", c.getIsDelete());
        item.put("limitNum", c.getLimitNum());
        item.put("delayDay", c.getDelayDay());
        item.put("sendNum", c.getSendNum());
        item.put("maxOrderAmount", formatAmount(c.getMaxOrderAmount()));
        item.put("couponUnit", c.getCouponUnit());
        item.put("reduceType", c.getReduceType());
        item.put("addTime", formatDate(c.getAddTime()));
        item.put("isReceive", 0);
        item.put("receiveNum", 0);
        return item;
    }

    /** 商品评论统计 /product/product/getComment（对齐 CommentService::getProductCommentDetail） */
    @GetMapping("/getComment")
    public R<Map<String, Object>> getComment(@RequestParam(required = false) Integer id) {
        List<Integer> ids = productIdsWithRelated(id);
        List<Comment> comments = ids.isEmpty() ? List.of() : commentMapper.selectList(
                new LambdaQueryWrapper<Comment>().in(Comment::getProductId, ids));
        int total = comments.size();
        int good = 0, moderate = 0, bad = 0, show = 0;
        for (Comment comment : comments) {
            int rank = comment.getCommentRank() == null ? 0 : comment.getCommentRank();
            if (rank >= 4) good++;
            else if (rank == 3) moderate++;
            else bad++;
            if (comment.getShowPics() != null && !comment.getShowPics().isBlank()
                    && !"[]".equals(comment.getShowPics())) show++;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("good_count", good);
        result.put("moderate_count", moderate);
        result.put("bad_count", bad);
        result.put("show_count", show);
        result.put("good_percent", total == 0 ? 0 : good * 100 / total);
        result.put("moderate_percent", total == 0 ? 0 : moderate * 100 / total);
        result.put("bad_percent", total == 0 ? 0 : bad * 100 / total);
        return R.ok(result);
    }

    /** 商品评论列表 /product/product/getCommentList（对齐 Product::getCommentList / CommentService::getProductCommentList） */
    @GetMapping("/getCommentList")
    public R<Map<String, Object>> getCommentList(@RequestParam(required = false) Integer id,
                                                 @RequestParam(required = false, defaultValue = "1") Integer type,
                                                 @RequestParam(required = false, defaultValue = "1") Integer page) {
        Map<String, Object> result = new LinkedHashMap<>();
        List<Integer> ids = productIdsWithRelated(id);
        if (ids.isEmpty()) {
            result.put("records", List.of());
            result.put("total", 0);
            return R.ok(result);
        }
        LambdaQueryWrapper<Comment> qw = new LambdaQueryWrapper<Comment>()
                .in(Comment::getProductId, ids)
                .eq(Comment::getParentId, 0);
        int t = type == null ? 1 : type;
        if (t == 2) qw.ge(Comment::getCommentRank, 4);
        else if (t == 3) qw.eq(Comment::getCommentRank, 3);
        else if (t == 4) qw.le(Comment::getCommentRank, 2);
        else if (t == 5) {
            qw.isNotNull(Comment::getShowPics).ne(Comment::getShowPics, "").ne(Comment::getShowPics, "[]");
            qw.eq(Comment::getIsShowed, 1);
        }
        qw.orderByDesc(Comment::getAddTime).orderByDesc(Comment::getCommentId);
        List<Comment> all = commentMapper.selectList(qw);
        int total = all.size();
        int pageNum = page == null || page < 1 ? 1 : page;
        int from = (pageNum - 1) * 10;
        List<Map<String, Object>> records = new ArrayList<>();
        if (from < total) {
            for (Comment c : all.subList(from, Math.min(total, from + 10))) {
                records.add(commentViewForProduct(c));
            }
        }
        result.put("records", records);
        result.put("total", total);
        return R.ok(result);
    }

    /** 商品评价列表行（对齐 CommentService::getProductCommentList：附 reply / skuData） */
    private Map<String, Object> commentViewForProduct(Comment c) {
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
        m.put("commentTag", ShopOrderViewService.parseJsonArray(c.getCommentTag()));
        m.put("showPics", ShopOrderViewService.parseJsonArray(c.getShowPics()));
        m.put("isRecommend", c.getIsRecommend());
        m.put("isTop", c.getIsTop());
        m.put("isShowed", c.getIsShowed());
        m.put("isDefault", c.getIsDefault());
        m.put("sortOrder", c.getSortOrder());
        m.put("shopId", c.getShopId());
        // 规格信息取自订单项
        if (c.getOrderItemId() != null && c.getOrderItemId() > 0) {
            com.amy.shopadmin.domain.entity.OrderItem orderItem = orderItemMapper.selectById(c.getOrderItemId());
            if (orderItem != null) {
                m.put("skuId", orderItem.getSkuId());
                List<Map<String, Object>> skuData = new ArrayList<>();
                for (Map<String, Object> pair : ShopOrderViewService.parseSkuPairs(orderItem.getSkuData())) {
                    skuData.add(pair);
                }
                m.put("skuData", skuData);
            }
        }
        Comment reply = commentMapper.selectOne(new LambdaQueryWrapper<Comment>()
                .eq(Comment::getParentId, c.getCommentId())
                .orderByDesc(Comment::getCommentId).last("limit 1"));
        if (reply != null) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("commentId", reply.getCommentId());
            r.put("userId", reply.getUserId());
            r.put("username", reply.getUsername());
            r.put("content", reply.getContent());
            r.put("addTime", ShopOrderViewService.formatTime(reply.getAddTime()));
            r.put("parentId", reply.getParentId());
            m.put("reply", r);
        } else {
            m.put("reply", null);
        }
        return m;
    }

    /** 商品及其关联推荐商品id（对齐 CommentService::getProductIds） */
    private List<Integer> productIdsWithRelated(Integer id) {
        List<Integer> ids = new ArrayList<>();
        if (id == null || id <= 0) return ids;
        List<Integer> related = productRelatedMapper.selectRelatedIds(id);
        if (related != null) {
            for (Integer rid : related) {
                if (rid != null && !ids.contains(rid)) ids.add(rid);
            }
        }
        ids.add(0, id);
        return ids;
    }

    private static String formatDate(Integer timestamp) {
        if (timestamp == null || timestamp <= 0) return "";
        return DATE_TIME_FMT.format(Instant.ofEpochSecond(timestamp).atZone(ZoneId.systemDefault()));
    }

    private static String formatAmount(BigDecimal value) {
        if (value == null) return "0";
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() <= 0) return stripped.toBigInteger().toString();
        return stripped.toPlainString();
    }

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private List<Integer> parseIds(String ids) {
        List<Integer> result = new ArrayList<>();
        if (ids == null || ids.trim().isEmpty()) return result;
        for (String s : ids.split(",")) {
            String token = s.trim();
            if (token.isEmpty()) return new ArrayList<>();
            try {
                int value = Integer.parseInt(token);
                if (value <= 0) return new ArrayList<>();
                result.add(value);
            } catch (NumberFormatException ignored) {
                return new ArrayList<>();
            }
        }
        return result;
    }

    /** 商品类型：new/hot/best 或 is_new/is_hot/is_best → is_best/is_new/is_hot = 1 */
    private void applyIntroType(Product query, String introType) {
        if (introType == null || introType.trim().isEmpty()) return;
        String value = introType.trim();
        if ("new".equals(value) || "isNew".equals(value) || "is_new".equals(value)) query.setIsNew(1);
        else if ("hot".equals(value) || "isHot".equals(value) || "is_hot".equals(value)) query.setIsHot(1);
        else if ("best".equals(value) || "isBest".equals(value) || "is_best".equals(value)) query.setIsBest(1);
    }

    /** 排序字段白名单（兼容前端传小驼峰如 productPrice，按原版 Request::only 转下划线） */
    private String safeSortField(String sortField) {
        if (sortField == null || sortField.trim().isEmpty()) return "product_id";
        String value = camelToSnake(sortField.trim());
        return switch (value) {
            case "product_id", "product_price", "market_price", "click_count",
                 "sort_order", "add_time", "product_stock", "virtual_sales" -> value;
            default -> "product_id";
        };
    }

    private static String camelToSnake(String key) {
        StringBuilder sb = new StringBuilder(key.length() + 4);
        for (char c : key.toCharArray()) {
            if (Character.isUpperCase(c)) {
                sb.append('_').append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private Integer toInt(Object o) {
        if (o == null) return 0;
        try { return Integer.valueOf(o.toString()); } catch (Exception e) { return 0; }
    }
}
