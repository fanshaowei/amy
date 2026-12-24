package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.ShippingType;
import com.amy.shopadmin.mapper.ShippingTypeMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 后台配送类型：对齐 /setting/shippingType/* */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/setting/shippingType")
public class AdminShippingTypeController {

    private final ShippingTypeMapper mapper;

    @RequiresPermissions("shop:shippingType:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) Integer shopId,
                                 @RequestParam(defaultValue = "1") Integer page,
                                 @RequestParam(defaultValue = "15") Integer size) {
        Page<ShippingType> p = new Page<>(page, size);
        var result = mapper.selectPageList(p, keyword, shopId);
        return R.ok(new TableDataInfo(result.getRecords(), result.getTotal()));
    }

    @RequiresPermissions("shop:shippingType:query")
    @GetMapping("/detail")
    public R<ShippingType> detail(@RequestParam Integer id) {
        return R.ok(mapper.selectById(id));
    }

    @RequiresPermissions("shop:shippingType:add")
    @Log(title = "配送类型", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody ShippingType entity) {
        entity.setShippingTypeId(null);
        return R.ok(mapper.insert(entity) > 0);
    }

    @RequiresPermissions("shop:shippingType:edit")
    @Log(title = "配送类型", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody ShippingType entity) {
        return R.ok(mapper.updateById(entity) > 0);
    }

    @RequiresPermissions("shop:shippingType:edit")
    @Log(title = "配送类型", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field, @RequestParam String val) {
        ShippingType e = new ShippingType();
        e.setShippingTypeId(id);
        switch (field) {
            case "shipping_type_name" -> e.setShippingTypeName(val);
            case "sort_order" -> e.setSortOrder(Integer.valueOf(val));
            case "is_support_cod" -> e.setIsSupportCod(Integer.valueOf(val));
            default -> { return R.fail("field 参数错误"); }
        }
        return R.ok(mapper.updateById(e) > 0);
    }

    @RequiresPermissions("shop:shippingType:remove")
    @Log(title = "配送类型", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        return R.ok(mapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:shippingType:remove")
    @Log(title = "配送类型", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        return R.ok(mapper.deleteBatchIds(ids) > 0);
    }
}
