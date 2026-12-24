package com.amy.shopadmin.common;

import com.amy.shopadmin.domain.entity.Brand;
import com.amy.shopadmin.domain.entity.Category;
import com.amy.shopadmin.domain.entity.Decorate;
import com.amy.shopadmin.domain.entity.DecorateDiscrete;
import com.amy.shopadmin.domain.entity.MobileCatNav;
import com.amy.shopadmin.domain.entity.UserRankConfig;
import com.amy.shopadmin.mapper.BrandMapper;
import com.amy.shopadmin.mapper.CategoryMapper;
import com.amy.shopadmin.mapper.DecorateDiscreteMapper;
import com.amy.shopadmin.mapper.DecorateMapper;
import com.amy.shopadmin.mapper.MobileCatNavMapper;
import com.amy.shopadmin.mapper.UserRankConfigMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 会员端首页装修 / 分类导航 / 散模块读取，对齐 Tigshop：
 * service/admin/decorate/DecorateService.php（getAppHomeDecorate、getDecorate、
 * getAppPreviewDecorate、getDecorateModule、formatModule）、
 * service/admin/decorate/CategoryNavService（MobileCatNavService::getFilterResult）、
 * service/admin/decorate/DecorateDiscreteService.php（getDetail）、
 * model/decorate/Decorate.php（data/draft_data JSON 驼峰化）。
 *
 * <p>DB 中 decorate.data 为 camelCase JSON；mobile_cat_nav 的 child_cat_ids / brand_ids
 * 在初始数据里既有 JSON 数组也有逗号串，这里统一兼容解析。</p>
 */
@Component
@RequiredArgsConstructor
public class ShopDecorateStore {

    /** 原版 Decorate::TYPE_H5 / TYPE_PC */
    public static final int TYPE_H5 = 1;
    public static final int TYPE_PC = 2;

    private final DecorateMapper decorateMapper;
    private final DecorateDiscreteMapper decorateDiscreteMapper;
    private final MobileCatNavMapper mobileCatNavMapper;
    private final CategoryMapper categoryMapper;
    private final BrandMapper brandMapper;
    private final UserRankConfigMapper userRankConfigMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** getAppHomeDecorate：decorate_type=1、shop_id=0、is_home=1、status=1、locale_id=0 */
    public Decorate getHomeDecorate() {
        return decorateMapper.selectOne(new LambdaQueryWrapper<Decorate>()
                .eq(Decorate::getDecorateType, TYPE_H5)
                .eq(Decorate::getShopId, 0)
                .eq(Decorate::getIsHome, 1)
                .eq(Decorate::getStatus, 1)
                .eq(Decorate::getLocaleId, 0)
                .orderByAsc(Decorate::getDecorateId)
                .last("limit 1"));
    }

    /** getDecorate / getAppPreviewDecorate：按类型 + decorate_id 查 */
    public Decorate getDecorate(int type, int decorateId) {
        return decorateMapper.selectOne(new LambdaQueryWrapper<Decorate>()
                .eq(Decorate::getDecorateType, type)
                .eq(Decorate::getDecorateId, decorateId)
                .last("limit 1"));
    }

    /**
     * 组装 /home/home/index 的 data（decorateId / moduleList / pageModule）。
     *
     * @param preview       预览模式取 draft_data 的 moduleList（pageModule 仍取 data，与原版 getPreviewDecorate 一致）
     * @param filterHidden  首页正式接口按原版 getDecorateModule 过滤 isShow=false 的模块；预览/指定模板不过滤
     */
    public Map<String, Object> indexPayload(Decorate decorate, boolean preview, boolean filterHidden) {
        Map<String, Object> data = asMap(parse(decorate.getData()));
        Map<String, Object> draftData = asMap(parse(decorate.getDraftData()));
        List<Map<String, Object>> sourceModules = listOfMaps(
                (preview ? draftData : data).get("moduleList"));
        Map<String, Object> pageModule = asMap(data.get("pageModule"));

        List<Map<String, Object>> modules = new ArrayList<>();
        for (Map<String, Object> item : sourceModules) {
            if (item == null) continue;
            if (filterHidden && isHidden(item.get("isShow"))) continue;
            Map<String, Object> copy = new LinkedHashMap<>(item);
            if ("catNav".equals(String.valueOf(copy.get("type")))) {
                Map<String, Object> module = asMap(copy.get("module"));
                // 原版 CatNavService::formatData 注入 nav_list（响应驼峰化后为 navList）
                module.put("navList", mobileCatNavList(true));
                copy.put("module", module);
            }
            modules.add(copy);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("decorateId", decorate.getDecorateId());
        result.put("moduleList", modules);
        result.put("pageModule", pageModule);
        return result;
    }

    /** MobileCatNavService::getFilterResult：is_show=1 的分类导航 + 分类名 / 子分类 / 品牌 */
    public List<Map<String, Object>> mobileCatNavList(boolean onlyShow) {
        List<MobileCatNav> rows = mobileCatNavMapper.selectList(new LambdaQueryWrapper<MobileCatNav>()
                .eq(onlyShow, MobileCatNav::getIsShow, 1)
                .orderByAsc(MobileCatNav::getMobileCatNavId));
        if (rows.isEmpty()) return new ArrayList<>();

        Set<Integer> categoryIds = new LinkedHashSet<>();
        Set<Integer> brandIds = new LinkedHashSet<>();
        for (MobileCatNav row : rows) {
            if (row.getCategoryId() != null && row.getCategoryId() > 0) categoryIds.add(row.getCategoryId());
            categoryIds.addAll(parseIntList(row.getChildCatIds()));
            brandIds.addAll(parseIntList(row.getBrandIds()));
        }
        Map<Integer, Category> categoryMap = loadCategories(categoryIds);
        Map<Integer, Brand> brandMap = loadBrands(brandIds);

        List<Map<String, Object>> result = new ArrayList<>(rows.size());
        for (MobileCatNav row : rows) {
            List<Integer> childCatIds = parseIntList(row.getChildCatIds());
            List<Integer> rowBrandIds = parseIntList(row.getBrandIds());

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("mobileCatNavId", row.getMobileCatNavId());
            item.put("categoryId", row.getCategoryId());
            item.put("catColor", row.getCatColor());
            item.put("childCatIds", childCatIds);
            item.put("brandIds", rowBrandIds);
            item.put("isShow", row.getIsShow());
            item.put("imgUrl", parseImgList(row.getImgUrl()));
            item.put("sortOrder", row.getSortOrder());
            item.put("catNameAlias", row.getCatNameAlias());

            Category category = categoryMap.get(row.getCategoryId());
            item.put("categoryName", category == null ? null : category.getCategoryName());

            // 对齐原版 whereIn('category_id', ids)->field(...)->select()：按主键升序且去重
            List<Map<String, Object>> childCatInfo = new ArrayList<>();
            for (Integer childId : new TreeSet<>(childCatIds)) {
                Category child = categoryMap.get(childId);
                if (child == null) continue;
                Map<String, Object> childItem = new LinkedHashMap<>();
                childItem.put("categoryId", child.getCategoryId());
                childItem.put("categoryName", child.getCategoryName());
                childItem.put("categoryPic", child.getCategoryPic());
                childCatInfo.add(childItem);
            }
            item.put("childCatInfo", childCatInfo);

            List<Map<String, Object>> brandInfo = new ArrayList<>();
            for (Integer brandId : new TreeSet<>(rowBrandIds)) {
                Brand brand = brandMap.get(brandId);
                if (brand == null) continue;
                Map<String, Object> brandItem = new LinkedHashMap<>();
                brandItem.put("brandId", brand.getBrandId());
                brandItem.put("brandName", brand.getBrandName());
                brandItem.put("brandLogo", brand.getBrandLogo());
                brandInfo.add(brandItem);
            }
            item.put("brandInfo", brandInfo);
            result.add(item);
        }
        return result;
    }

    /** 原版 DecorateService::getDecorateModuleData / getPreviewDecorateModuleData 通过 model->find(decorate_id) 取模板 */
    public Decorate findDecorateById(Integer decorateId) {
        return decorateId == null || decorateId <= 0 ? null : decorateMapper.selectById(decorateId);
    }

    /** DecorateDiscreteService::getDetail(decorate_sn, shop_id=0) */
    public DecorateDiscrete findDiscrete(String decorateSn) {
        return decorateDiscreteMapper.selectOne(new LambdaQueryWrapper<DecorateDiscrete>()
                .eq(DecorateDiscrete::getDecorateSn, decorateSn)
                .eq(DecorateDiscrete::getShopId, 0)
                .last("limit 1"));
    }

    /** 原版 DecorateDiscrete model 输出：data 解析为对象后随行返回（mobileNav 等） */
    public Map<String, Object> discreteRow(DecorateDiscrete row) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", row.getId());
        result.put("decorateSn", row.getDecorateSn());
        result.put("decorateName", row.getDecorateName());
        result.put("data", parse(row.getData()));
        result.put("shopId", row.getShopId());
        return result;
    }

    /** 散模块 data 对象（开屏广告 getOpenAdvertising 等）；不存在返回 null */
    public Object discreteData(String decorateSn) {
        DecorateDiscrete row = findDiscrete(decorateSn);
        if (row == null) return null;
        return parse(row.getData());
    }

    /** UserRankService::getGrowConfig：user_rank_config code='grow_config' 的 data */
    public Map<String, Object> growConfig() {
        UserRankConfig config = userRankConfigMapper.selectOne(new LambdaQueryWrapper<UserRankConfig>()
                .eq(UserRankConfig::getCode, "grow_config")
                .last("limit 1"));
        if (config == null || config.getData() == null || config.getData().isEmpty()) {
            return new LinkedHashMap<>();
        }
        return asMap(parse(config.getData()));
    }

    /** DecorateService::getPcIndexDecoratePageConfig($id)：预览取 draft_data.pageModule，否则取 PC 首页发布版 data.pageModule */
    public Map<String, Object> pcIndexPageModule(Integer previewId) {
        if (previewId != null && previewId > 0) {
            Decorate preview = decorateMapper.selectById(previewId);
            if (preview == null) return new LinkedHashMap<>();
            Map<String, Object> draft = asMap(parse(preview.getDraftData()));
            return asMap(draft.get("pageModule"));
        }
        Decorate decorate = decorateMapper.selectOne(new LambdaQueryWrapper<Decorate>()
                .eq(Decorate::getDecorateType, TYPE_PC)
                .eq(Decorate::getShopId, 0)
                .eq(Decorate::getIsHome, 1)
                .eq(Decorate::getStatus, 1)
                .orderByAsc(Decorate::getDecorateId)
                .last("limit 1"));
        if (decorate == null) return new LinkedHashMap<>();
        Map<String, Object> data = asMap(parse(decorate.getData()));
        return asMap(data.get("pageModule"));
    }

    /** DecorateService::getDefaultDecoratePageHeaderStyle：PC 首页发布版 pageModule.headerStyle，缺省 1 */
    public int defaultPcHeaderStyle() {
        Object headerStyle = pcIndexPageModule(null).get("headerStyle");
        Integer value = toInt(headerStyle);
        return value == null ? 1 : value;
    }

    public Object parse(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((k, v) -> result.put(String.valueOf(k), v));
            return result;
        }
        return new LinkedHashMap<>();
    }

    private List<Map<String, Object>> listOfMaps(Object value) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) result.add(asMap(map));
            }
        }
        return result;
    }

    private boolean isHidden(Object isShow) {
        if (isShow == null) return false;
        if (isShow instanceof Boolean b) return !b;
        if (isShow instanceof Number n) return n.intValue() == 0;
        String text = String.valueOf(isShow).trim();
        return "false".equalsIgnoreCase(text) || "0".equals(text);
    }

    private Map<Integer, Category> loadCategories(Collection<Integer> ids) {
        Map<Integer, Category> map = new LinkedHashMap<>();
        if (ids == null || ids.isEmpty()) return map;
        List<Category> rows = categoryMapper.selectBatchIds(ids);
        for (Category row : rows) map.put(row.getCategoryId(), row);
        return map;
    }

    private Map<Integer, Brand> loadBrands(Collection<Integer> ids) {
        Map<Integer, Brand> map = new LinkedHashMap<>();
        if (ids == null || ids.isEmpty()) return map;
        List<Brand> rows = brandMapper.selectBatchIds(ids);
        for (Brand row : rows) map.put(row.getBrandId(), row);
        return map;
    }

    /** child_cat_ids / brand_ids：兼容 JSON 数组与逗号分隔串 */
    private List<Integer> parseIntList(String raw) {
        List<Integer> result = new ArrayList<>();
        if (raw == null) return result;
        String text = raw.trim();
        if (text.isEmpty() || "null".equals(text)) return result;
        if (text.startsWith("[")) {
            Object parsed = parse(text);
            if (parsed instanceof List<?> list) {
                for (Object item : list) {
                    Integer value = toInt(item);
                    if (value != null && value > 0) result.add(value);
                }
                return result;
            }
        }
        for (String part : text.replace("[", "").replace("]", "").split(",")) {
            String token = part.trim().replace("\"", "");
            if (token.isEmpty()) continue;
            try {
                int value = Integer.parseInt(token);
                if (value > 0) result.add(value);
            } catch (NumberFormatException ignored) {
                // 忽略非法项
            }
        }
        return result;
    }

    /** img_url：JSON 数组按对象输出；历史单图路径补成 [{picUrl,picThumb}]，空值返回空数组 */
    private List<Map<String, Object>> parseImgList(String raw) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (raw == null) return result;
        String text = raw.trim();
        if (text.isEmpty() || "null".equals(text)) return result;
        if (text.startsWith("[")) {
            Object parsed = parse(text);
            if (parsed instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> map) result.add(asMap(map));
                }
            }
            return result;
        }
        Map<String, Object> single = new LinkedHashMap<>();
        single.put("picUrl", text);
        single.put("picThumb", text);
        result.add(single);
        return result;
    }

    private Integer toInt(Object value) {
        if (value == null) return null;
        if (value instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
