package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.dto.CouponFormDTO;
import com.amy.shopadmin.domain.entity.Coupon;
import com.amy.shopadmin.domain.entity.Promotion;
import com.amy.shopadmin.domain.entity.UserRank;
import com.amy.shopadmin.mapper.CouponMapper;
import com.amy.shopadmin.mapper.PromotionMapper;
import com.amy.shopadmin.mapper.UserRankMapper;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台优惠券管理，对齐 Tigshop adminapi/route/promotion.php 的 promotion/coupon 组
 * + app/adminapi/controller/promotion/Coupon.php + app/service/admin/promotion/CouponService.php。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/coupon")
public class CouponController extends BaseController {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 原版 Coupon::updateField 的字段白名单，另兼容前端驼峰写法 */
    private static final Map<String, String> FIELD_COLUMNS = Map.of(
            "coupon_name", "coupon_name", "couponName", "coupon_name",
            "is_show", "is_show", "isShow", "is_show",
            "coupon_money", "coupon_money", "couponMoney", "coupon_money",
            "coupon_discount", "coupon_discount", "couponDiscount", "coupon_discount",
            "min_order_amount", "min_order_amount", "minOrderAmount", "min_order_amount");

    /** 排序列白名单：兼容原版下划线字段名与前端驼峰 dataIndex，防止 SQL 注入 */
    private static final Map<String, String> SORT_COLUMNS = Map.ofEntries(
            Map.entry("coupon_id", "coupon_id"), Map.entry("couponId", "coupon_id"),
            Map.entry("coupon_money", "coupon_money"), Map.entry("couponMoney", "coupon_money"),
            Map.entry("min_order_amount", "min_order_amount"), Map.entry("minOrderAmount", "min_order_amount"),
            Map.entry("is_show", "is_show"), Map.entry("isShow", "is_show"),
            Map.entry("add_time", "add_time"), Map.entry("addTime", "add_time"),
            Map.entry("use_start_date", "use_start_date"), Map.entry("useStartDate", "use_start_date"));

    private final CouponMapper mapper;
    private final PromotionMapper promotionMapper;
    private final UserRankMapper userRankMapper;

    /** 原版 list：keyword / page / size / sort_field / sort_order，附 shop_id 与 is_show 过滤 */
    @RequiresPermissions("shop:coupon:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(name = "is_show", required = false, defaultValue = "-1") Integer isShow,
                                 @RequestParam(name = "shop_id", required = false) Integer shopId,
                                 @RequestParam(required = false, defaultValue = "1") Integer page,
                                 @RequestParam(required = false, defaultValue = "15") Integer size,
                                 @RequestParam(name = "sort_field", required = false, defaultValue = "coupon_id") String sortField,
                                 @RequestParam(name = "sort_order", required = false, defaultValue = "desc") String sortOrder) {
        QueryWrapper<Coupon> q = new QueryWrapper<>();
        q.eq("is_delete", 0);
        if (StringUtils.hasText(keyword)) q.like("coupon_name", keyword.trim());
        if (isShow != null && isShow != -1) q.eq("is_show", isShow);
        if (shopId != null && shopId > -1) q.eq("shop_id", shopId);
        q.orderBy(true, "asc".equalsIgnoreCase(sortOrder), SORT_COLUMNS.getOrDefault(sortField, "coupon_id"));

        Page<Coupon> rp = mapper.selectPage(new Page<>(page, size), q);
        List<Map<String, Object>> rows = rp.getRecords().stream().map(this::toMap).toList();
        return R.ok(new TableDataInfo(rows, rp.getTotal()));
    }

    /** 原版 config：返回会员等级列表，供「领取客户限制」多选 */
    @RequiresPermissions("shop:coupon:list")
    @GetMapping("/config")
    public R<List<Map<String, Object>>> config() {
        List<Map<String, Object>> ranks = userRankMapper.selectList(null).stream()
                .map(r -> mapOf("rankId", r.getRankId(), "rankName", r.getRankName()))
                .toList();
        return R.ok(ranks);
    }

    /** 原版 detail：Model 的 JSON 字段与格式化日期由 toMap 还原 */
    @RequiresPermissions("shop:coupon:query")
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestParam Integer id) {
        Coupon coupon = mapper.selectById(id);
        if (coupon == null || Integer.valueOf(1).equals(coupon.getIsDelete())) return R.fail("优惠券不存在");
        return R.ok(toMap(coupon));
    }

    @RequiresPermissions("shop:coupon:add")
    @Log(title = "优惠券-create", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody CouponFormDTO form) {
        String error = validate(form);
        if (error != null) return R.fail(error);
        Coupon entity = toEntity(form, true);
        if (mapper.insert(entity) < 1) return R.fail("优惠券添加失败");
        syncPromotionOnCreate(entity);
        return R.ok(true);
    }

    @RequiresPermissions("shop:coupon:edit")
    @Log(title = "优惠券-update", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody CouponFormDTO form) {
        if (form.getCouponId() == null) return R.fail("#id错误");
        Coupon exists = mapper.selectById(form.getCouponId());
        if (exists == null || Integer.valueOf(1).equals(exists.getIsDelete())) return R.fail("优惠券不存在");
        String error = validate(form);
        if (error != null) return R.fail(error);
        Coupon entity = toEntity(form, false);
        entity.setCouponId(form.getCouponId());
        mapper.updateById(entity);
        Coupon saved = mapper.selectById(form.getCouponId());
        syncPromotionOnUpdate(saved);
        return R.ok(true);
    }

    /** 原版 updateField：字段白名单 + 无门槛时禁止改 min_order_amount + is_show 同步 promotion */
    @RequiresPermissions("shop:coupon:edit")
    @Log(title = "优惠券-updateField", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field, @RequestParam String val) {
        String column = FIELD_COLUMNS.get(field);
        if (column == null) return R.fail("#field 错误");
        Coupon exists = mapper.selectById(id);
        if (exists == null) return R.fail("该优惠券不存在");
        if ("min_order_amount".equals(column) && Integer.valueOf(2).equals(exists.getReduceType())) {
            return R.fail("无门槛时，不能修改订单金额限制");
        }
        Object value;
        try {
            value = ("coupon_name".equals(column)) ? val
                    : ("is_show".equals(column)) ? Integer.valueOf(val)
                    : new BigDecimal(val);
        } catch (Exception e) {
            return R.fail("参数格式错误");
        }
        mapper.update(null, new UpdateWrapper<Coupon>().eq("coupon_id", id).set(column, value));
        if ("is_show".equals(column)) {
            promotionMapper.update(null, new UpdateWrapper<Promotion>()
                    .eq("type", Promotion.TYPE_COUPON).eq("relation_id", id)
                    .set("is_available", value));
        }
        return R.ok(true);
    }

    /** 原版 del 为软删：coupon.is_delete=1 且 promotion.is_delete=1 */
    @RequiresPermissions("shop:coupon:remove")
    @Log(title = "优惠券-del", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        Coupon exists = mapper.selectById(id);
        if (exists == null) return R.fail("优惠券不存在");
        softDelete(id);
        return R.ok(true);
    }

    /** 原版 batch 仅支持 type=del，且要求事务 */
    @RequiresPermissions("shop:coupon:remove")
    @Log(title = "优惠券-batch", businessType = BusinessType.DELETE)
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam(required = false) List<Integer> ids,
                            @RequestParam(required = false, defaultValue = "del") String type) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        if (!"del".equals(type)) return R.fail("#type 错误");
        for (Integer id : ids) softDelete(id);
        return R.ok(true);
    }

    // ---------------- 对齐 CouponService 的内部逻辑 ----------------

    /** 原版 CouponValidate + check_discount */
    private static String validate(CouponFormDTO form) {
        String name = form.getCouponName();
        if (!StringUtils.hasText(name)) return "优惠券名称不能为空";
        if (name.length() > 100) return "优惠券名称最多100个字符";
        if (!Integer.valueOf(1).equals(form.getCouponType()) && form.getCouponDiscount() != null) {
            BigDecimal d = form.getCouponDiscount();
            if (d.scale() > 1 || d.compareTo(new BigDecimal("0.1")) < 0 || d.compareTo(new BigDecimal("9.9")) > 0) {
                return "请输入0.1-9.9之间的折扣（保留小数点后一位）";
            }
        }
        return null;
    }

    /** 原版 requestData + CouponService::dataJudge */
    private static Coupon toEntity(CouponFormDTO f, boolean create) {
        Coupon c = new Coupon();
        c.setCouponName(f.getCouponName() == null ? "" : f.getCouponName().trim());
        c.setCouponDesc(nvl(f.getCouponDesc(), ""));
        c.setCouponMoney(nvl(f.getCouponMoney(), BigDecimal.ZERO));
        c.setCouponType(nvl(f.getCouponType(), 1));
        // 原版 requestData：满减券 unset coupon_discount（新增落表默认 10.0，更新不动该列）
        c.setCouponDiscount(Integer.valueOf(1).equals(c.getCouponType())
                ? (create ? new BigDecimal("10.0") : null)
                : nvl(f.getCouponDiscount(), new BigDecimal("10.0")));
        c.setSendRange(nvl(f.getSendRange(), 0));
        c.setSendRangeData(toJson(f.getSendRangeData()));
        c.setMinOrderAmount(nvl(f.getMinOrderAmount(), BigDecimal.ZERO));
        c.setMaxOrderAmount(nvl(f.getMaxOrderAmount(), BigDecimal.ZERO));
        c.setSendType(nvl(f.getSendType(), 1));
        c.setIsShow(nvl(f.getIsShow(), 1));
        c.setIsGlobal(nvl(f.getIsGlobal(), 0));
        c.setIsNewUser(nvl(f.getIsNewUser(), 0));
        c.setEnabledClickGet(nvl(f.getEnabledClickGet(), 0));
        c.setLimitUserRank(toJson(f.getLimitUserRank()));
        c.setShopId(nvl(f.getShopId(), 0));
        c.setLimitNum(nvl(f.getLimitNum(), 0));
        c.setCouponUnit(nvl(f.getCouponUnit(), 1));
        c.setReduceType(nvl(f.getReduceType(), 1));
        c.setSendNum(nvl(f.getSendNum(), 1));
        c.setDelayDay(nvl(f.getDelayDay(), 0));
        c.setUseDay(nvl(f.getUseDay(), 0));
        // 已废弃字段：原版 requestData 不传，新增用表默认 0，更新不动
        c.setSendStartDate(create ? 0 : null);
        c.setSendEndDate(create ? 0 : null);

        // dataJudge：按用券时间方式二选一，无门槛时门槛置 0
        if (Integer.valueOf(0).equals(c.getSendType())) {
            c.setUseStartDate(0);
            c.setUseEndDate(0);
        } else {
            c.setDelayDay(0);
            c.setUseDay(0);
            c.setUseStartDate(toEpoch(f.getUseStartDate()));
            c.setUseEndDate(toEpoch(f.getUseEndDate()));
        }
        if (Integer.valueOf(2).equals(c.getReduceType())) c.setMinOrderAmount(BigDecimal.ZERO);

        if (create) {
            c.setCouponId(null);
            c.setIsDelete(0);
            c.setAddTime((int) (System.currentTimeMillis() / 1000));
        }
        return c;
    }

    /** 原版 createCoupon 中同步插入 promotion（TYPE_COUPON=2） */
    private void syncPromotionOnCreate(Coupon c) {
        Promotion p = new Promotion();
        p.setType(Promotion.TYPE_COUPON);
        p.setShopId(c.getShopId());
        p.setStartTime(Integer.valueOf(0).equals(c.getSendType()) ? 0 : nvl(c.getUseStartDate(), 0));
        p.setEndTime(Integer.valueOf(0).equals(c.getSendType()) ? 0 : nvl(c.getUseEndDate(), 0));
        p.setPromotionName(c.getCouponName());
        p.setRelationId(c.getCouponId());
        p.setRange(c.getSendRange());
        p.setRangeData(c.getSendRangeData());
        p.setIsAvailable(c.getIsShow());
        p.setIsDelete(0);
        p.setSkuIds("");
        promotionMapper.insert(p);
    }

    /** 原版 updateCoupon 中同步更新 promotion */
    private void syncPromotionOnUpdate(Coupon c) {
        promotionMapper.update(null, new UpdateWrapper<Promotion>()
                .eq("type", Promotion.TYPE_COUPON).eq("relation_id", c.getCouponId())
                .set("shop_id", c.getShopId())
                .set("start_time", Integer.valueOf(0).equals(c.getSendType()) ? 0 : nvl(c.getUseStartDate(), 0))
                .set("end_time", Integer.valueOf(0).equals(c.getSendType()) ? 0 : nvl(c.getUseEndDate(), 0))
                .set("promotion_name", c.getCouponName())
                .set("is_available", c.getIsShow())
                .set("`range`", c.getSendRange())
                .set("range_data", c.getSendRangeData()));
    }

    /** 原版 deleteCoupon：软删并同步 promotion */
    private void softDelete(Integer id) {
        mapper.update(null, new UpdateWrapper<Coupon>().eq("coupon_id", id).set("is_delete", 1));
        promotionMapper.update(null, new UpdateWrapper<Promotion>()
                .eq("type", Promotion.TYPE_COUPON).eq("relation_id", id).set("is_delete", 1));
    }

    // ---------------- 输出与工具 ----------------

    /** 对齐原版 Model 的 JSON 字段、时间 getter 与 Controller 的 timeText、Model 的 promotion_desc */
    private Map<String, Object> toMap(Coupon c) {
        String start = formatTime(c.getUseStartDate());
        String end = formatTime(c.getUseEndDate());
        Map<String, Object> m = mapOf(
                "couponId", c.getCouponId(),
                "couponName", c.getCouponName(),
                "couponDesc", c.getCouponDesc(),
                "couponType", c.getCouponType(),
                "couponMoney", c.getCouponMoney(),
                "couponDiscount", c.getCouponDiscount(),
                "minOrderAmount", c.getMinOrderAmount(),
                "maxOrderAmount", c.getMaxOrderAmount(),
                "couponUnit", c.getCouponUnit(),
                "reduceType", c.getReduceType(),
                "sendRange", c.getSendRange(),
                "sendRangeData", parseJsonArray(c.getSendRangeData()),
                "sendType", c.getSendType(),
                "useStartDate", start,
                "useEndDate", end,
                "delayDay", c.getDelayDay(),
                "useDay", c.getUseDay(),
                "sendNum", c.getSendNum(),
                "limitNum", c.getLimitNum(),
                "isShow", c.getIsShow(),
                "isGlobal", c.getIsGlobal(),
                "isNewUser", c.getIsNewUser(),
                "enabledClickGet", c.getEnabledClickGet(),
                "limitUserRank", parseJsonArray(c.getLimitUserRank()),
                "shopId", c.getShopId(),
                "addTime", formatTime(c.getAddTime()));
        m.put("timeText", start.isEmpty() && end.isEmpty() ? "长期有效" : start + " 至 " + end);
        m.put("promotionDesc", promotionDesc(c));
        return m;
    }

    private static String promotionDesc(Coupon c) {
        BigDecimal amount = nvl(c.getMinOrderAmount(), BigDecimal.ZERO);
        BigDecimal money = nvl(c.getCouponMoney(), BigDecimal.ZERO);
        BigDecimal discount = nvl(c.getCouponDiscount(), BigDecimal.ZERO);
        boolean full = !Integer.valueOf(2).equals(c.getReduceType());
        boolean moneyType = !Integer.valueOf(2).equals(c.getCouponType());
        if (full) return moneyType ? "满" + amount.stripTrailingZeros().toPlainString() + "元减" + money.stripTrailingZeros().toPlainString()
                : "满" + amount.stripTrailingZeros().toPlainString() + "元打" + discount.stripTrailingZeros().toPlainString() + "折";
        return moneyType ? "立减" + money.stripTrailingZeros().toPlainString()
                : "打" + discount.stripTrailingZeros().toPlainString() + "折";
    }

    private static String toJson(List<Integer> list) {
        if (list == null || list.isEmpty()) return "[]";
        try {
            return JSON.writeValueAsString(list);
        } catch (Exception e) {
            return "[]";
        }
    }

    private static List<Integer> parseJsonArray(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            List<Integer> list = JSON.readValue(json, new TypeReference<List<Integer>>() {});
            return list == null ? List.of() : list;
        } catch (Exception e) {
            return List.of();
        }
    }

    /** 原版 Time::format：0/空值返回空串，Controller 据此判断「长期有效」 */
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

    private static <T> T nvl(T v, T def) {
        return v == null ? def : v;
    }

    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }
}
