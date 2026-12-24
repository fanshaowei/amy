package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.domain.entity.ProductInventoryLog;
import com.amy.shopadmin.mapper.ProductInventoryLogMapper;
import com.amy.shopadmin.mapper.ProductMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 后台商品库存日志（只读，对齐 Tigshop ProductInventoryLog::list + ProductInventoryLogService） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/productInventoryLog")
public class ProductInventoryLogController extends BaseController {

    /** 排序字段白名单：兼容原版下划线字段名与前端驼峰 dataIndex，防止 SQL 注入 */
    private static final Map<String, String> SORT_COLUMNS = Map.of(
            "log_id", "log_id", "logId", "log_id",
            "old_number", "old_number", "oldNumber", "old_number",
            "number", "number",
            "change_number", "change_number", "changeNumber", "change_number",
            "add_time", "add_time", "addTime", "add_time");

    private final ProductInventoryLogMapper mapper;
    private final ProductMapper productMapper;

    @RequiresPermissions("shop:productInventoryLog:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false, defaultValue = "0") Integer type,
                                 @RequestParam(required = false, defaultValue = "1") Integer page,
                                 @RequestParam(required = false, defaultValue = "15") Integer size,
                                 @RequestParam(name = "sort_field", required = false, defaultValue = "log_id") String sortField,
                                 @RequestParam(name = "sort_order", required = false, defaultValue = "desc") String sortOrder,
                                 @RequestParam(required = false) Integer productId,
                                 @RequestParam(required = false) Integer shopId) {
        QueryWrapper<ProductInventoryLog> q = new QueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            // 原版 scopeProductName：hasWhere('product', product_name like %keyword%)
            List<Integer> ids = productMapper.selectList(Wrappers.<Product>lambdaQuery()
                            .like(Product::getProductName, keyword.trim()))
                    .stream().map(Product::getProductId).toList();
            if (ids.isEmpty()) return R.ok(new TableDataInfo(List.of(), 0));
            q.in("product_id", ids);
        }
        if (type != null && type > 0) q.eq("type", type);
        if (productId != null) q.eq("product_id", productId);
        if (shopId != null) q.eq("shop_id", shopId);
        // 原版默认 sort_field=log_id、sort_order=desc；非法字段回退 log_id
        q.orderBy(true, "asc".equalsIgnoreCase(sortOrder), SORT_COLUMNS.getOrDefault(sortField, "log_id"));

        Page<ProductInventoryLog> rp = mapper.selectPage(new Page<>(page, size), q);
        // 原版 with(["product"])->bind(["product_name"])：关联商品名称
        List<Integer> pids = rp.getRecords().stream().map(ProductInventoryLog::getProductId).distinct().toList();
        Map<Integer, String> names = new HashMap<>();
        if (!pids.isEmpty()) {
            productMapper.selectList(Wrappers.<Product>lambdaQuery().in(Product::getProductId, pids))
                    .forEach(p -> names.put(p.getProductId(), p.getProductName()));
        }
        List<Map<String, Object>> rows = rp.getRecords().stream()
                .map(log -> mapOf(
                        "logId", log.getLogId(),
                        "productId", log.getProductId(),
                        "specId", log.getSpecId(),
                        "productName", names.getOrDefault(log.getProductId(), ""),
                        "oldNumber", log.getOldNumber(),
                        "number", log.getNumber(),
                        "changeNumber", log.getChangeNumber(),
                        "type", log.getType(),
                        "desc", log.getChangeDesc(),
                        "addTime", formatTime(log.getAddTime()),
                        "shopId", log.getShopId()))
                .toList();
        return R.ok(new TableDataInfo(rows, rp.getTotal()));
    }

    /** 原版 Model::getAddTimeAttr 用 Time::format 输出 yyyy-MM-dd HH:mm:ss 字符串 */
    private static String formatTime(Integer seconds) {
        if (seconds == null || seconds <= 0) return "-";
        return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                .format(LocalDateTime.ofInstant(Instant.ofEpochSecond(seconds), ZoneId.systemDefault()));
    }

    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }
}
