package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.ShippingTpl;
import com.amy.shopadmin.domain.entity.ShippingTplInfo;
import com.amy.shopadmin.mapper.ShippingTplInfoMapper;
import com.amy.shopadmin.mapper.ShippingTplMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 后台运费模板：对齐 /setting/shippingTpl/*（主表 + 明细） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/setting/shippingTpl")
public class AdminShippingTplController {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String EMPTY_REGION_DATA = "{\"area_regions\":[],\"area_region_names\":[]}";

    private final ShippingTplMapper tplMapper;
    private final ShippingTplInfoMapper infoMapper;

    @RequiresPermissions("shop:shippingTpl:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(defaultValue = "1") Integer page,
                                 @RequestParam(defaultValue = "15") Integer size,
                                 @RequestParam(required = false) Integer shopId) {
        Page<ShippingTpl> p = new Page<>(page, size);
        String kw = keyword == null ? null : keyword.trim();
        var result = tplMapper.selectPage(p, Wrappers.<ShippingTpl>lambdaQuery()
                .like(kw != null && !kw.isEmpty(), ShippingTpl::getShippingTplName, kw)
                .eq(shopId != null && shopId > 0, ShippingTpl::getShopId, shopId)
                .orderByDesc(ShippingTpl::getIsDefault)
                .orderByDesc(ShippingTpl::getShippingTplId));
        return R.ok(new TableDataInfo(result.getRecords(), result.getTotal()));
    }

    /** 默认模板配置（新增页用） */
    @RequiresPermissions("shop:shippingTpl:query")
    @GetMapping("/config")
    public R<Map<String, Object>> config(@RequestParam(required = false, defaultValue = "0") Integer shopId) {
        List<ShippingTplInfo> infos = infoMapper.selectList(Wrappers.<ShippingTplInfo>lambdaQuery()
                .eq(ShippingTplInfo::getShippingTplId, 0)
                .eq(ShippingTplInfo::getIsDefault, 1));
        return R.ok(Map.of("shipping_tpl_info", infos));
    }

    @RequiresPermissions("shop:shippingTpl:query")
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestParam Integer id) {
        ShippingTpl tpl = tplMapper.selectById(id);
        if (tpl == null) return R.fail("模板不存在");
        List<ShippingTplInfo> infos = infoMapper.selectList(Wrappers.<ShippingTplInfo>lambdaQuery()
                .eq(ShippingTplInfo::getShippingTplId, id)
                .orderByAsc(ShippingTplInfo::getShippingTypeId)
                .orderByDesc(ShippingTplInfo::getIsDefault)
                .orderByAsc(ShippingTplInfo::getId));
        Map<String, Object> result = new LinkedHashMap<>(tplToMap(tpl));
        result.put("shipping_tpl_info", infos);
        return R.ok(result);
    }

    @RequiresPermissions("shop:shippingTpl:add")
    @Log(title = "运费模板", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Integer> create(@RequestBody Map<String, Object> body) {
        String name = str(body.get("shipping_tpl_name")).trim();
        if (name.isEmpty()) return R.fail("模板名称不能为空");
        int shopId = intOf(body.get("shop_id"));
        int isFree = intOf(body.get("is_free"));
        int pricingType = intOf(body.get("pricing_type")) == 0 ? 1 : intOf(body.get("pricing_type"));
        int isDefault = intOf(body.get("is_default"));
        ShippingTpl tpl = new ShippingTpl();
        tpl.setShippingTplName(name);
        tpl.setShippingTime(str(body.get("shipping_time")));
        tpl.setIsFree(isFree);
        tpl.setPricingType(pricingType);
        tpl.setIsDefault(isDefault);
        tpl.setShopId(shopId);
        if (isDefault == 1) clearDefault(shopId, null);
        tplMapper.insert(tpl);
        saveInfos(tpl.getShippingTplId(), body.get("shipping_tpl_info"), isFree, pricingType);
        return R.ok(tpl.getShippingTplId());
    }

    @RequiresPermissions("shop:shippingTpl:edit")
    @Log(title = "运费模板", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody Map<String, Object> body) {
        Integer id = intOf(body.get("shipping_tpl_id"));
        if (id == 0) return R.fail("参数错误");
        ShippingTpl exists = tplMapper.selectById(id);
        if (exists == null) return R.fail("模板不存在");
        String name = str(body.get("shipping_tpl_name")).trim();
        if (name.isEmpty()) return R.fail("模板名称不能为空");
        int shopId = body.containsKey("shop_id") ? intOf(body.get("shop_id")) : (exists.getShopId() == null ? 0 : exists.getShopId());
        int isFree = intOf(body.get("is_free"));
        int pricingType = intOf(body.get("pricing_type")) == 0 ? 1 : intOf(body.get("pricing_type"));
        int isDefault = intOf(body.get("is_default"));
        ShippingTpl tpl = new ShippingTpl();
        tpl.setShippingTplId(id);
        tpl.setShippingTplName(name);
        tpl.setShippingTime(str(body.get("shipping_time")));
        tpl.setIsFree(isFree);
        tpl.setPricingType(pricingType);
        tpl.setIsDefault(isDefault);
        tpl.setShopId(shopId);
        if (isDefault == 1) clearDefault(shopId, id);
        tplMapper.updateById(tpl);
        if (body.containsKey("shipping_tpl_info")) {
            infoMapper.delete(Wrappers.<ShippingTplInfo>lambdaQuery().eq(ShippingTplInfo::getShippingTplId, id));
            saveInfos(id, body.get("shipping_tpl_info"), isFree, pricingType);
        }
        return R.ok(true);
    }

    /** 只允许一个默认模板（同一店铺内） */
    private void clearDefault(int shopId, Integer exceptId) {
        var update = Wrappers.<ShippingTpl>lambdaUpdate()
                .eq(ShippingTpl::getShopId, shopId)
                .eq(ShippingTpl::getIsDefault, 1)
                .set(ShippingTpl::getIsDefault, 0);
        if (exceptId != null) update.ne(ShippingTpl::getShippingTplId, exceptId);
        tplMapper.update(null, update);
    }

    @SuppressWarnings("unchecked")
    private void saveInfos(Integer tplId, Object raw, int isFree, int pricingType) {
        if (!(raw instanceof List<?> list)) return;
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> m)) continue;
            ShippingTplInfo info = new ShippingTplInfo();
            info.setShippingTplId(tplId);
            info.setShippingTypeId(intOf(m.get("shipping_type_id")));
            info.setIsFree(isFree);
            info.setIsDefault(intOf(m.get("is_default")));
            info.setRegionData(normalizeRegionData(m.get("region_data")));
            info.setStartNumber(decimalOf(m.get("start_number")));
            info.setStartPrice(decimalOf(m.get("start_price")));
            info.setAddNumber(decimalOf(m.get("add_number")));
            info.setAddPrice(decimalOf(m.get("add_price")));
            info.setFreePrice(decimalOf(m.get("free_price")));
            info.setPricingType(pricingType);
            infoMapper.insert(info);
        }
    }

    /** region_data 统一落库为 {"area_regions":[[...]],"area_region_names":[".."]} 字符串 */
    private String normalizeRegionData(Object raw) {
        if (raw == null) return EMPTY_REGION_DATA;
        if (raw instanceof Map<?, ?> || raw instanceof List<?>) {
            try {
                return JSON.writeValueAsString(raw);
            } catch (Exception e) {
                return EMPTY_REGION_DATA;
            }
        }
        String text = raw.toString().trim();
        if (text.isEmpty()) return EMPTY_REGION_DATA;
        try {
            Map<String, Object> parsed = JSON.readValue(text, Map.class);
            List<Object> regions = parsed.get("area_regions") instanceof List<?> l ? new ArrayList<>(l) : new ArrayList<>();
            List<Object> names = parsed.get("area_region_names") instanceof List<?> l ? new ArrayList<>(l) : new ArrayList<>();
            Map<String, Object> normalized = new LinkedHashMap<>();
            normalized.put("area_regions", regions);
            normalized.put("area_region_names", names);
            return JSON.writeValueAsString(normalized);
        } catch (Exception e) {
            return EMPTY_REGION_DATA;
        }
    }

    @RequiresPermissions("shop:shippingTpl:edit")
    @Log(title = "运费模板", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field, @RequestParam String val) {
        ShippingTpl exists = tplMapper.selectById(id);
        if (exists == null) return R.fail("模板不存在");
        ShippingTpl tpl = new ShippingTpl();
        tpl.setShippingTplId(id);
        switch (field) {
            case "shipping_tpl_name" -> {
                String name = val == null ? "" : val.trim();
                if (name.isEmpty()) return R.fail("模板名称不能为空");
                tpl.setShippingTplName(name);
            }
            case "is_free" -> tpl.setIsFree(Integer.valueOf(val));
            case "is_default" -> {
                int target = Integer.parseInt(val);
                if (target == 1) {
                    clearDefault(exists.getShopId() == null ? 0 : exists.getShopId(), id);
                }
                tpl.setIsDefault(target);
            }
            default -> {
                return R.fail("field 参数错误");
            }
        }
        return R.ok(tplMapper.updateById(tpl) > 0);
    }

    @RequiresPermissions("shop:shippingTpl:remove")
    @Log(title = "运费模板", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        infoMapper.delete(Wrappers.<ShippingTplInfo>lambdaQuery().eq(ShippingTplInfo::getShippingTplId, id));
        return R.ok(tplMapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:shippingTpl:remove")
    @Log(title = "运费模板", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        for (Integer id : ids) {
            infoMapper.delete(Wrappers.<ShippingTplInfo>lambdaQuery().eq(ShippingTplInfo::getShippingTplId, id));
        }
        return R.ok(tplMapper.deleteBatchIds(ids) > 0);
    }

    /** 统一返回前端实体字段（camelCase），避免详情与列表字段命名不一致导致回显为空 */
    private Map<String, Object> tplToMap(ShippingTpl t) {
        Map<String, Object> m = new HashMap<>();
        m.put("shippingTplId", t.getShippingTplId());
        m.put("shippingTplName", t.getShippingTplName());
        m.put("shippingTime", t.getShippingTime());
        m.put("isFree", t.getIsFree());
        m.put("pricingType", t.getPricingType());
        m.put("isDefault", t.getIsDefault());
        m.put("shopId", t.getShopId());
        return m;
    }

    private BigDecimal decimalOf(Object o) {
        if (o == null || o.toString().trim().isEmpty()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(o.toString().trim());
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    private String str(Object o) { return o == null ? "" : o.toString(); }

    private int intOf(Object o) {
        if (o == null) return 0;
        try { return Integer.parseInt(o.toString().trim()); } catch (Exception e) { return 0; }
    }
}
