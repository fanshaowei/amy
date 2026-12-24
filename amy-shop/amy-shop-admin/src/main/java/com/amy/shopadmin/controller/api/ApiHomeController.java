package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopConfigStore;
import com.amy.shopadmin.common.ShopDecorateStore;
import com.amy.shopadmin.domain.entity.Category;
import com.amy.shopadmin.domain.entity.Coupon;
import com.amy.shopadmin.domain.entity.Decorate;
import com.amy.shopadmin.domain.entity.DecorateDiscrete;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.domain.entity.Seckill;
import com.amy.shopadmin.domain.entity.SeckillItem;
import com.amy.shopadmin.mapper.CouponMapper;
import com.amy.shopadmin.mapper.SeckillItemMapper;
import com.amy.shopadmin.mapper.SeckillMapper;
import com.amy.shopadmin.service.ICategoryService;
import com.amy.shopadmin.service.IProductService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 前台首页（uniapp）：严格对齐原版 api 路由 home/home/*。
 *
 * <p>实现基准：php/app/api/controller/home/Home.php、php/app/service/admin/decorate/DecorateService.php、
 * DecorateDiscreteService.php、MobileCatNavService.php、php/app/service/admin/promotion/SeckillService.php、
 * CouponService.php。首页装修数据直接读 decorate.data（移动端首页发布版），
 * 分类导航由 mobile_cat_nav 组装，优惠券/秒杀读取 promotion 业务表。</p>
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/home/home")
public class ApiHomeController {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final IProductService productService;
    private final ICategoryService categoryService;
    private final ShopDecorateStore decorateStore;
    private final ShopConfigStore configStore;
    private final CouponMapper couponMapper;
    private final SeckillMapper seckillMapper;
    private final SeckillItemMapper seckillItemMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 首页装修 /home/home/index
     * 对齐 DecorateService::getAppPreviewDecorate / getDecorate / getAppHomeDecorate。
     */
    @GetMapping("/index")
    public R<Map<String, Object>> index(@RequestParam(required = false) Integer previewId,
                                        @RequestParam(name = "preview_id", required = false) Integer previewIdSnake,
                                        @RequestParam(required = false) Integer decorateId,
                                        @RequestParam(name = "decorate_id", required = false) Integer decorateIdSnake) {
        int pid = firstPositive(previewId, previewIdSnake);
        int did = firstPositive(decorateId, decorateIdSnake);
        if (pid > 0) {
            Decorate decorate = decorateStore.getDecorate(ShopDecorateStore.TYPE_H5, pid);
            if (decorate == null) return R.fail("模板不存在" + pid);
            return R.ok(decorateStore.indexPayload(decorate, true, false));
        }
        if (did > 0) {
            Decorate decorate = decorateStore.getDecorate(ShopDecorateStore.TYPE_H5, did);
            if (decorate == null) return R.fail("模板不存在" + did);
            return R.ok(decorateStore.indexPayload(decorate, false, false));
        }
        Decorate home = decorateStore.getHomeDecorate();
        if (home == null) return R.fail("模板不存在");
        return R.ok(decorateStore.indexPayload(home, false, true));
    }

    /** 首页分类栏 /home/home/mobileCatNav（sort mobile_cat_nav_id desc） */
    @GetMapping("/mobileCatNav")
    public R<List<Map<String, Object>>> mobileCatNav() {
        List<Map<String, Object>> list = decorateStore.mobileCatNavList(true);
        Collections.reverse(list);
        return R.ok(list);
    }

    /** 移动端导航栏 /home/home/mobileNav：返回 decorate_discrete（data 解析为对象） */
    @GetMapping("/mobileNav")
    public R<Map<String, Object>> mobileNav(@RequestParam(required = false) String decorateSn,
                                            @RequestParam(name = "decorate_sn", required = false) String decorateSnSnake) {
        String sn = (decorateSn != null && !decorateSn.isEmpty()) ? decorateSn
                : (decorateSnSnake != null && !decorateSnSnake.isEmpty()) ? decorateSnSnake : "mobileNav";
        DecorateDiscrete row = decorateStore.findDiscrete(sn);
        if (row == null) return R.ok();
        return R.ok(decorateStore.discreteRow(row));
    }

    /** 客服设置项 /home/home/getCustomerServiceConfig（对齐 Home::customerServiceConfig） */
    @GetMapping("/getCustomerServiceConfig")
    public R<Map<String, Object>> getCustomerServiceConfig() {
        int serviceType = parseInt(configStore.raw("kefuType"), 0);
        int openType = parseInt(configStore.raw("kefuYzfType"), 0);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("h5_domain", nvl(configStore.raw("h5Domain")));
        data.put("corp_id", "");
        switch (serviceType) {
            case 0:
                break;
            case 1:
                data.put("url", "https://yzf.qq.com/xv/web/static/chat/index.html?sign="
                        + nvl(configStore.raw("kefuYzfSign")));
                data.put("corp_id", configStore.raw("corpId"));
                break;
            case 2:
                data.put("url", "https://work.weixin.qq.com/kfid/" + nvl(configStore.raw("kefuWorkwxId")));
                openType = 0;
                data.put("corp_id", configStore.raw("corpId"));
                break;
            case 3:
                data.put("url", configStore.raw("kefuCode"));
                break;
            case 4:
                data.put("url", "");
                break;
            default:
                break;
        }
        data.put("open_type", openType);
        data.put("service_type", serviceType);
        data.put("show", serviceType > 0 ? 1 : 0);
        return R.ok(data);
    }

    /** 首页优惠券 /home/home/getCoupon（对齐 Home::getCoupon + CouponService::getFilterResult） */
    @GetMapping("/getCoupon")
    public R<List<Map<String, Object>>> getCoupon() {
        int now = (int) Instant.now().getEpochSecond();
        List<Coupon> rows = couponMapper.selectList(new LambdaQueryWrapper<Coupon>()
                .eq(Coupon::getIsDelete, 0)
                .eq(Coupon::getIsShow, 1)
                .and(wrapper -> wrapper
                        .and(inner -> inner.le(Coupon::getUseStartDate, now).ge(Coupon::getUseEndDate, now))
                        .or().eq(Coupon::getSendType, 0))
                .orderByDesc(Coupon::getAddTime)
                .orderByDesc(Coupon::getCouponId)
                .last("limit 5"));
        List<Map<String, Object>> result = new ArrayList<>(rows.size());
        for (Coupon coupon : rows) result.add(couponPayload(coupon));
        return R.ok(result);
    }

    /** 首页秒杀 /home/home/getSeckill（对齐 Home::getSeckill + SeckillService::getSeckillProductList） */
    @GetMapping("/getSeckill")
    public R<Map<String, Object>> getSeckill(@RequestParam(required = false) Integer page,
                                             @RequestParam(required = false) Integer un_started,
                                             @RequestParam(required = false) Integer unStarted) {
        int pageNum = page == null || page < 1 ? 1 : page;
        int unStartedFlag = unStarted != null ? unStarted : (un_started == null ? 0 : un_started);
        int now = (int) Instant.now().getEpochSecond();

        LambdaQueryWrapper<Seckill> wrapper = new LambdaQueryWrapper<>();
        if (unStartedFlag == 1) {
            wrapper.gt(Seckill::getSeckillStartTime, now);
        } else {
            wrapper.lt(Seckill::getSeckillStartTime, now).gt(Seckill::getSeckillEndTime, now);
        }
        wrapper.orderByAsc(Seckill::getSeckillId);
        List<Seckill> seckills = seckillMapper.selectPage(new Page<>(pageNum, 15), wrapper).getRecords();

        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> records = new ArrayList<>();
        result.put("records", records);
        result.put("total", 0);
        if (seckills.isEmpty()) return R.ok(result);

        Map<Integer, Seckill> seckillByProduct = new LinkedHashMap<>();
        List<Integer> seckillIds = new ArrayList<>();
        for (Seckill seckill : seckills) {
            seckillIds.add(seckill.getSeckillId());
            if (seckill.getProductId() != null) seckillByProduct.putIfAbsent(seckill.getProductId(), seckill);
        }
        List<SeckillItem> items = seckillItemMapper.selectList(new LambdaQueryWrapper<SeckillItem>()
                .in(SeckillItem::getSeckillId, seckillIds)
                .orderByAsc(SeckillItem::getSeckillPrice));
        Map<Integer, List<SeckillItem>> itemsBySeckill = new LinkedHashMap<>();
        Map<Integer, SeckillItem> firstItemByProduct = new LinkedHashMap<>();
        Set<Integer> productIds = new LinkedHashSet<>();
        for (SeckillItem item : items) {
            itemsBySeckill.computeIfAbsent(item.getSeckillId(), k -> new ArrayList<>()).add(item);
            if (item.getProductId() != null) {
                productIds.add(item.getProductId());
                firstItemByProduct.putIfAbsent(item.getProductId(), item);
            }
        }
        if (productIds.isEmpty()) return R.ok(result);

        int size = Math.max(productIds.size(), 10);
        List<Product> products = productService.selectOnSaleList(new Page<>(1, size), new Product(),
                null, null, null, new ArrayList<>(productIds), null, null).getRecords();
        for (Product product : products) {
            Seckill seckill = seckillByProduct.get(product.getProductId());
            SeckillItem item = firstItemByProduct.get(product.getProductId());
            if (seckill == null || item == null) continue;
            List<SeckillItem> seckillItems = itemsBySeckill.getOrDefault(seckill.getSeckillId(), List.of());
            int sales = 0;
            int stock = 0;
            for (SeckillItem seckillItem : seckillItems) {
                sales += nvl(seckillItem.getSeckillSales());
                stock += nvl(seckillItem.getSeckillStock());
            }
            Map<String, Object> record = productPayload(product);
            // 原版 getProductList：秒杀价覆盖 product_price，原售价记为 org_product_price / market_price
            record.put("seckillPrice", formatAmount(item.getSeckillPrice()));
            record.put("orgProductPrice", formatAmount(product.getProductPrice()));
            record.put("productPrice", formatAmount(item.getSeckillPrice()));
            record.put("marketPrice", formatAmount(product.getProductPrice()));
            record.put("seckillLimitNum", seckill.getSeckillLimitNum());
            record.put("seckillSales", sales);
            record.put("seckillStock", stock);
            record.put("seckkillData", seckillPayload(seckill, seckillItems));
            records.add(record);
        }
        result.put("total", records.size());
        return R.ok(result);
    }

    /**
     * 今日推荐 /home/home/getRecommend
     * 对齐 Home::getRecommend + DecorateService::getDecorateModuleData / getPreviewDecorateModuleData：
     * 按 decorateId + moduleIndex 取模板模块（预览取 draft_data.moduleList），并格式化模块数据；
     * 商品模块按 page/size=10 加载 products.productList。
     */
    @GetMapping("/getRecommend")
    public R<Object> getRecommend(@RequestParam(required = false) Integer decorateId,
                                  @RequestParam(name = "decorate_id", required = false) Integer decorateIdSnake,
                                  @RequestParam(required = false) Long moduleIndex,
                                  @RequestParam(name = "module_index", required = false) Long moduleIndexSnake,
                                  @RequestParam(required = false, defaultValue = "1") Integer page,
                                  @RequestParam(required = false) Integer previewId,
                                  @RequestParam(name = "preview_id", required = false) Integer previewIdSnake) {
        int did = firstPositive(decorateId, decorateIdSnake);
        long midx = moduleIndex != null ? moduleIndex : (moduleIndexSnake == null ? 0L : moduleIndexSnake);
        int pid = firstPositive(previewId, previewIdSnake);
        int pageNum = page == null || page < 1 ? 1 : page;

        Decorate decorate = decorateStore.findDecorateById(did);
        if (decorate == null) return R.fail("模板不存在");

        Map<String, Object> root = asJsonMap(decorateStore.parse(
                pid > 0 ? decorate.getDraftData() : decorate.getData()));
        List<Map<String, Object>> moduleList = asJsonList(root.get("moduleList"));
        Map<String, Object> matched = null;
        for (Map<String, Object> item : moduleList) {
            Object idx = item.get("moduleIndex");
            if (idx != null && toLongValue(idx, -1L) == midx) {
                matched = item;
                break;
            }
        }
        if (matched == null) return R.ok(new ArrayList<>());

        String type = String.valueOf(matched.get("type"));
        Map<String, Object> module = asJsonMap(matched.get("module"));
        String normalizedType = "pc_cat_product_simple".equals(type) ? "product" : type;
        if ("product".equals(normalizedType)) {
            module = formatProductModule(module, pageNum, 10);
        } else if ("catNav".equals(normalizedType)) {
            Map<String, Object> formatted = new LinkedHashMap<>(module);
            formatted.put("navList", decorateStore.mobileCatNavList(true));
            module = formatted;
        }
        return R.ok(module);
    }

    /** 对齐 ProductService::formatData（装修商品模块） */
    private Map<String, Object> formatProductModule(Map<String, Object> module, int pageNum, int defaultSize) {
        Map<String, Object> result = new LinkedHashMap<>(module);
        Map<String, Object> products = asJsonMap(result.get("products"));
        int page = pageNum > 0 ? pageNum : 1;
        int size = defaultSize > 0 ? defaultSize : 10;
        int productNumber = toIntValue(products.get("productNumber"), 0);
        if (page == 1 && productNumber > 0 && size > productNumber) size = productNumber;
        int selectType = toIntValue(products.get("productSelectType"), 0);
        List<Product> productList = new ArrayList<>();

        if (selectType == 3) {
            if ((long) size * (page - 1) <= productNumber) {
                Product query = new Product();
                applyIntroType(query, strOf(products.get("productTag")));
                productList = productService.selectOnSaleList(new Page<>(page, Math.max(size, 1)), query,
                        null, null, null, null, null, "sort_order", "asc").getRecords();
            }
        } else if (selectType == 2) {
            if ((long) size * (page - 1) <= productNumber) {
                int categoryId = toIntValue(products.get("productCategoryId"), 0);
                List<Integer> categoryIds = categoryId > 0 ? categoryIdsWithChildren(categoryId) : null;
                productList = productService.selectOnSaleList(new Page<>(page, Math.max(size, 1)), new Product(),
                        null, categoryId > 0 ? categoryId : null, categoryIds, null, null, null, null).getRecords();
            }
        } else if (selectType == 1) {
            List<Integer> ids = parseIds(products.get("productIds"));
            if (!ids.isEmpty() && page == 1) {
                List<Product> records = productService.selectOnSaleList(
                        new Page<>(1, ids.size()), new Product(), null, null, null, null, ids, null, null).getRecords();
                Map<Integer, Integer> orderMap = new LinkedHashMap<>();
                for (int i = 0; i < ids.size(); i++) orderMap.putIfAbsent(ids.get(i), i);
                List<Product> sorted = new ArrayList<>(records);
                sorted.sort((a, b) -> Integer.compare(
                        orderMap.getOrDefault(a.getProductId(), Integer.MAX_VALUE),
                        orderMap.getOrDefault(b.getProductId(), Integer.MAX_VALUE)));
                productList = sorted;
            }
        }
        products.put("productList", productList);
        result.put("products", products);
        return result;
    }

    private List<Integer> categoryIdsWithChildren(Integer categoryId) {
        List<Category> rows = categoryService.list(new LambdaQueryWrapper<Category>()
                .eq(Category::getIsShow, 1));
        Map<Integer, List<Integer>> childrenByParent = new LinkedHashMap<>();
        for (Category row : rows) {
            int parentId = row.getParentId() == null ? 0 : row.getParentId();
            if (row.getCategoryId() != null && row.getCategoryId() != parentId) {
                childrenByParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(row.getCategoryId());
            }
        }
        java.util.Set<Integer> collected = new LinkedHashSet<>();
        collectCategoryIds(categoryId, childrenByParent, collected);
        if (collected.isEmpty()) collected.add(categoryId);
        return new ArrayList<>(collected);
    }

    private void collectCategoryIds(Integer categoryId, Map<Integer, List<Integer>> childrenByParent,
                                    java.util.Set<Integer> collected) {
        if (categoryId == null || !collected.add(categoryId)) return;
        for (Integer child : childrenByParent.getOrDefault(categoryId, List.of())) {
            collectCategoryIds(child, childrenByParent, collected);
        }
    }

    private void applyIntroType(Product query, String introType) {
        if (introType == null || introType.isEmpty()) return;
        String value = introType.trim();
        if ("new".equals(value) || "isNew".equals(value) || "is_new".equals(value)) query.setIsNew(1);
        else if ("hot".equals(value) || "isHot".equals(value) || "is_hot".equals(value)) query.setIsHot(1);
        else if ("best".equals(value) || "isBest".equals(value) || "is_best".equals(value)) query.setIsBest(1);
    }

    private static List<Integer> parseIds(Object raw) {
        List<Integer> result = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                int value = toIntValue(item, 0);
                if (value > 0) result.add(value);
            }
        } else if (raw != null) {
            for (String token : String.valueOf(raw).split(",")) {
                int value = toIntValue(token, 0);
                if (value > 0) result.add(value);
            }
        }
        return result;
    }

    private static Map<String, Object> asJsonMap(Object value) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (value instanceof Map<?, ?> map) {
            map.forEach((k, v) -> result.put(String.valueOf(k), v));
        }
        return result;
    }

    private static List<Map<String, Object>> asJsonList(Object value) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?>) result.add(asJsonMap(item));
            }
        }
        return result;
    }

    private static long toLongValue(Object value, long defaultValue) {
        if (value == null) return defaultValue;
        if (value instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private static int toIntValue(Object value, int defaultValue) {
        if (value == null) return defaultValue;
        if (value instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private static String strOf(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    /** 个人中心装修 /home/home/memberDecorate */
    @GetMapping("/memberDecorate")
    public R<Object> memberDecorate(@RequestParam(required = false) String decorateSn,
                                    @RequestParam(name = "decorate_sn", required = false) String decorateSnSnake) {
        String sn = (decorateSn != null && !decorateSn.isEmpty()) ? decorateSn
                : (decorateSnSnake != null && !decorateSnSnake.isEmpty()) ? decorateSnSnake : "memberDecorate";
        DecorateDiscrete row = decorateStore.findDiscrete(sn);
        if (row == null) return R.ok();
        return R.ok(decorateStore.discreteRow(row));
    }

    /** 优惠券出参：对齐 Coupon model 的 json 字段与 Time::format 时间串 */
    private Map<String, Object> couponPayload(Coupon coupon) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("couponId", coupon.getCouponId());
        item.put("couponName", coupon.getCouponName());
        item.put("couponMoney", formatAmount(coupon.getCouponMoney()));
        item.put("couponDiscount", formatAmount(coupon.getCouponDiscount()));
        item.put("couponDesc", coupon.getCouponDesc());
        item.put("couponType", coupon.getCouponType());
        item.put("sendRange", coupon.getSendRange());
        item.put("sendRangeData", parseArray(coupon.getSendRangeData()));
        item.put("minOrderAmount", coupon.getMinOrderAmount());
        item.put("sendStartDate", formatTime(coupon.getSendStartDate()));
        item.put("sendEndDate", formatTime(coupon.getSendEndDate()));
        item.put("sendType", coupon.getSendType());
        item.put("useDay", coupon.getUseDay());
        item.put("useStartDate", formatTime(coupon.getUseStartDate()));
        item.put("useEndDate", formatTime(coupon.getUseEndDate()));
        item.put("isShow", coupon.getIsShow());
        item.put("isGlobal", coupon.getIsGlobal());
        item.put("isNewUser", coupon.getIsNewUser());
        item.put("enabledClickGet", coupon.getEnabledClickGet());
        item.put("limitUserRank", parseArray(coupon.getLimitUserRank()));
        item.put("shopId", coupon.getShopId());
        item.put("isDelete", coupon.getIsDelete());
        item.put("limitNum", coupon.getLimitNum());
        item.put("delayDay", coupon.getDelayDay());
        item.put("sendNum", coupon.getSendNum());
        item.put("maxOrderAmount", coupon.getMaxOrderAmount());
        item.put("couponUnit", coupon.getCouponUnit());
        item.put("reduceType", coupon.getReduceType());
        item.put("addTime", formatTime(coupon.getAddTime()));
        // 未登录会员的领取状态（原版 append is_receive / receive_num）
        item.put("isReceive", 0);
        item.put("receiveNum", 0);
        return item;
    }

    private Map<String, Object> productPayload(Product product) {
        Map<String, Object> map = objectMapper.convertValue(product, new TypeReference<LinkedHashMap<String, Object>>() {
        });
        map.remove("params");
        map.put("productPrice", formatAmount(product.getProductPrice()));
        map.put("marketPrice", formatAmount(product.getMarketPrice()));
        return map;
    }

    private Map<String, Object> seckillPayload(Seckill seckill, List<SeckillItem> items) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("seckillId", seckill.getSeckillId());
        map.put("seckillName", seckill.getSeckillName());
        map.put("seckillStartTime", formatTime(seckill.getSeckillStartTime()));
        map.put("seckillEndTime", formatTime(seckill.getSeckillEndTime()));
        map.put("seckillLimitNum", seckill.getSeckillLimitNum());
        map.put("productId", seckill.getProductId());
        map.put("shopId", seckill.getShopId());
        List<Map<String, Object>> itemList = new ArrayList<>(items.size());
        for (SeckillItem item : items) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("recId", item.getRecId());
            row.put("seckillId", item.getSeckillId());
            row.put("productId", item.getProductId());
            row.put("skuId", item.getSkuId());
            row.put("seckillPrice", formatAmount(item.getSeckillPrice()));
            row.put("seckillStock", item.getSeckillStock());
            row.put("seckillSales", item.getSeckillSales());
            row.put("seckillStartTime", formatTime(item.getSeckillStartTime()));
            row.put("seckillEndTime", formatTime(item.getSeckillEndTime()));
            itemList.add(row);
        }
        map.put("seckillItem", itemList);
        return map;
    }

    private List<Object> parseArray(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            return objectMapper.readValue(raw, new TypeReference<List<Object>>() {
            });
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    /** Time::format：<=0 返回空串，否则 yyyy-MM-dd HH:mm:ss（Asia/Shanghai） */
    private static String formatTime(Integer timestamp) {
        if (timestamp == null || timestamp <= 0) return "";
        return Instant.ofEpochSecond(timestamp).atZone(ZONE).format(TIME_FMT);
    }

    /** Util::formatAmount：整数不带小数，小数按实际位数输出 */
    private static String formatAmount(BigDecimal value) {
        if (value == null) return "0";
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() <= 0) return stripped.toBigInteger().toString();
        return stripped.toPlainString();
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }

    private static int nvl(Integer value) {
        return value == null ? 0 : value;
    }

    private static int parseInt(String value, int defaultValue) {
        if (value == null || value.trim().isEmpty()) return defaultValue;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private static int firstPositive(Integer first, Integer second) {
        if (first != null && first > 0) return first;
        if (second != null && second > 0) return second;
        return 0;
    }
}
