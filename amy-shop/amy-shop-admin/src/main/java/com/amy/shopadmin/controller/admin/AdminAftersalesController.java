package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.Aftersales;
import com.amy.shopadmin.service.IOrderService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/** 后台售后管理：对齐 /order/aftersales/* */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/order/aftersales")
public class AdminAftersalesController {

    private final IOrderService orderService;

    @RequiresPermissions("shop:aftersales:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) Integer status,
                                 @RequestParam(required = false) Integer shopId,
                                 @RequestParam(required = false) Integer aftersaleType,
                                 @RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) String sortField,
                                 @RequestParam(required = false) String sortOrder,
                                 @RequestParam(defaultValue = "1") Integer page,
                                 @RequestParam(defaultValue = "15") Integer size) {
        Page<Aftersales> p = new Page<>(page, size);
        var result = orderService.aftersaleList(p, null, status, shopId, aftersaleType, keyword, sortField, sortOrder);
        return R.ok(new TableDataInfo(result.getRecords(), result.getTotal()));
    }

    @RequiresPermissions("shop:aftersales:query")
    @GetMapping("/applyType")
    public R<Map<Integer, String>> applyType() {
        return R.ok(Map.of(1, "退货退款", 2, "换货", 3, "维修", 4, "其它", 5, "仅退款"));
    }

    @RequiresPermissions("shop:aftersales:query")
    @GetMapping("/returnGoodsStatus")
    public R<Map<Integer, String>> returnGoodsStatus() {
        return R.ok(Map.of(1, "审核中", 2, "审核通过", 3, "审核拒绝", 4, "待寄回", 5, "已寄回", 6, "已完成", 7, "已取消"));
    }

    @RequiresPermissions("shop:aftersales:query")
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestParam Integer id) {
        return R.ok(orderService.aftersaleDetail(id, null));
    }

    @RequiresPermissions("shop:aftersales:edit")
    @Log(title = "售后审核", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestParam Integer id, @RequestParam Integer status,
                             @RequestParam(required = false) String reply,
                             @RequestParam(required = false) BigDecimal refundAmount,
                             @RequestParam(required = false) String returnAddress) {
        if (status == null || (status != 2 && status != 3 && status != 4)) {
            return R.fail("审核结果参数错误");
        }
        if (status == 3 && (reply == null || reply.trim().isEmpty())) {
            return R.fail("审核拒绝时请填写拒绝说明");
        }
        if (status == 4 && (returnAddress == null || returnAddress.trim().isEmpty())) {
            return R.fail("要求寄回时请填写退货地址和联系方式");
        }
        if (refundAmount != null && refundAmount.compareTo(BigDecimal.ZERO) < 0) {
            return R.fail("退款金额不能小于 0");
        }
        boolean ok = orderService.auditAftersale(id, status, reply, refundAmount, returnAddress);
        return ok ? R.ok(true) : R.fail("售后不存在或当前状态不可审核");
    }

    @RequiresPermissions("shop:aftersales:edit")
    @Log(title = "售后确认收货", businessType = BusinessType.UPDATE)
    @PostMapping("/receive")
    public R<Boolean> receive(@RequestParam Integer id) {
        return orderService.receiveAftersale(id) ? R.ok(true) : R.fail("仅「已寄回」状态的售后单可确认收货");
    }

    @RequiresPermissions("shop:aftersales:edit")
    @Log(title = "售后反馈", businessType = BusinessType.UPDATE)
    @PostMapping("/record")
    public R<Boolean> record(@RequestParam Integer aftersale_id, @RequestParam(required = false) String log_info,
                             @RequestParam(required = false) String adminName,
                             @RequestParam(required = false) BigDecimal refundMoney,
                             @RequestParam(required = false) Integer refundType,
                             @RequestParam(required = false) String refundDesc) {
        if (log_info == null || log_info.trim().isEmpty()) return R.fail("处理记录不能为空");
        if (refundMoney != null && refundMoney.compareTo(BigDecimal.ZERO) < 0) {
            return R.fail("退款金额不能小于 0");
        }
        return R.ok(orderService.aftersaleRecord(aftersale_id, log_info.trim(), adminName, refundMoney, refundType, refundDesc));
    }

    @RequiresPermissions("shop:aftersales:edit")
    @Log(title = "售后完结", businessType = BusinessType.UPDATE)
    @PostMapping("/complete")
    public R<Boolean> complete(@RequestParam Integer id) {
        return orderService.completeAftersale(id, null) ? R.ok(true) : R.fail("售后已完结或已取消，不能重复完结");
    }
}
