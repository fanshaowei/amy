package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.ProductServices;
import com.amy.shopadmin.mapper.ProductServicesMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 后台商品服务 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/productServices")
public class ProductServicesController extends BaseController {

    private final ProductServicesMapper mapper;

    @RequiresPermissions("shop:productServices:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword) {
        List<ProductServices> list = mapper.selectList(Wrappers.<ProductServices>lambdaQuery()
                .like(keyword != null && !keyword.isEmpty(), ProductServices::getProductServiceName, keyword)
                .orderByAsc(ProductServices::getSortOrder)
                .orderByDesc(ProductServices::getProductServiceId));
        return R.ok(new TableDataInfo(list, list.size()));
    }

    @RequiresPermissions("shop:productServices:query")
    @GetMapping("/detail")
    public R<ProductServices> detail(@RequestParam Integer id) {
        return R.ok(mapper.selectById(id));
    }

    @RequiresPermissions("shop:productServices:add")
    @Log(title = "商品服务", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody ProductServices entity) {
        entity.setProductServiceId(null);
        return R.ok(mapper.insert(entity) > 0);
    }

    @RequiresPermissions("shop:productServices:edit")
    @Log(title = "商品服务", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody ProductServices entity) {
        return R.ok(mapper.updateById(entity) > 0);
    }

    @RequiresPermissions("shop:productServices:edit")
    @Log(title = "商品服务", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field, @RequestParam String val) {
        if (!List.of("product_service_name", "product_service_desc", "sort_order", "default_on").contains(field)) return R.fail("field 参数错误");
        ProductServices entity = new ProductServices();
        entity.setProductServiceId(id);
        switch (field) {
            case "product_service_name" -> entity.setProductServiceName(val);
            case "product_service_desc" -> entity.setProductServiceDesc(val);
            case "sort_order" -> entity.setSortOrder(Integer.valueOf(val));
            case "default_on" -> entity.setDefaultOn(Integer.valueOf(val));

            default -> { return R.fail("field 参数错误"); }
        }
        return R.ok(mapper.updateById(entity) > 0);
    }

    @RequiresPermissions("shop:productServices:remove")
    @Log(title = "商品服务", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        return R.ok(mapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:productServices:remove")
    @Log(title = "商品服务", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        return R.ok(mapper.deleteBatchIds(ids) > 0);
    }
}
