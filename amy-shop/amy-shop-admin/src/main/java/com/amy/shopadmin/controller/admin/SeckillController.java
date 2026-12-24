package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.dto.SeckillFormDTO;
import com.amy.shopadmin.domain.dto.SeckillItemDTO;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.domain.entity.ProductSku;
import com.amy.shopadmin.domain.entity.Promotion;
import com.amy.shopadmin.domain.entity.Seckill;
import com.amy.shopadmin.domain.entity.SeckillItem;
import com.amy.shopadmin.mapper.ProductMapper;
import com.amy.shopadmin.mapper.ProductSkuMapper;
import com.amy.shopadmin.mapper.PromotionMapper;
import com.amy.shopadmin.mapper.SeckillItemMapper;
import com.amy.shopadmin.mapper.SeckillMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台限时秒杀，对齐 Tigshop adminapi/route/promotion.php 的 promotion/seckill 组
 * + app/adminapi/controller/promotion/Seckill.php + app/service/admin/promotion/SeckillService.php
 * + app/model/promotion/Seckill.php（时间格式化与 status_name）。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/seckill")
public class SeckillController extends BaseController {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 排序列白名单：兼容原版下划线字段名与前端驼峰 dataIndex，防止 SQL 注入 */
    private static final Map<String, String> SORT_COLUMNS = Map.ofEntries(
            Map.entry("seckill_id", "seckill_id"), Map.entry("seckillId", "seckill_id"),
            Map.entry("seckill_name", "seckill_name"), Map.entry("seckillName", "seckill_name"),
            Map.entry("seckill_start_time", "seckill_start_time"), Map.entry("seckillStartTime", "seckill_start_time"),
            Map.entry("seckill_end_time", "seckill_end_time"), Map.entry("seckillEndTime", "seckill_end_time"));

    private final SeckillMapper mapper;
    private final SeckillItemMapper itemMapper;
    private final PromotionMapper promotionMapper;
    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;

    /** 原版 list：keyword / page / size / sort_field / sort_order，附 shop_id 过滤；with(product) + append(status_name) */
    @RequiresPermissions("shop:seckill:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(name = "shop_id", required = false) Integer shopId,
                                 @RequestParam(required = false, defaultValue = "1") Integer page,
                                 @RequestParam(required = false, defaultValue = "15") Integer size,
                                 @RequestParam(name = "sort_field", required = false, defaultValue = "seckill_id") String sortField,
                                 @RequestParam(name = "sort_order", required = false, defaultValue = "desc") String sortOrder) {
        QueryWrapper<Seckill> q = new QueryWrapper<>();
        if (StringUtils.hasText(keyword)) q.like("seckill_name", keyword.trim());
        if (shopId != null && shopId > -1) q.eq("shop_id", shopId);
        q.orderBy(true, "asc".equalsIgnoreCase(sortOrder), SORT_COLUMNS.getOrDefault(sortField, "seckill_id"));
        Page<Seckill> rp = mapper.selectPage(new Page<>(page, size), q);
        List<Map<String, Object>> rows = rp.getRecords().stream().map(this::toMap).toList();
        return R.ok(new TableDataInfo(rows, rp.getTotal()));
    }

    /** 原版 listForDecorate：装修用秒杀商品列表（un_started=1 取未开始，否则取进行中） */
    @RequiresPermissions("shop:seckill:list")
    @GetMapping("/listForDecorate")
    public R<List<Map<String, Object>>> listForDecorate(@RequestParam(required = false, defaultValue = "1") Integer page,
                                                        @RequestParam(required = false, defaultValue = "15") Integer size,
                                                        @RequestParam(name = "un_started", required = false) Integer unStarted) {
        int now = now();
        QueryWrapper<Seckill> q = new QueryWrapper<>();
        if (unStarted != null && unStarted == 1) q.gt("seckill_start_time", now);
        else q.lt("seckill_start_time", now).gt("seckill_end_time", now);
        q.orderByAsc("seckill_start_time");
        Page<Seckill> rp = mapper.selectPage(new Page<>(page, size), q);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Seckill s : rp.getRecords()) {
            Map<String, Object> m = toMap(s);
            Product p = productMapper.selectById(s.getProductId());
            m.put("productId", s.getProductId());
            m.put("seckillLimitNum", s.getSeckillLimitNum());
            m.put("productName", p == null ? "" : p.getProductName());
            m.put("picThumb", p == null ? "" : p.getPicThumb());
            m.put("productPrice", p == null ? BigDecimal.ZERO : p.getProductPrice());
            m.put("productStock", p == null ? 0 : p.getProductStock());
            List<SeckillItem> items = itemMapper.selectList(new QueryWrapper<SeckillItem>().eq("seckill_id", s.getSeckillId()));
            int stock = items.stream().mapToInt(i -> nvl(i.getSeckillStock(), 0)).sum();
            int sales = items.stream().mapToInt(i -> nvl(i.getSeckillSales(), 0)).sum();
            m.put("seckillStock", stock);
            m.put("seckillSales", sales);
            rows.add(m);
        }
        return R.ok(rows);
    }

    /** 原版 detail：Seckill::with(['seckill_item','product'])，seckill_item 关联 product_sku / product */
    @RequiresPermissions("shop:seckill:query")
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestParam Integer id) {
        Seckill s = mapper.selectById(id);
        if (s == null) return R.fail("秒杀活动不存在");
        return R.ok(toFormMap(s));
    }

    /** 原版 create：SeckillValidate + getSeckillJudge + 同步 seckill_item / promotion */
    @RequiresPermissions("shop:seckill:add")
    @Log(title = "限时秒杀-create", businessType = BusinessType.INSERT)
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody SeckillFormDTO form) {
        String error = validate(form);
        if (error != null) return R.fail(error);
        Seckill entity;
        try {
            entity = judge(form, 0);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
        if (mapper.insert(entity) < 1) return R.fail("秒杀活动添加失败");
        List<SeckillItemDTO> items = effectiveItems(form);
        for (SeckillItemDTO it : items) {
            SeckillItem row = new SeckillItem();
            row.setSeckillId(entity.getSeckillId());
            row.setProductId(entity.getProductId());
            row.setSkuId(nvl(it.getSkuId(), 0));
            row.setSeckillPrice(nvl(it.getSeckillPrice(), BigDecimal.ZERO));
            row.setSeckillStock(nvl(it.getSeckillStock(), 0));
            row.setSeckillSales(0);
            row.setSeckillStartTime(entity.getSeckillStartTime());
            row.setSeckillEndTime(entity.getSeckillEndTime());
            itemMapper.insert(row);
        }
        Promotion p = new Promotion();
        p.setType(Promotion.TYPE_SECKILL);
        p.setShopId(entity.getShopId());
        p.setStartTime(entity.getSeckillStartTime());
        p.setEndTime(entity.getSeckillEndTime());
        p.setPromotionName(entity.getSeckillName());
        p.setRelationId(entity.getSeckillId());
        p.setRange(3);
        p.setRangeData(toJson(List.of(entity.getProductId())));
        p.setSkuIds(toJson(items.stream().map(i -> nvl(i.getSkuId(), 0)).toList()));
        p.setIsAvailable(1);
        p.setIsDelete(0);
        promotionMapper.insert(p);
        return R.ok(true);
    }

    /** 原版 update：只改活动主表、item 的冗余时间、promotion，不重建秒杀商品 */
    @RequiresPermissions("shop:seckill:edit")
    @Log(title = "限时秒杀-update", businessType = BusinessType.UPDATE)
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody SeckillFormDTO form,
                             @RequestParam(required = false) Integer id) {
        Integer sid = id != null ? id : form.resolveId();
        if (sid == null || sid <= 0) return R.fail("#id错误");
        if (mapper.selectById(sid) == null) return R.fail("秒杀活动不存在");
        String error = validate(form);
        if (error != null) return R.fail(error);
        Seckill entity;
        try {
            entity = judge(form, sid);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
        entity.setSeckillId(sid);
        if (mapper.updateById(entity) < 1) return R.fail("秒杀活动更新失败");
        itemMapper.update(null, new UpdateWrapper<SeckillItem>().eq("seckill_id", sid)
                .set("seckill_start_time", entity.getSeckillStartTime())
                .set("seckill_end_time", entity.getSeckillEndTime()));
        promotionMapper.update(null, new UpdateWrapper<Promotion>()
                .eq("type", Promotion.TYPE_SECKILL).eq("relation_id", sid)
                .set("shop_id", entity.getShopId())
                .set("start_time", entity.getSeckillStartTime())
                .set("end_time", entity.getSeckillEndTime())
                .set("promotion_name", entity.getSeckillName()));
        return R.ok(true);
    }

    /** 原版 deleteSeckill：事务删除活动、活动商品、promotion */
    @RequiresPermissions("shop:seckill:remove")
    @Log(title = "限时秒杀-del", businessType = BusinessType.DELETE)
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        if (id == null || id <= 0) return R.fail("#id错误");
        deleteCascade(id);
        return R.ok(true);
    }

    /** 原版 batch 仅支持 type=del，且要求事务 */
    @RequiresPermissions("shop:seckill:remove")
    @Log(title = "限时秒杀-batch", businessType = BusinessType.DELETE)
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam(required = false) List<Integer> ids,
                            @RequestParam(required = false, defaultValue = "del") String type) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        if (!"del".equals(type)) return R.fail("#type 错误");
        for (Integer id : ids) deleteCascade(id);
        return R.ok(true);
    }

    // ---------------- 对齐 SeckillService 的内部逻辑 ----------------

    /** 原版 SeckillValidate：名称必填，最长 100 字符 */
    private static String validate(SeckillFormDTO form) {
        String name = form.getSeckillName();
        if (!StringUtils.hasText(name)) return "秒杀活动名称不能为空";
        if (name.length() > 100) return "秒杀活动名称最多100个字符";
        return null;
    }

    /**
     * 原版 getSeckillJudge：时间串转 Unix 秒、同商品活动时间冲突检测、
     * 参加秒杀商品非空、秒杀库存不超过商品库存。
     */
    private Seckill judge(SeckillFormDTO form, int seckillId) {
        List<SeckillItemDTO> items = effectiveItems(form);
        if (items.isEmpty()) throw new IllegalArgumentException("请选择参加秒杀的商品");
        Seckill s = new Seckill();
        s.setSeckillName(form.getSeckillName().trim());
        s.setSeckillStartTime(toEpoch(form.getSeckillStartTime()));
        s.setSeckillEndTime(toEpoch(form.getSeckillEndTime()));
        s.setSeckillLimitNum(nvl(form.getSeckillLimitNum(), 0));
        s.setProductId(nvl(form.getProductId(), 0));
        s.setShopId(nvl(form.getShopId(), 0));
        if (checkActivityIsExist(s.getProductId(), s.getSeckillStartTime(), s.getSeckillEndTime(), seckillId)) {
            throw new IllegalArgumentException("当前时间内已存在秒杀活动");
        }
        for (SeckillItemDTO it : items) {
            int stock = getProductStock(s.getProductId(), nvl(it.getSkuId(), 0));
            if (nvl(it.getSeckillStock(), 0) > stock) {
                throw new IllegalArgumentException("商品库存不足，无法添加");
            }
        }
        return s;
    }

    /** 只保留 seconds_seckill=1 的项，对齐原版 createSeckill 的循环 */
    private static List<SeckillItemDTO> effectiveItems(SeckillFormDTO form) {
        if (form.getSeckillItem() == null) return List.of();
        return form.getSeckillItem().stream()
                .filter(i -> i != null && Integer.valueOf(1).equals(i.getSecondsSeckill()))
                .toList();
    }

    /** 原版 checkActivityIsExist：同商品、时间区间重叠、排除当前活动 */
    private boolean checkActivityIsExist(Integer productId, Integer start, Integer end, int seckillId) {
        QueryWrapper<SeckillItem> q = new QueryWrapper<SeckillItem>()
                .eq("product_id", productId)
                .le("seckill_start_time", end)
                .ge("seckill_end_time", start)
                .ne("seckill_id", seckillId);
        return itemMapper.selectCount(q) > 0;
    }

    /** 原版 ProductService::getProductStock */
    private int getProductStock(Integer productId, Integer skuId) {
        if (skuId == null || skuId == 0) {
            Product p = productMapper.selectById(productId);
            return p == null || p.getProductStock() == null ? 0 : p.getProductStock();
        }
        ProductSku sku = productSkuMapper.selectOne(new QueryWrapper<ProductSku>()
                .eq("product_id", productId).eq("sku_id", skuId).last("limit 1"));
        return sku == null || sku.getSkuStock() == null ? 0 : sku.getSkuStock();
    }

    private void deleteCascade(Integer id) {
        mapper.deleteById(id);
        itemMapper.delete(new QueryWrapper<SeckillItem>().eq("seckill_id", id));
        promotionMapper.delete(new QueryWrapper<Promotion>()
                .eq("type", Promotion.TYPE_SECKILL).eq("relation_id", id));
    }

    // ---------------- 输出与工具 ----------------

    /** 对齐 Seckill 模型的时间 getter、status_name 与 product 关联 bind */
    private Map<String, Object> toMap(Seckill s) {
        Product p = productMapper.selectById(s.getProductId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("seckillId", s.getSeckillId());
        m.put("seckillName", s.getSeckillName());
        m.put("seckillStartTime", formatTime(s.getSeckillStartTime()));
        m.put("seckillEndTime", formatTime(s.getSeckillEndTime()));
        m.put("seckillLimitNum", s.getSeckillLimitNum());
        m.put("productId", s.getProductId());
        m.put("productName", p == null ? "" : p.getProductName());
        m.put("picThumb", p == null ? "" : p.getPicThumb());
        m.put("shopId", s.getShopId());
        m.put("statusName", statusName(s));
        return m;
    }

    /** 对齐 getDetail：with(seckill_item) 且 item 关联 product_sku / product */
    private Map<String, Object> toFormMap(Seckill s) {
        Map<String, Object> m = toMap(s);
        Product p = productMapper.selectById(s.getProductId());
        List<SeckillItem> rows = itemMapper.selectList(new QueryWrapper<SeckillItem>()
                .eq("seckill_id", s.getSeckillId()).orderByAsc("rec_id"));
        List<Map<String, Object>> items = new ArrayList<>();
        for (SeckillItem it : rows) {
            ProductSku sku = (it.getSkuId() != null && it.getSkuId() > 0)
                    ? productSkuMapper.selectById(it.getSkuId()) : null;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("skuId", nvl(it.getSkuId(), 0));
            row.put("productId", it.getProductId());
            row.put("picThumb", p == null ? "" : p.getPicThumb());
            row.put("productName", p == null ? "" : p.getProductName());
            row.put("skuValue", sku == null ? "" : sku.getSkuValue());
            row.put("skuData", parseSkuData(sku == null ? null : sku.getSkuData()));
            row.put("skuSn", sku == null ? "" : sku.getSkuSn());
            row.put("skuTsn", sku == null ? "" : sku.getSkuTsn());
            row.put("skuPrice", sku == null ? null : sku.getSkuPrice());
            row.put("skuStock", sku == null ? null : sku.getSkuStock());
            row.put("productPrice", p == null ? null : p.getProductPrice());
            row.put("productStock", p == null ? null : p.getProductStock());
            row.put("seckillPrice", it.getSeckillPrice());
            row.put("seckillStock", it.getSeckillStock());
            row.put("seckillSales", it.getSeckillSales());
            row.put("secondsSeckill", 1);
            row.put("tipValue", "已参加");
            items.add(row);
        }
        m.put("seckillItem", items);
        return m;
    }

    /** 原版 STATUS_NAME：未开始 / 进行中 / 已结束，无时间返回 "--" */
    private static String statusName(Seckill s) {
        Integer start = s.getSeckillStartTime();
        Integer end = s.getSeckillEndTime();
        if ((start == null || start == 0) && (end == null || end == 0)) return "--";
        int now = now();
        if (now < nvl(start, 0)) return "未开始";
        if (now > nvl(end, 0)) return "已结束";
        return "进行中";
    }

    private static int now() {
        return (int) (System.currentTimeMillis() / 1000);
    }

    private static String formatTime(Integer seconds) {
        if (seconds == null || seconds <= 0) return "";
        return DF.format(LocalDateTime.ofInstant(Instant.ofEpochSecond(seconds), ZoneId.systemDefault()));
    }

    private static Integer toEpoch(String time) {
        if (!StringUtils.hasText(time)) return 0;
        try {
            return (int) LocalDateTime.parse(time, DF).atZone(ZoneId.systemDefault()).toEpochSecond();
        } catch (Exception e) {
            return 0;
        }
    }

    private static String toJson(List<Integer> list) {
        try {
            return JSON.writeValueAsString(list == null ? List.of() : list);
        } catch (Exception e) {
            return "[]";
        }
    }

    private static List<Map<String, Object>> parseSkuData(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            List<Map<String, Object>> list = JSON.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
            return list == null ? List.of() : list;
        } catch (Exception e) {
            return List.of();
        }
    }

    private static <T> T nvl(T v, T def) {
        return v == null ? def : v;
    }
}
