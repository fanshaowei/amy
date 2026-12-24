package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.core.web.page.TableSupport;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.dto.ProductAttrGroupDTO;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.domain.entity.ProductSku;
import com.amy.shopadmin.service.IProductService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 后台商品管理 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/product")
public class ProductController extends BaseController {

    private final IProductService productService;

    @RequiresPermissions("shop:product:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) Integer categoryId,
                                 @RequestParam(required = false) Integer brandId,
                                 @RequestParam(required = false) Integer shopId,
                                 @RequestParam(required = false) Integer productStatus,
                                 @RequestParam(required = false) Integer checkStatus,
                                 @RequestParam(required = false) Integer isDelete,
                                 @RequestParam(required = false, defaultValue = "product_id") String sortField,
                                 @RequestParam(required = false, defaultValue = "desc") String sortOrder,
                                 @RequestParam(required = false) List<Integer> ids) {
        PageDomain pd = TableSupport.buildPageRequest();
        Page<Product> page = new Page<>(pd.getPageNum(), pd.getPageSize());
        Product query = new Product();
        productService.selectProductList(page, query, keyword, categoryId, brandId, shopId,
                productStatus, checkStatus, isDelete == null ? 0 : isDelete, sortField, sortOrder, ids);
        return R.ok(new TableDataInfo(page.getRecords(), (int) page.getTotal()));
    }

    @RequiresPermissions("shop:product:query")
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestParam Integer id) {
        return R.ok(productService.getDetail(id));
    }

    @RequiresPermissions("shop:product:query")
    @GetMapping("/getWaitingCheckedCount")
    public R<Integer> getWaitingCheckedCount(@RequestParam(required = false) Integer shopId) {
        return R.ok(productService.countWaitingChecked(shopId));
    }

    @RequiresPermissions("shop:product:query")
    @GetMapping("/getParticiple")
    public R<List<String>> getParticiple(@RequestParam String productName) {
        return R.ok(productService.searchNames(productName, 10));
    }

    @RequiresPermissions("shop:product:add")
    @Log(title = "商品管理", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Integer> create(@RequestBody ProductSaveReq req) {
        if (req.getProduct() == null || req.getProduct().getProductPrice() == null
                || req.getProduct().getProductPrice().signum() <= 0) {
            return R.fail("商品售价不能小于或等于0");
        }
        return R.ok(productService.saveProduct(req.getProduct(), req.getProductList(), req.getAttrList(), req.getShopId()));
    }

    @RequiresPermissions("shop:product:edit")
    @Log(title = "商品管理", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Integer> update(@RequestBody ProductSaveReq req) {
        if (req.getProduct() == null || req.getProduct().getProductId() == null) {
            return R.fail("商品id不能为空");
        }
        return R.ok(productService.saveProduct(req.getProduct(), req.getProductList(), req.getAttrList(), req.getShopId()));
    }

    @RequiresPermissions("shop:product:add")
    @Log(title = "商品管理", businessType = BusinessType.INSERT)
    @PostMapping("/copy")
    public R<Integer> copy(@RequestParam Integer productId) {
        return R.ok(productService.copyProduct(productId));
    }

    @RequiresPermissions("shop:product:edit")
    @Log(title = "商品管理", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer productId, @RequestParam String field,
                                  @RequestParam String val) {
        Product product = new Product();
        product.setProductId(productId);
        switch (field) {
            case "product_status" -> product.setProductStatus(Integer.valueOf(val));
            case "is_best" -> product.setIsBest(Integer.valueOf(val));
            case "is_new" -> product.setIsNew(Integer.valueOf(val));
            case "is_hot" -> product.setIsHot(Integer.valueOf(val));
            case "sort_order" -> product.setSortOrder(Integer.valueOf(val));
            default -> { return R.fail("field 参数错误"); }
        }
        return R.ok(productService.updateById(product));
    }

    @RequiresPermissions("shop:product:edit")
    @Log(title = "商品管理", businessType = BusinessType.UPDATE)
    @PostMapping("/audit")
    public R<Boolean> audit(@RequestParam Integer productId, @RequestParam Integer checkStatus,
                            @RequestParam(required = false) String checkReason) {
        return R.ok(productService.audit(productId, checkStatus, checkReason));
    }

    @RequiresPermissions("shop:product:remove")
    @Log(title = "商品管理", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer productId) {
        return R.ok(productService.setDelete(productId, 1));
    }

    @RequiresPermissions("shop:product:remove")
    @Log(title = "商品管理", businessType = BusinessType.DELETE)
    @PostMapping("/recycle")
    public R<Boolean> recycle(@RequestParam Integer productId) {
        return R.ok(productService.setDelete(productId, 0));
    }

    @RequiresPermissions("shop:product:edit")
    @Log(title = "商品管理", businessType = BusinessType.UPDATE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> productIds,
                            @RequestParam(defaultValue = "del") String type) {
        if (productIds == null || productIds.isEmpty()) {
            return R.fail("未选择商品");
        }
        if ("del".equals(type)) {
            return R.ok(productService.setDeleteBatch(productIds, 1));
        } else if ("restore".equals(type)) {
            return R.ok(productService.setDeleteBatch(productIds, 0));
        }
        return R.fail("type 参数错误");
    }

    /** 商品保存请求体：主表 + SKU 列表 */
    @lombok.Data
    public static class ProductSaveReq {
        private Product product;
        private List<ProductSku> productList;
        /** 属性分组：{normal:[{attrName,attrList:[{attrValue,...}]}], spe:[...], extra:[...]} */
        private Map<String, List<ProductAttrGroupDTO>> attrList;
        private Integer shopId;
    }
}
