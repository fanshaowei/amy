package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.ProductGroup;
import com.amy.shopadmin.mapper.ProductGroupMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 后台商品分组 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/productGroup")
public class ProductGroupController extends BaseController {

    private final ProductGroupMapper mapper;

    @RequiresPermissions("shop:productGroup:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword) {
        List<ProductGroup> list = mapper.selectList(Wrappers.<ProductGroup>lambdaQuery()
                .like(keyword != null && !keyword.isEmpty(), ProductGroup::getProductGroupName, keyword)
                .orderByDesc(ProductGroup::getProductGroupId));
        return R.ok(new TableDataInfo(list, list.size()));
    }

    @RequiresPermissions("shop:productGroup:query")
    @GetMapping("/detail")
    public R<ProductGroup> detail(@RequestParam Integer id) {
        return R.ok(mapper.selectById(id));
    }

    @RequiresPermissions("shop:productGroup:add")
    @Log(title = "商品分组", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody ProductGroup entity) {
        entity.setProductGroupId(null);
        return R.ok(mapper.insert(entity) > 0);
    }

    @RequiresPermissions("shop:productGroup:edit")
    @Log(title = "商品分组", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody ProductGroup entity) {
        return R.ok(mapper.updateById(entity) > 0);
    }

    @RequiresPermissions("shop:productGroup:remove")
    @Log(title = "商品分组", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        return R.ok(mapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:productGroup:remove")
    @Log(title = "商品分组", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        return R.ok(mapper.deleteBatchIds(ids) > 0);
    }
}
