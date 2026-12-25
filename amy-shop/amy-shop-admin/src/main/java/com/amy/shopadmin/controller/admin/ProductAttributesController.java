package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.ProductAttributes;
import com.amy.shopadmin.mapper.ProductAttributesMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.math.BigDecimal;

/** 后台商品属性 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/productAttributes")
public class ProductAttributesController extends BaseController {

    private final ProductAttributesMapper mapper;

    @RequiresPermissions("shop:productAttributes:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword) {
        List<ProductAttributes> list = mapper.selectList(Wrappers.<ProductAttributes>lambdaQuery()
                .like(keyword != null && !keyword.isEmpty(), ProductAttributes::getAttrName, keyword)
                .orderByDesc(ProductAttributes::getAttributesId));
        return R.ok(new TableDataInfo(list, list.size()));
    }

    @RequiresPermissions("shop:productAttributes:query")
    @GetMapping("/detail")
    public R<ProductAttributes> detail(@RequestParam Integer id) {
        return R.ok(mapper.selectById(id));
    }

    @RequiresPermissions("shop:productAttributes:add")
    @Log(title = "商品属性", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody ProductAttributes entity) {
        entity.setAttributesId(null);
        return R.ok(mapper.insert(entity) > 0);
    }

    @RequiresPermissions("shop:productAttributes:edit")
    @Log(title = "商品属性", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody ProductAttributes entity) {
        return R.ok(mapper.updateById(entity) > 0);
    }

    @RequiresPermissions("shop:productAttributes:edit")
    @Log(title = "商品属性", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field, @RequestParam String val) {
        if (!List.of("attr_name", "attr_value", "attr_price").contains(field)) return R.fail("field 参数错误");
        ProductAttributes entity = new ProductAttributes();
        entity.setAttributesId(id);
        switch (field) {
            case "attr_name" -> entity.setAttrName(val);
            case "attr_value" -> entity.setAttrValue(val);
            case "attr_price" -> entity.setAttrPrice(new BigDecimal(val));
            default -> { return R.fail("field 参数错误"); }
        }
        return R.ok(mapper.updateById(entity) > 0);
    }

    @RequiresPermissions("shop:productAttributes:remove")
    @Log(title = "商品属性", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        return R.ok(mapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:productAttributes:remove")
    @Log(title = "商品属性", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        return R.ok(mapper.deleteBatchIds(ids) > 0);
    }
}
