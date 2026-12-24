package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.PriceInquiry;
import com.amy.shopadmin.mapper.PriceInquiryMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 后台商品询价 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/priceInquiry")
public class PriceInquiryController extends BaseController {

    private final PriceInquiryMapper mapper;

    @RequiresPermissions("shop:priceInquiry:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String mobile,
                                 @RequestParam(required = false) Integer status,
                                 @RequestParam(required = false) Integer productId,
                                 @RequestParam(required = false) Integer shopId) {
        List<PriceInquiry> list = mapper.selectList(Wrappers.<PriceInquiry>lambdaQuery()
                .like(mobile != null && !mobile.isEmpty(), PriceInquiry::getMobile, mobile)
                .eq(status != null && status >= 0, PriceInquiry::getStatus, status)
                .eq(productId != null && productId > 0, PriceInquiry::getProductId, productId)
                .eq(shopId != null && shopId >= 0, PriceInquiry::getShopId, shopId)
                .orderByDesc(PriceInquiry::getId));
        return R.ok(new TableDataInfo(list, list.size()));
    }

    @RequiresPermissions("shop:priceInquiry:query")
    @GetMapping("/detail")
    public R<PriceInquiry> detail(@RequestParam Integer id) {
        return R.ok(mapper.selectById(id));
    }

    @RequiresPermissions("shop:priceInquiry:edit")
    @Log(title = "商品询价", businessType = BusinessType.UPDATE)
    @PostMapping("/reply")
    public R<Boolean> reply(@RequestParam Integer id, @RequestParam(required = false) String remark) {
        if (remark == null || remark.isEmpty()) {
            return R.fail("回复内容不能为空");
        }
        PriceInquiry inquiry = new PriceInquiry();
        inquiry.setId(id);
        inquiry.setRemark(remark);
        inquiry.setStatus(1);
        return R.ok(mapper.updateById(inquiry) > 0);
    }

    @RequiresPermissions("shop:priceInquiry:remove")
    @Log(title = "商品询价", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        return R.ok(mapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:priceInquiry:remove")
    @Log(title = "商品询价", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        return R.ok(mapper.deleteBatchIds(ids) > 0);
    }
}
