package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.core.web.page.TableSupport;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.Category;
import com.amy.shopadmin.domain.entity.MobileCatNav;
import com.amy.shopadmin.mapper.CategoryMapper;
import com.amy.shopadmin.mapper.MobileCatNavMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 后台「装修 → 移动端装修 → 分类导航」首页分类栏，对齐 Tigshop：
 * adminapi/route/decorate.php 的 decorate/mobileCatNav 组、
 * adminapi/controller/decorate/MobileCatNav.php、service/admin/decorate/MobileCatNavService.php。
 *
 * <p>DB mobile_cat_nav 的 child_cat_ids / brand_ids / img_url 兼容 JSON 数组与历史逗号串，
 * 输出统一转成数组给后台表单；保存时写成 JSON 数组，与模型 $json 字段语义一致。</p>
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/decorate/mobileCatNav")
public class AdminMobileCatNavController extends BaseController {

    private static final ObjectMapper JSON = new ObjectMapper();

    /** 原版 MobileCatNav::list 支持的排序字段（另兼容前端驼峰 dataIndex，防 SQL 注入） */
    private static final Map<String, String> SORT_COLUMNS = Map.ofEntries(
            Map.entry("mobile_cat_nav_id", "mobile_cat_nav_id"),
            Map.entry("mobileCatNavId", "mobile_cat_nav_id"),
            Map.entry("category_id", "category_id"),
            Map.entry("categoryId", "category_id"),
            Map.entry("is_show", "is_show"),
            Map.entry("isShow", "is_show"),
            Map.entry("sort_order", "sort_order"),
            Map.entry("sortOrder", "sort_order"));

    /** updateField 白名单：兼容原版下划线字段名与前端驼峰写法 */
    private static final Map<String, String> FIELD_COLUMNS = Map.of(
            "sort_order", "sort_order", "sortOrder", "sort_order",
            "is_show", "is_show", "isShow", "is_show");

    private final MobileCatNavMapper mobileCatNavMapper;
    private final CategoryMapper categoryMapper;

    /** 原版 list：keyword 按 cat_name_alias 模糊，is_show 过滤，分页 + 排序，附分类名称 */
    @RequiresPermissions("shop:mobileCatNav:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(name = "is_show", required = false, defaultValue = "-1") Integer isShow,
                                 @RequestParam(required = false, defaultValue = "1") Integer page,
                                 @RequestParam(required = false, defaultValue = "15") Integer size,
                                 @RequestParam(name = "sort_field", required = false, defaultValue = "mobile_cat_nav_id") String sortField,
                                 @RequestParam(name = "sort_order", required = false, defaultValue = "desc") String sortOrder) {
        QueryWrapper<MobileCatNav> q = new QueryWrapper<>();
        if (StringUtils.hasText(keyword)) q.like("cat_name_alias", keyword.trim());
        if (isShow != null && isShow > -1) q.eq("is_show", isShow);
        String column = SORT_COLUMNS.getOrDefault(sortField, "mobile_cat_nav_id");
        q.orderBy(true, "asc".equalsIgnoreCase(sortOrder), column);

        Page<MobileCatNav> rp = mobileCatNavMapper.selectPage(new Page<>(page, size), q);
        Map<Integer, Category> categories = loadCategories(rp.getRecords());
        List<Map<String, Object>> rows = new ArrayList<>(rp.getRecords().size());
        for (MobileCatNav row : rp.getRecords()) {
            rows.add(toMap(row, categories));
        }
        return R.ok(new TableDataInfo(rows, rp.getTotal()));
    }

    /** 原版 detail：按 mobile_cat_nav_id 查单条，不存在报「首页分类栏不存在」 */
    @RequiresPermissions("shop:mobileCatNav:query")
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestParam Integer id) {
        MobileCatNav row = mobileCatNavMapper.selectById(id);
        if (row == null) return R.fail("首页分类栏不存在");
        return R.ok(toMap(row, loadCategories(List.of(row))));
    }

    /** 原版 create：requestData 的字段白名单，新增首页分类栏 */
    @RequiresPermissions("shop:mobileCatNav:add")
    @Log(title = "首页分类栏-create", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody Map<String, Object> body) {
        Integer categoryId = toInt(getAny(body, "categoryId", "category_id"));
        if (categoryId == null || categoryId <= 0) return R.fail("请选择分类");
        MobileCatNav entity = new MobileCatNav();
        applyBody(entity, body);
        if (entity.getIsShow() == null) entity.setIsShow(1);
        if (entity.getSortOrder() == null) entity.setSortOrder(50);
        if (mobileCatNavMapper.insert(entity) < 1) return R.fail("首页分类栏更新失败");
        return R.ok(true);
    }

    /** 原版 update：按 id 更新 requestData 白名单字段 */
    @RequiresPermissions("shop:mobileCatNav:edit")
    @Log(title = "首页分类栏-update", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody Map<String, Object> body) {
        Integer id = toInt(getAny(body, "id", "mobileCatNavId", "mobile_cat_nav_id"));
        if (id == null || id <= 0) return R.fail("#id错误");
        MobileCatNav exists = mobileCatNavMapper.selectById(id);
        if (exists == null) return R.fail("首页分类栏不存在");
        if (!body.containsKey("categoryId") && !body.containsKey("category_id") && exists.getCategoryId() == null) {
            return R.fail("请选择分类");
        }
        MobileCatNav entity = new MobileCatNav();
        entity.setMobileCatNavId(id);
        applyBody(entity, body);
        if (entity.getIsShow() == null) entity.setIsShow(1);
        if (entity.getSortOrder() == null) entity.setSortOrder(50);
        if (mobileCatNavMapper.updateById(entity) < 1) return R.fail("首页分类栏更新失败");
        return R.ok(true);
    }

    /** 原版 updateField：仅允许 sort_order / is_show */
    @RequiresPermissions("shop:mobileCatNav:edit")
    @Log(title = "首页分类栏-updateField", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field,
                                  @RequestParam String val) {
        String column = FIELD_COLUMNS.get(field);
        if (column == null) return R.fail("#field 错误");
        MobileCatNav exists = mobileCatNavMapper.selectById(id);
        if (exists == null) return R.fail("首页分类栏不存在");
        MobileCatNav entity = new MobileCatNav();
        entity.setMobileCatNavId(id);
        if ("is_show".equals(column)) {
            Integer isShow = parseBoolInt(val);
            if (isShow == null) return R.fail("#val 错误");
            entity.setIsShow(isShow);
        } else {
            Integer sortOrder = toInt(val);
            if (sortOrder == null) return R.fail("#val 错误");
            entity.setSortOrder(sortOrder);
        }
        mobileCatNavMapper.updateById(entity);
        return R.ok(true);
    }

    /** 原版 del */
    @RequiresPermissions("shop:mobileCatNav:remove")
    @Log(title = "首页分类栏-del", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        if (id == null || id <= 0) return R.fail("#id错误");
        mobileCatNavMapper.deleteById(id);
        return R.ok(true);
    }

    /** 原版 batch：仅支持 type=del */
    @RequiresPermissions("shop:mobileCatNav:remove")
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "首页分类栏-batch", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids, @RequestParam(defaultValue = "del") String type) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        if (!"del".equals(type)) return R.fail("#type 错误");
        mobileCatNavMapper.deleteBatchIds(ids);
        return R.ok(true);
    }

    /** requestData 字段白名单写入：列表字段统一转 JSON 数组串 */
    private void applyBody(MobileCatNav entity, Map<String, Object> body) {
        Object categoryId = getAny(body, "categoryId", "category_id");
        if (categoryId != null) entity.setCategoryId(toInt(categoryId));
        Object catColor = getAny(body, "catColor", "cat_color");
        if (catColor != null) entity.setCatColor(String.valueOf(catColor));
        Object catNameAlias = getAny(body, "catNameAlias", "cat_name_alias");
        if (catNameAlias != null) entity.setCatNameAlias(String.valueOf(catNameAlias));
        Object isShow = getAny(body, "isShow", "is_show");
        if (isShow != null) entity.setIsShow(toInt(isShow));
        Object sortOrder = getAny(body, "sortOrder", "sort_order");
        if (sortOrder != null) entity.setSortOrder(toInt(sortOrder));
        Object childCatIds = getAny(body, "childCatIds", "child_cat_ids");
        if (childCatIds != null) entity.setChildCatIds(toJsonText(parseIntList(childCatIds)));
        Object brandIds = getAny(body, "brandIds", "brand_ids");
        if (brandIds != null) entity.setBrandIds(toJsonText(parseIntList(brandIds)));
        Object imgUrl = getAny(body, "imgUrl", "img_url");
        if (imgUrl != null) entity.setImgUrl(toJsonText(imgUrl instanceof List<?> list ? list : List.of()));
    }

    private String toJsonText(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception ignored) {
            return "[]";
        }
    }

    private Map<String, Object> toMap(MobileCatNav row, Map<Integer, Category> categories) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("mobileCatNavId", row.getMobileCatNavId());
        item.put("categoryId", row.getCategoryId());
        item.put("catColor", row.getCatColor());
        item.put("imgUrl", parseImgList(row.getImgUrl()));
        item.put("childCatIds", parseIntList(row.getChildCatIds()));
        item.put("brandIds", parseIntList(row.getBrandIds()));
        item.put("isShow", row.getIsShow());
        item.put("sortOrder", row.getSortOrder());
        item.put("catNameAlias", row.getCatNameAlias());
        Category category = row.getCategoryId() == null ? null : categories.get(row.getCategoryId());
        item.put("categoryName", category == null ? null : category.getCategoryName());
        return item;
    }

    private Map<Integer, Category> loadCategories(List<MobileCatNav> rows) {
        Set<Integer> ids = new LinkedHashSet<>();
        for (MobileCatNav row : rows) {
            if (row.getCategoryId() != null && row.getCategoryId() > 0) ids.add(row.getCategoryId());
        }
        Map<Integer, Category> map = new LinkedHashMap<>();
        if (ids.isEmpty()) return map;
        for (Category category : categoryMapper.selectBatchIds(ids)) {
            map.put(category.getCategoryId(), category);
        }
        return map;
    }

    private Object getAny(Map<String, Object> body, String... keys) {
        if (body == null) return null;
        for (String key : keys) {
            if (body.containsKey(key)) return body.get(key);
        }
        return null;
    }

    private List<Integer> parseIntList(Object raw) {
        List<Integer> result = new ArrayList<>();
        if (raw == null) return result;
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                Integer value = toInt(item);
                if (value != null && value > 0) result.add(value);
            }
            return result;
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty() || "null".equals(text)) return result;
        if (text.startsWith("[")) {
            try {
                return parseIntList(JSON.readValue(text, List.class));
            } catch (Exception ignored) {
                // 非 JSON 时退回逗号串解析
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

    /** img_url：JSON 数组原样输出；历史单图路径补成 [{picUrl,picThumb}] 供表单/前台使用 */
    private List<Object> parseImgList(String raw) {
        List<Object> result = new ArrayList<>();
        if (raw == null) return result;
        String text = raw.trim();
        if (text.isEmpty() || "null".equals(text)) return result;
        if (text.startsWith("[")) {
            try {
                Object parsed = JSON.readValue(text, Object.class);
                if (parsed instanceof List<?> list) return new ArrayList<>(list);
            } catch (Exception ignored) {
                return result;
            }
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
        if (value instanceof Boolean b) return b ? 1 : 0;
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) return null;
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Integer parseBoolInt(String value) {
        if (value == null) return null;
        String text = value.trim();
        if ("true".equalsIgnoreCase(text)) return 1;
        if ("false".equalsIgnoreCase(text)) return 0;
        return toInt(text);
    }
}
