package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.LogisticsCompany;
import com.amy.shopadmin.mapper.LogisticsCompanyMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 后台物流公司：对齐 /setting/logisticsCompany/* */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/setting/logisticsCompany")
public class AdminLogisticsCompanyController {

    private final LogisticsCompanyMapper mapper;

    @RequiresPermissions("shop:logistics:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) Integer shopId,
                                 @RequestParam(defaultValue = "1") Integer page,
                                 @RequestParam(defaultValue = "15") Integer size) {
        Page<LogisticsCompany> p = new Page<>(page, size);
        var result = mapper.selectPageList(p, keyword, shopId);
        return R.ok(new TableDataInfo(result.getRecords(), result.getTotal()));
    }

    @RequiresPermissions("shop:logistics:query")
    @GetMapping("/getAll")
    public R<Map<String, Object>> getAll(@RequestParam(required = false) Integer shopId) {
        List<LogisticsCompany> list = mapper.selectAllShow(shopId);
        return R.ok(Map.of("records", list, "total", list.size()));
    }

    @RequiresPermissions("shop:logistics:query")
    @GetMapping("/detail")
    public R<LogisticsCompany> detail(@RequestParam Integer id) {
        return R.ok(mapper.selectById(id));
    }

    @RequiresPermissions("shop:logistics:add")
    @Log(title = "物流公司", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody LogisticsCompany entity) {
        entity.setLogisticsId(null);
        return R.ok(mapper.insert(entity) > 0);
    }

    @RequiresPermissions("shop:logistics:edit")
    @Log(title = "物流公司", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody LogisticsCompany entity) {
        return R.ok(mapper.updateById(entity) > 0);
    }

    @RequiresPermissions("shop:logistics:edit")
    @Log(title = "物流公司", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field, @RequestParam String val) {
        LogisticsCompany e = new LogisticsCompany();
        e.setLogisticsId(id);
        switch (field) {
            case "logistics_name" -> e.setLogisticsName(val);
            case "sort_order" -> e.setSortOrder(Integer.valueOf(val));
            case "is_show" -> e.setIsShow(Integer.valueOf(val));
            default -> { return R.fail("field 参数错误"); }
        }
        return R.ok(mapper.updateById(e) > 0);
    }

    @RequiresPermissions("shop:logistics:remove")
    @Log(title = "物流公司", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        return R.ok(mapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:logistics:remove")
    @Log(title = "物流公司", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        return R.ok(mapper.deleteBatchIds(ids) > 0);
    }
}
