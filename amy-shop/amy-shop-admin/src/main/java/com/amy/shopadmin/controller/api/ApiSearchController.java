package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableSupport;
import com.amy.shopadmin.domain.entity.Brand;
import com.amy.shopadmin.domain.entity.Category;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.domain.entity.ProductSku;
import com.amy.shopadmin.mapper.ProductSkuMapper;
import com.amy.shopadmin.service.IBrandService;
import com.amy.shopadmin.service.ICategoryService;
import com.amy.shopadmin.service.IProductService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 前台搜索（uniapp）：对齐 /search/search/*、/search/searchGuess/*
 *
 * <p>原版 Search::getProduct 返回 records/total，且分类条件会展开子分类；
 * getFilter 返回 filter（category/brand/shop_category/max_price）与 filter_selected。
 * 小程序 useList 以 dataKey="records" 读取列表，因此这里必须返回 records 而非若依 TableDataInfo 的 rows。</p>
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/search")
public class ApiSearchController {

    private final IProductService productService;
    private final ICategoryService categoryService;
    private final IBrandService brandService;
    private final ProductSkuMapper productSkuMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 搜索商品 /search/search/getProduct */
    @GetMapping("/search/getProduct")
    public R<Map<String, Object>> getProduct(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false, defaultValue = "0") Integer cat,
                                             @RequestParam(required = false) String brand,
                                             @RequestParam(required = false, defaultValue = "0") Integer min,
                                             @RequestParam(required = false, defaultValue = "0") Integer max,
                                             @RequestParam(required = false) String sort,
                                             @RequestParam(required = false) String order,
                                             @RequestParam(required = false) String intro,
                                             @RequestParam(required = false) Integer page,
                                             @RequestParam(required = false) Integer size) {
        PageDomain pd = TableSupport.buildPageRequest();
        int pageNum = page != null && page > 0 ? page : pd.getPageNum();
        int pageSize = size != null && size > 0 ? Math.min(size, 100) : pd.getPageSize();
        Page<Product> result = new Page<>(pageNum, pageSize);

        Product query = new Product();
        applyIntroType(query, intro);
        Integer categoryId = cat != null && cat > 0 ? cat : null;
        List<Integer> categoryIds = categoryId != null ? categoryIdsWithChildren(categoryId) : null;
        Integer brandId = firstBrandId(brand);
        productService.selectOnSaleList(result, query, keyword, categoryId, categoryIds, brandId,
                null, mapSort(sort), "asc".equalsIgnoreCase(order) ? "asc" : "desc");

        // 对齐 PHP ProductSearchService::getProductList：搜索商品附带 product_sku 与首个 SKU 的
        // price/is_seckill/seckill_end_time（与 /product/product/list 同口径），否则前端卡片取不到 price 会显示 0.00
        List<Product> records = result.getRecords();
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
        return R.ok(data);
    }

    /** 搜索联想词 /search/searchGuess/index */
    @GetMapping("/searchGuess/index")
    public R<List<String>> index(@RequestParam(required = false) String keyword) {
        return R.ok(productService.searchNames(keyword, 10));
    }

    /** 筛选列表 /search/search/getFilter：对齐 ProductSearchService::getFilterLists */
    @GetMapping("/search/getFilter")
    public R<Map<String, Object>> getFilter(@RequestParam(required = false, defaultValue = "0") Integer cat,
                                            @RequestParam(required = false) String brand,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String intro) {
        List<Category> categories = categoryService.list(new LambdaQueryWrapper<Category>()
                .eq(Category::getIsShow, 1)
                .orderByAsc(Category::getSortOrder)
                .orderByAsc(Category::getCategoryId));
        int parentId = cat != null && cat > 0 ? cat : 0;
        List<Category> filterCategories = categories.stream()
                .filter(c -> parentId == (c.getParentId() == null ? 0 : c.getParentId()))
                .collect(Collectors.toList());

        List<Brand> brands = brandService.list(new LambdaQueryWrapper<Brand>()
                .eq(Brand::getIsShow, 1)
                .eq(Brand::getStatus, 1)
                .orderByAsc(Brand::getSortOrder)
                .orderByAsc(Brand::getBrandId));

        Map<String, Object> filter = new LinkedHashMap<>();
        filter.put("category", filterCategories);
        filter.put("brand", brands);
        filter.put("shopCategory", Collections.emptyList());
        filter.put("maxPrice", 0);

        Map<String, Object> selected = new LinkedHashMap<>();
        selected.put("category", categoryName(categories, cat));
        selected.put("brand", brandNames(brands, brand));
        selected.put("keyword", keyword == null ? "" : keyword);
        selected.put("intro", intro == null ? "" : intro);
        selected.put("shopCategory", "");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("filter", filter);
        data.put("filterSelected", selected);
        data.put("total", 0);
        return R.ok(data);
    }

    /** 分类条件展开为自身 + 所有可见子分类，与 ApiProductController / 原版 catAllChildIds 一致 */
    private List<Integer> categoryIdsWithChildren(Integer categoryId) {
        List<Category> rows = categoryService.list(new LambdaQueryWrapper<Category>()
                .eq(Category::getIsShow, 1));
        Map<Integer, List<Integer>> childrenByParent = new LinkedHashMap<>();
        for (Category row : rows) {
            int parentId = row.getParentId() == null ? 0 : row.getParentId();
            childrenByParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(row.getCategoryId());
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

    private String categoryName(List<Category> categories, Integer cat) {
        if (cat == null || cat <= 0) return "";
        return categories.stream()
                .filter(c -> cat.equals(c.getCategoryId()))
                .map(Category::getCategoryName)
                .findFirst().orElse("");
    }

    private String brandNames(List<Brand> brands, String brandIds) {
        if (brandIds == null || brandIds.isBlank()) return "";
        Set<Integer> ids = new LinkedHashSet<>();
        for (String s : brandIds.split(",")) {
            try {
                int v = Integer.parseInt(s.trim());
                if (v > 0) ids.add(v);
            } catch (NumberFormatException ignored) {
                // 忽略非数字品牌参数
            }
        }
        return brands.stream()
                .filter(b -> ids.contains(b.getBrandId()))
                .map(Brand::getBrandName)
                .collect(Collectors.joining(","));
    }

    private Integer firstBrandId(String brand) {
        if (brand == null || brand.isBlank()) return null;
        for (String s : brand.split(",")) {
            try {
                int v = Integer.parseInt(s.trim());
                if (v > 0) return v;
            } catch (NumberFormatException ignored) {
                // 继续尝试下一个
            }
        }
        return null;
    }

    /** 商品类型：new/hot/best 或 is_new/is_hot/is_best → is_best/is_new/is_hot = 1 */
    private void applyIntroType(Product query, String introType) {
        if (introType == null || introType.isBlank()) return;
        String value = introType.trim();
        if ("new".equals(value) || "isNew".equals(value) || "is_new".equals(value)) query.setIsNew(1);
        else if ("hot".equals(value) || "isHot".equals(value) || "is_hot".equals(value)) query.setIsHot(1);
        else if ("best".equals(value) || "isBest".equals(value) || "is_best".equals(value)) query.setIsBest(1);
    }

    /** 把前端 sort 参数映射为数据库列，防SQL注入 */
    private String mapSort(String sort) {
        if (sort == null || sort.isEmpty()) return "product_id";
        return switch (sort) {
            case "price" -> "product_price";
            case "sales", "sale" -> "virtual_sales";
            case "click" -> "click_count";
            case "new" -> "add_time";
            default -> "product_id";
        };
    }
}
