package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.ProductAttributesTpl;
import com.amy.shopadmin.mapper.ProductAttributesTplMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 后台属性模板 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/productAttributesTpl")
public class ProductAttributesTplController extends BaseController {

    private static final Map<String, String> SORT_COLUMNS = Map.of(
            "tplName", "tpl_name",
            "tplId", "tpl_id"
    );

    private static final int NAME_MAX_LENGTH = 50;

    private final ProductAttributesTplMapper mapper;

    @RequiresPermissions("shop:productAttributesTpl:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) String sortField,
                                 @RequestParam(required = false) String sortOrder,
                                 @RequestParam(required = false) Integer pageNum,
                                 @RequestParam(required = false) Integer pageSize) {
        QueryWrapper<ProductAttributesTpl> qw = new QueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            qw.like("tpl_name", keyword.trim());
        }
        String column = sortField == null ? null : SORT_COLUMNS.get(sortField);
        if (column != null) {
            boolean asc = "asc".equalsIgnoreCase(sortOrder) || "ascend".equalsIgnoreCase(sortOrder);
            qw.orderBy(true, asc, column);
            if (!"tpl_id".equals(column)) {
                qw.orderByDesc("tpl_id");
            }
        } else {
            qw.orderByDesc("tpl_id");
        }
        // 仅当显式传入 pageSize 时分页；商品编辑页等需要全量模板的场景不分页
        if (pageSize != null && pageSize > 0) {
            int current = pageNum == null || pageNum < 1 ? 1 : pageNum;
            Page<ProductAttributesTpl> result = mapper.selectPage(new Page<>(current, pageSize), qw);
            return R.ok(new TableDataInfo(result.getRecords(), (int) result.getTotal()));
        }
        List<ProductAttributesTpl> list = mapper.selectList(qw);
        return R.ok(new TableDataInfo(list, list.size()));
    }

    @RequiresPermissions("shop:productAttributesTpl:query")
    @GetMapping("/detail")
    public R<ProductAttributesTpl> detail(@RequestParam Integer id) {
        return R.ok(mapper.selectById(id));
    }

    @RequiresPermissions("shop:productAttributesTpl:add")
    @Log(title = "属性模板", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody ProductAttributesTpl entity) {
        String check = checkName(entity.getTplName(), null, entity.getShopId());
        if (check != null) return R.fail(check);
        entity.setTplId(null);
        entity.setTplName(entity.getTplName().trim());
        if (entity.getTplData() == null) entity.setTplData("");
        return R.ok(mapper.insert(entity) > 0);
    }

    @RequiresPermissions("shop:productAttributesTpl:edit")
    @Log(title = "属性模板", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody ProductAttributesTpl entity) {
        if (entity.getTplId() == null) return R.fail("属性模板不存在");
        String check = checkName(entity.getTplName(), entity.getTplId(), entity.getShopId());
        if (check != null) return R.fail(check);
        entity.setTplName(entity.getTplName().trim());
        return R.ok(mapper.updateById(entity) > 0);
    }

    @RequiresPermissions("shop:productAttributesTpl:edit")
    @Log(title = "属性模板", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field, @RequestParam String val) {
        if (!"tpl_name".equals(field)) return R.fail("field 参数错误");
        String check = checkName(val, id, null);
        if (check != null) return R.fail(check);
        ProductAttributesTpl entity = new ProductAttributesTpl();
        entity.setTplId(id);
        entity.setTplName(val.trim());
        return R.ok(mapper.updateById(entity) > 0);
    }

    @RequiresPermissions("shop:productAttributesTpl:remove")
    @Log(title = "属性模板", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        return R.ok(mapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:productAttributesTpl:remove")
    @Log(title = "属性模板", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        return R.ok(mapper.deleteBatchIds(ids) > 0);
    }

    /** 校验模板名称：非空、长度、同店铺重名（排除自身） */
    private String checkName(String rawName, Integer excludeId, Integer shopId) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty()) return "属性模板名称不能为空";
        if (name.length() > NAME_MAX_LENGTH) return "属性模板名称最多" + NAME_MAX_LENGTH + "个字符";
        QueryWrapper<ProductAttributesTpl> dup = new QueryWrapper<>();
        dup.eq("tpl_name", name);
        if (excludeId != null) dup.ne("tpl_id", excludeId);
        if (shopId != null) dup.eq("shop_id", shopId);
        if (mapper.selectCount(dup) > 0) return "属性模板名称「" + name + "」已存在";
        return null;
    }
}
