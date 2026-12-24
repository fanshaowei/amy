package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.common.security.utils.SecurityUtils;
import com.amy.shopadmin.domain.dto.OrderExportQueryDTO;
import com.amy.shopadmin.domain.entity.Order;
import com.amy.shopadmin.domain.entity.OrderLog;
import com.amy.shopadmin.service.IOrderService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** 后台订单管理：对齐 /order/order/*（发货·收货·改价·拆单·取消） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/order/order")
public class AdminOrderController extends BaseController {

    private final IOrderService orderService;

    @RequiresPermissions("shop:order:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) Integer userId,
                                 @RequestParam(required = false, defaultValue = "-1") Integer orderStatus,
                                 @RequestParam(required = false, defaultValue = "-1") Integer payStatus,
                                 @RequestParam(required = false, defaultValue = "-1") Integer shippingStatus,
                                 @RequestParam(required = false, defaultValue = "-1") Integer mark,
                                 @RequestParam(required = false) String mobile,
                                 @RequestParam(required = false) String address,
                                 @RequestParam(required = false) String email,
                                 @RequestParam(required = false) String payCode,
                                 @RequestParam(required = false) Integer logisticsId,
                                 @RequestParam(required = false) Integer shopId,
                                 @RequestParam(required = false) Integer vendorId,
                                 @RequestParam(required = false) Integer addStartTime,
                                 @RequestParam(required = false) Integer addEndTime,
                                 @RequestParam(required = false, defaultValue = "1") Integer page,
                                 @RequestParam(required = false, defaultValue = "15") Integer size,
                                 @RequestParam(required = false, defaultValue = "orderId") String sortField,
                                 @RequestParam(required = false, defaultValue = "desc") String sortOrder) {
        // orderStatus = -2 对应原版「已删除」标签页（is_del = 1）
        boolean deletedTab = orderStatus != null && orderStatus == -2;
        Integer statusFilter = orderStatus != null && orderStatus >= 0 ? orderStatus : null;
        Page<Order> p = new Page<>(page, size);
        var result = orderService.adminList(p, keyword, userId, statusFilter,
                payStatus >= 0 ? payStatus : null, shippingStatus >= 0 ? shippingStatus : null,
                mobile, address, email, payCode, logisticsId, mark >= 0 ? mark : null,
                shopId, vendorId, addStartTime, addEndTime, deletedTab ? 1 : 0, sortField, sortOrder);
        return R.ok(new TableDataInfo(result.getRecords(), result.getTotal()));
    }

    @RequiresPermissions("shop:order:edit")
    @Log(title = "订单标记", businessType = BusinessType.UPDATE)
    @PostMapping("/setMark")
    public R<Boolean> setMark(@RequestParam String ids, @RequestParam(defaultValue = "0") Integer mark) {
        return R.ok(orderService.setMark(ids, mark));
    }

    @RequiresPermissions("shop:order:query")
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestParam Integer id) {
        return R.ok(orderService.detail(id, null));
    }

    @RequiresPermissions("shop:order:deliver")
    @Log(title = "订单发货", businessType = BusinessType.UPDATE)
    @PostMapping("/deliver")
    public R<Boolean> deliver(@RequestParam Integer id,
                              @RequestParam(required = false, defaultValue = "1") Integer shippingMethod,
                              @RequestParam(required = false) Integer logisticsId,
                              @RequestParam(required = false) String trackingNo,
                              @RequestParam(required = false) String billRemark) {
        try { return R.ok(orderService.deliver(id, shippingMethod, logisticsId, trackingNo, billRemark)); }
        catch (IllegalStateException e) { return R.fail(e.getMessage()); }
    }

    @RequiresPermissions("shop:order:receipt")
    @Log(title = "确认收货", businessType = BusinessType.UPDATE)
    @PostMapping("/confirmReceipt")
    public R<Boolean> confirmReceipt(@RequestParam Integer id) {
        try { return R.ok(orderService.confirmReceipt(id, null)); }
        catch (IllegalStateException e) { return R.fail(e.getMessage()); }
    }

    @RequiresPermissions("shop:order:edit")
    @Log(title = "修改金额", businessType = BusinessType.UPDATE)
    @PostMapping("/modifyMoney")
    public R<Boolean> modifyMoney(@RequestParam Integer id,
                                  @RequestParam(required = false) BigDecimal shippingFee,
                                  @RequestParam(required = false) BigDecimal invoiceFee,
                                  @RequestParam(required = false) BigDecimal serviceFee,
                                  @RequestParam(required = false) BigDecimal discountAmount) {
        return R.ok(orderService.modifyMoney(id, shippingFee, invoiceFee, serviceFee, discountAmount));
    }

    @RequiresPermissions("shop:order:edit")
    @Log(title = "修改收货人", businessType = BusinessType.UPDATE)
    @PostMapping("/modifyConsignee")
    public R<Boolean> modifyConsignee(@RequestParam Integer id, @RequestParam String consignee,
                                      @RequestParam String mobile, @RequestParam String address) {
        return R.ok(orderService.modifyConsignee(id, consignee, mobile, address));
    }

    @RequiresPermissions("shop:order:edit")
    @Log(title = "修改配送", businessType = BusinessType.UPDATE)
    @PostMapping("/modifyShipping")
    public R<Boolean> modifyShipping(@RequestParam Integer id,
                                     @RequestParam(required = false) Integer logisticsId,
                                     @RequestParam(required = false) String trackingNo) {
        return R.ok(orderService.modifyShipping(id, logisticsId, trackingNo));
    }

    @RequiresPermissions("shop:order:edit")
    @Log(title = "取消订单", businessType = BusinessType.UPDATE)
    @PostMapping("/cancelOrder")
    public R<Boolean> cancelOrder(@RequestParam Integer id) {
        return R.ok(orderService.cancelOrder(id, null));
    }

    @RequiresPermissions("shop:order:remove")
    @Log(title = "删除订单", businessType = BusinessType.DELETE)
    @PostMapping("/delOrder")
    public R<Boolean> delOrder(@RequestParam Integer id) {
        return R.ok(orderService.delOrder(id, null));
    }

    @RequiresPermissions("shop:order:edit")
    @Log(title = "设置已支付", businessType = BusinessType.UPDATE)
    @PostMapping("/setPaid")
    public R<Boolean> setPaid(@RequestParam Integer id) {
        return R.ok(orderService.setPaid(id));
    }

    @RequiresPermissions("shop:order:edit")
    @Log(title = "设置已确认", businessType = BusinessType.UPDATE)
    @PostMapping("/setConfirm")
    public R<Boolean> setConfirm(@RequestParam Integer id) {
        return R.ok(orderService.setConfirm(id));
    }

    @RequiresPermissions("shop:order:edit")
    @Log(title = "商家备注", businessType = BusinessType.UPDATE)
    @PostMapping("/setAdminNote")
    public R<Boolean> setAdminNote(@RequestParam Integer id, @RequestParam String adminNote) {
        return R.ok(orderService.setAdminNote(id, adminNote));
    }

    @RequiresPermissions("shop:order:edit")
    @Log(title = "拆单", businessType = BusinessType.UPDATE)
    @PostMapping("/splitStoreOrder")
    public R<Boolean> splitStoreOrder(@RequestParam Integer id) {
        try { return R.ok(orderService.splitStoreOrder(id)); }
        catch (IllegalStateException e) { return R.fail(e.getMessage()); }
    }

    @RequiresPermissions("shop:order:query")
    @GetMapping("/orderLog/list")
    public R<TableDataInfo> orderLog(@RequestParam Integer orderId) {
        java.util.List<OrderLog> logs = orderService.logs(orderId);
        return R.ok(new TableDataInfo(logs, logs.size()));
    }

    // ============ 订单导出（对齐原版 /order/order/getExportItemList|exportItemInfo|saveExportItem|orderExport） ============

    /** 订单导出可选栏目 */
    @RequiresPermissions("shop:orderExport:list")
    @GetMapping("/getExportItemList")
    public R<Map<String, String>> getExportItemList() {
        return R.ok(orderService.getExportItemList());
    }

    /** 当前管理员已保存的导出栏目 */
    @RequiresPermissions("shop:orderExport:list")
    @GetMapping("/exportItemInfo")
    public R<Map<String, String>> exportItemInfo() {
        return R.ok(orderService.getExportItemInfo(SecurityUtils.getUsername()));
    }

    /** 保存当前管理员的导出栏目 */
    @RequiresPermissions("shop:orderExport:list")
    @PostMapping("/saveExportItem")
    public R<Boolean> saveExportItem(@RequestBody(required = false) Map<String, Object> body,
                                     @RequestParam(required = false) String exportItem) {
        Object raw = null;
        if (body != null) {
            if (body.containsKey("exportItem")) raw = body.get("exportItem");
            else if (body.containsKey("export_item")) raw = body.get("export_item");
        }
        if (raw == null) raw = exportItem;
        List<String> items = new ArrayList<>();
        if (raw instanceof Collection<?> col) {
            for (Object o : col) if (o != null) items.add(String.valueOf(o));
        } else if (raw != null) {
            for (String part : String.valueOf(raw).split(",")) {
                if (!part.trim().isEmpty()) items.add(part.trim());
            }
        }
        return orderService.saveExportItem(SecurityUtils.getUsername(), items) ? R.ok(true) : R.fail("保存失败");
    }

    /** 导出订单 Excel */
    @RequiresPermissions("shop:orderExport:list")
    @GetMapping("/orderExport")
    public ResponseEntity<?> orderExport(OrderExportQueryDTO query) throws IOException {
        try {
            byte[] bytes = orderService.orderExport(query);
            String fileName = "订单导出" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                    + String.format("%04d", new Random().nextInt(10000)) + ".xlsx";
            String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            headers.set(HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename=\"" + encoded + "\"; filename*=UTF-8''" + encoded);
            headers.setContentLength(bytes.length);
            return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
        } catch (IllegalArgumentException e) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("code", 500);
            err.put("msg", e.getMessage() == null ? "导出失败" : e.getMessage());
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(err);
        }
    }

    @RequiresPermissions("shop:order:query")
    @PostMapping("/orderLog/create")
    public R<Boolean> addLog(@RequestParam Integer orderId, @RequestParam String description) {
        Order o = orderService.getById(orderId);
        orderService.addLog(orderId, o == null ? "" : o.getOrderSn(), description, null, null,
                o == null ? null : o.getShopId());
        return R.ok(true);
    }
}
