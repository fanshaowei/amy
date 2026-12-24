package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.core.web.page.TableSupport;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.Brand;
import com.amy.shopadmin.service.IBrandService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 后台品牌管理（含审核） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/brand")
public class BrandController extends BaseController {

    private final IBrandService brandService;

    @RequiresPermissions("shop:brand:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(Brand query, @RequestParam(required = false) String keyword) {
        PageDomain pd = TableSupport.buildPageRequest();
        Page<Brand> page = new Page<>(pd.getPageNum(), pd.getPageSize());
        brandService.selectBrandList(page, query, keyword);
        return R.ok(new TableDataInfo(page.getRecords(), (int) page.getTotal()));
    }

    /**
     * 对齐原版 product/brand/search（BrandService::getBrandWordList）：
     * 仅返回 is_show=1 的品牌，支持 word 按首字母过滤，输出 brandList + firstWordList。
     */
    @RequiresPermissions("shop:brand:query")
    @GetMapping("/search")
    public R<Map<String, Object>> search(@RequestParam(required = false) String word,
                                         @RequestParam(required = false) String keyword) {
        String firstWord = StringUtils.hasText(word) ? word.trim()
                : (StringUtils.hasText(keyword) ? keyword.trim() : null);
        List<Brand> brands = brandService.list(Wrappers.<Brand>lambdaQuery()
                .eq(Brand::getIsShow, 1)
                .like(StringUtils.hasText(firstWord), Brand::getFirstWord, firstWord)
                .orderByAsc(Brand::getFirstWord)
                .orderByAsc(Brand::getSortOrder)
                .orderByDesc(Brand::getBrandId));
        List<String> firstWords = brands.stream()
                .map(Brand::getFirstWord)
                .filter(StringUtils::hasText)
                .distinct()
                .sorted()
                .toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("brandList", brands);
        result.put("firstWordList", firstWords);
        return R.ok(result);
    }

    @RequiresPermissions("shop:brand:query")
    @GetMapping("/detail")
    public R<Brand> detail(@RequestParam Integer id) {
        return R.ok(brandService.getById(id));
    }

    @RequiresPermissions("shop:brand:add")
    @Log(title = "品牌", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody Brand brand) {
        brand.setBrandId(null);
        return R.ok(brandService.save(brand));
    }

    @RequiresPermissions("shop:brand:edit")
    @Log(title = "品牌", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody Brand brand) {
        return R.ok(brandService.updateById(brand));
    }

    @RequiresPermissions("shop:brand:edit")
    @Log(title = "品牌", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field,
                                  @RequestParam String val) {
        if (!List.of("brand_name", "is_show", "sort_order", "brand_is_hot", "first_word").contains(field)) {
            return R.fail("field 参数错误");
        }
        Brand brand = new Brand();
        brand.setBrandId(id);
        switch (field) {
            case "brand_name" -> brand.setBrandName(val);
            case "is_show" -> brand.setIsShow(Integer.valueOf(val));
            case "sort_order" -> brand.setSortOrder(Integer.valueOf(val));
            case "brand_is_hot" -> brand.setBrandIsHot(Integer.valueOf(val));
            case "first_word" -> brand.setFirstWord(val);
            default -> { return R.fail("field 参数错误"); }
        }
        return R.ok(brandService.updateById(brand));
    }

    @RequiresPermissions("shop:brand:remove")
    @Log(title = "品牌", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        return R.ok(brandService.removeById(id));
    }

    @RequiresPermissions("shop:brand:remove")
    @Log(title = "品牌", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        return R.ok(brandService.removeByIds(ids));
    }

    @RequiresPermissions("shop:brand:list")
    @GetMapping("/auditList")
    public R<TableDataInfo> auditList(@RequestParam(required = false, defaultValue = "0") Integer status) {
        Brand query = new Brand();
        query.setStatus(status);
        PageDomain pd = TableSupport.buildPageRequest();
        Page<Brand> page = new Page<>(pd.getPageNum(), pd.getPageSize());
        brandService.selectBrandList(page, query, null);
        return R.ok(new TableDataInfo(page.getRecords(), (int) page.getTotal()));
    }

    @RequiresPermissions("shop:brand:edit")
    @Log(title = "品牌", businessType = BusinessType.UPDATE)
    @PostMapping("/audit")
    public R<Boolean> audit(@RequestParam Integer brandId, @RequestParam Integer status,
                            @RequestParam(required = false) String rejectRemark) {
        return R.ok(brandService.audit(brandId, status, rejectRemark));
    }

    @RequiresPermissions("shop:brand:list")
    @GetMapping("/auditWaitNum")
    public R<Long> auditWaitNum() {
        return R.ok(brandService.countWaitingAudit());
    }
}
