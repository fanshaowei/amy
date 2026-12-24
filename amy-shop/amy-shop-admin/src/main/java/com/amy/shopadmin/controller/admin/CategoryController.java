package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.Category;
import com.amy.shopadmin.service.ICategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 后台商品分类 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/category")
public class CategoryController extends BaseController {

    private final ICategoryService categoryService;

    @RequiresPermissions("shop:category:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(Category category) {
        List<Category> list = categoryService.selectCategoryList(category);
        return R.ok(new TableDataInfo(list, list.size()));
    }

    @RequiresPermissions("shop:category:list")
    @GetMapping("/getAllCategory")
    public R<List<Category>> getAllCategory(@RequestParam(required = false) Integer parentId,
                                             @RequestParam(required = false) Integer isShow) {
        return R.ok(categoryService.selectAllCategory(parentId, isShow));
    }

    @RequiresPermissions("shop:category:query")
    @GetMapping("/detail")
    public R<Category> detail(@RequestParam Integer id) {
        return R.ok(categoryService.getById(id));
    }

    @RequiresPermissions("shop:category:query")
    @GetMapping("/getParentName")
    public R<String> getParentName(@RequestParam Integer parentId) {
        Category parent = parentId > 0 ? categoryService.getById(parentId) : null;
        return R.ok(parent == null ? null : parent.getCategoryName());
    }

    @RequiresPermissions("shop:category:query")
    @GetMapping("/parentTree")
    public R<List<Category>> parentTree(@RequestParam Integer id) {
        return R.ok(categoryService.selectParentTree(id));
    }

    @RequiresPermissions("shop:category:add")
    @Log(title = "商品分类", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody Category category) {
        category.setCategoryId(null);
        return R.ok(categoryService.save(category));
    }

    @RequiresPermissions("shop:category:edit")
    @Log(title = "商品分类", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody Category category) {
        if (category.getCategoryId() != null && category.getCategoryId().equals(category.getParentId())) {
            return R.fail("上级不能选自己");
        }
        return R.ok(categoryService.updateById(category));
    }

    @RequiresPermissions("shop:category:edit")
    @Log(title = "商品分类", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field,
                                  @RequestParam String val) {
        if (!List.of("category_name", "measure_unit", "is_hot", "is_show", "sort_order").contains(field)) {
            return R.fail("field 参数错误");
        }
        Category category = new Category();
        category.setCategoryId(id);
        switch (field) {
            case "category_name" -> category.setCategoryName(val);
            case "measure_unit" -> category.setMeasureUnit(val);
            case "is_hot" -> category.setIsHot(Integer.valueOf(val));
            case "is_show" -> category.setIsShow(Integer.valueOf(val));
            case "sort_order" -> category.setSortOrder(Integer.valueOf(val));
            default -> { return R.fail("field 参数错误"); }
        }
        return R.ok(categoryService.updateById(category));
    }

    @RequiresPermissions("shop:category:remove")
    @Log(title = "商品分类", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        if (!categoryService.deleteCategory(id)) {
            return R.fail("分类下有子级或商品，不能删除");
        }
        return R.ok(true);
    }

    @RequiresPermissions("shop:category:edit")
    @Log(title = "商品分类", businessType = BusinessType.UPDATE)
    @PostMapping("/moveCat")
    public R<Boolean> moveCat(@RequestParam Integer id, @RequestParam Integer targetCatId) {
        return R.ok(categoryService.moveCat(id, targetCatId));
    }

    @RequiresPermissions("shop:category:remove")
    @Log(title = "商品分类", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return R.fail("未选择项目");
        }
        return R.ok(categoryService.removeByIds(ids));
    }
}
