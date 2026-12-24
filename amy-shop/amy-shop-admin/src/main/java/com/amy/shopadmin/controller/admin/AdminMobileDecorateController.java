package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.Decorate;
import com.amy.shopadmin.mapper.DecorateMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台「商城装修 → 页面管理」，对齐 Tigshop：
 * adminapi/route/decorate.php 的 decorate/mobileDecorate 组、
 * adminapi/controller/decorate/MobileDecorate.php、
 * service/admin/decorate/MobileDecorateService.php。
 *
 * <p>原版 decorate 表没有 sort_order 列（Info.vue 中的排序字段后端不落库），
 * 列表排序按 is_home desc + sort_field sort_order，默认 decorate_id desc。</p>
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/decorate/mobileDecorate")
public class AdminMobileDecorateController {

    private static final Map<String, String> SORT_COLUMNS = Map.ofEntries(
            Map.entry("decorate_id", "decorate_id"),
            Map.entry("decorateId", "decorate_id"),
            Map.entry("decorate_title", "decorate_title"),
            Map.entry("decorateTitle", "decorate_title"),
            Map.entry("status", "status"),
            Map.entry("update_time", "update_time"),
            Map.entry("updateTime", "update_time"),
            Map.entry("is_home", "is_home"),
            Map.entry("isHome", "is_home"));

    private static final String QUERY = "shop:mobileDecorate:list";
    private static final String EDIT = "shop:mobileDecorate:edit";

    private final DecorateMapper decorateMapper;

    /** 原版 MobileDecorate::list：keyword 模糊页面名称，按 decorate_type 过滤，is_home 优先 */
    @RequiresPermissions(QUERY)
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(name = "decorate_type", required = false, defaultValue = "1") Integer decorateType,
                                 @RequestParam(required = false, defaultValue = "1") Integer page,
                                 @RequestParam(required = false, defaultValue = "15") Integer size,
                                 @RequestParam(name = "sort_field", required = false, defaultValue = "decorate_id") String sortField,
                                 @RequestParam(name = "sort_order", required = false, defaultValue = "desc") String sortOrder) {
        QueryWrapper<Decorate> q = new QueryWrapper<>();
        q.eq("decorate_type", decorateType == null || decorateType <= 0 ? 1 : decorateType);
        if (StringUtils.hasText(keyword)) q.like("decorate_title", keyword.trim());
        String column = SORT_COLUMNS.getOrDefault(sortField, "decorate_id");
        q.orderByDesc("is_home");
        q.orderBy(true, "asc".equalsIgnoreCase(sortOrder), column);

        Page<Decorate> rp = decorateMapper.selectPage(new Page<>(page, size), q);
        List<Map<String, Object>> rows = rp.getRecords().stream().map(this::toRow).toList();
        return R.ok(new TableDataInfo(rows, rp.getTotal()));
    }

    /** 原版 MobileDecorate::detail */
    @RequiresPermissions(QUERY)
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestParam Integer id) {
        Decorate row = decorateMapper.selectById(id);
        if (row == null) return R.fail("首页装修模板不存在");
        return R.ok(toDetail(row));
    }

    /** 原版 MobileDecorate::create */
    @RequiresPermissions(EDIT)
    @Log(title = "页面管理-create", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody Map<String, Object> body) {
        String title = firstString(body, "decorateTitle", "decorate_title");
        if (!StringUtils.hasText(title)) return R.fail("首页装修模板名称不能为空");
        if (title.length() > 50) return R.fail("首页装修模板名称不能超过50个字符");
        Integer type = firstInt(body, "decorateType", "decorate_type");
        Decorate entity = new Decorate();
        entity.setDecorateTitle(title.trim());
        entity.setDecorateType(type == null || type <= 0 ? 1 : type);
        entity.setIsHome(0);
        entity.setStatus(1);
        entity.setShopId(0);
        entity.setLocaleId(0);
        entity.setParentId(0);
        entity.setUpdateTime(now());
        return decorateMapper.insert(entity) > 0 ? R.ok(true) : R.fail("首页装修模板添加失败");
    }

    /** 原版 MobileDecorate::update */
    @RequiresPermissions(EDIT)
    @Log(title = "页面管理-update", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody Map<String, Object> body) {
        Integer id = firstInt(body, "id", "decorateId", "decorate_id");
        if (id == null || id <= 0) return R.fail("#id错误");
        Decorate exists = decorateMapper.selectById(id);
        if (exists == null) return R.fail("首页装修模板不存在");
        if (body.containsKey("decorateTitle") || body.containsKey("decorate_title")) {
            String title = firstString(body, "decorateTitle", "decorate_title");
            if (!StringUtils.hasText(title)) return R.fail("首页装修模板名称不能为空");
            exists.setDecorateTitle(title.trim());
        }
        if (body.containsKey("decorateType") || body.containsKey("decorate_type")) {
            Integer type = firstInt(body, "decorateType", "decorate_type");
            if (type != null && type > 0) exists.setDecorateType(type);
        }
        exists.setUpdateTime(now());
        return decorateMapper.updateById(exists) > 0 ? R.ok(true) : R.fail("首页装修模板更新失败");
    }

    /** 原版 MobileDecorate::setHome：同类型下仅保留一个首页 */
    @RequiresPermissions(EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "页面管理-setHome", businessType = BusinessType.UPDATE)
    @PostMapping("/setHome")
    public R<Boolean> setHome(@RequestParam Integer id) {
        if (id == null || id <= 0) return R.fail("#id错误");
        Decorate target = decorateMapper.selectById(id);
        if (target == null) return R.fail("#不存在的模板");
        LambdaQueryWrapper<Decorate> clear = new LambdaQueryWrapper<Decorate>()
                .eq(Decorate::getIsHome, 1)
                .eq(Decorate::getDecorateType, target.getDecorateType());
        Decorate reset = new Decorate();
        reset.setIsHome(0);
        decorateMapper.update(reset, clear);

        Decorate update = new Decorate();
        update.setDecorateId(id);
        update.setIsHome(1);
        update.setUpdateTime(now());
        decorateMapper.updateById(update);
        return R.ok(true);
    }

    /** 原版 MobileDecorate::copy：复制模板（含 data/draft_data），标题追加「-复制」 */
    @RequiresPermissions(EDIT)
    @Log(title = "页面管理-copy", businessType = BusinessType.INSERT)
    @PostMapping("/copy")
    public R<Boolean> copy(@RequestParam Integer id) {
        if (id == null || id <= 0) return R.fail("#id错误");
        Decorate source = decorateMapper.selectById(id);
        if (source == null) return R.fail("#未找到数据");
        Decorate copy = new Decorate();
        copy.setDecorateTitle(source.getDecorateTitle() + "-复制");
        copy.setData(source.getData());
        copy.setDraftData(source.getDraftData());
        copy.setDecorateType(source.getDecorateType());
        copy.setIsHome(0);
        copy.setShopId(source.getShopId() == null ? 0 : source.getShopId());
        copy.setStatus(source.getStatus());
        copy.setLocaleId(source.getLocaleId());
        copy.setParentId(source.getParentId());
        copy.setUpdateTime(now());
        return decorateMapper.insert(copy) > 0 ? R.ok(true) : R.fail("复制失败");
    }

    /** 原版 MobileDecorate::updateField：仅允许 decorate_title */
    @RequiresPermissions(EDIT)
    @Log(title = "页面管理-updateField", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field, @RequestParam String val) {
        if (!"decorate_title".equals(field) && !"decorateTitle".equals(field)) return R.fail("#field 错误");
        if (id == null || id <= 0) return R.fail("#id错误");
        if (!StringUtils.hasText(val)) return R.fail("页面名称不能为空");
        Decorate entity = new Decorate();
        entity.setDecorateId(id);
        entity.setDecorateTitle(val.trim());
        entity.setUpdateTime(now());
        decorateMapper.updateById(entity);
        return R.ok(true);
    }

    /** 原版 MobileDecorate::del */
    @RequiresPermissions(EDIT)
    @Log(title = "页面管理-del", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        if (id == null || id <= 0) return R.fail("#id错误");
        decorateMapper.deleteById(id);
        return R.ok(true);
    }

    /** 原版 MobileDecorate::batch：仅支持 type=del */
    @RequiresPermissions(EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "页面管理-batch", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids, @RequestParam(defaultValue = "del") String type) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        if (!"del".equals(type)) return R.fail("#type 错误");
        decorateMapper.deleteBatchIds(ids);
        return R.ok(true);
    }

    private Map<String, Object> toRow(Decorate row) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("decorateId", row.getDecorateId());
        item.put("decorateTitle", row.getDecorateTitle());
        item.put("updateTime", row.getUpdateTime());
        item.put("status", row.getStatus());
        item.put("isHome", row.getIsHome());
        item.put("decorateType", row.getDecorateType());
        item.put("typeName", row.getDecorateType() != null && row.getDecorateType() == 2 ? "PC页面" : "H5首页");
        return item;
    }

    private Map<String, Object> toDetail(Decorate row) {
        Map<String, Object> item = toRow(row);
        item.put("data", row.getData());
        item.put("draftData", row.getDraftData());
        item.put("shopId", row.getShopId());
        item.put("localeId", row.getLocaleId());
        item.put("parentId", row.getParentId());
        return item;
    }

    private Object first(Map<String, Object> body, String... keys) {
        if (body == null) return null;
        for (String key : keys) {
            if (body.containsKey(key)) return body.get(key);
        }
        return null;
    }

    private String firstString(Map<String, Object> body, String... keys) {
        Object val = first(body, keys);
        return val == null ? null : String.valueOf(val);
    }

    private Integer firstInt(Map<String, Object> body, String... keys) {
        Object val = first(body, keys);
        if (val == null) return null;
        if (val instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(val).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private int now() {
        return (int) Instant.now().getEpochSecond();
    }
}
