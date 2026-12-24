package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.dto.RechargeSettingFormDTO;
import com.amy.shopadmin.domain.entity.RechargeSetting;
import com.amy.shopadmin.mapper.RechargeSettingMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台余额充值设置，对齐 Tigshop adminapi/route/promotion.php 的 promotion/rechargeSetting 组
 * + app/adminapi/controller/promotion/RechargeSetting.php + app/service/admin/promotion/RechargeSettingService.php。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/rechargeSetting")
public class RechargeSettingController extends BaseController {

    /** 原版 updateField 的字段白名单，另兼容前端驼峰写法 */
    private static final Map<String, String> FIELD_COLUMNS = Map.of(
            "sort_order", "sort_order", "sortOrder", "sort_order",
            "is_show", "is_show", "isShow", "is_show",
            "money", "money",
            "discount_money", "discount_money", "discountMoney", "discount_money");

    /** 排序列白名单：兼容原版下划线字段名与前端驼峰 dataIndex，防止 SQL 注入 */
    private static final Map<String, String> SORT_COLUMNS = Map.ofEntries(
            Map.entry("recharge_id", "recharge_id"), Map.entry("rechargeId", "recharge_id"),
            Map.entry("money", "money"),
            Map.entry("discount_money", "discount_money"), Map.entry("discountMoney", "discount_money"),
            Map.entry("sort_order", "sort_order"), Map.entry("sortOrder", "sort_order"),
            Map.entry("is_show", "is_show"), Map.entry("isShow", "is_show"));

    private final RechargeSettingMapper mapper;

    /** 原版 list：page / size / sort_field / sort_order，默认 recharge_id desc */
    @RequiresPermissions("shop:rechargeSetting:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false, defaultValue = "1") Integer page,
                                 @RequestParam(required = false, defaultValue = "15") Integer size,
                                 @RequestParam(name = "sort_field", required = false, defaultValue = "recharge_id") String sortField,
                                 @RequestParam(name = "sort_order", required = false, defaultValue = "desc") String sortOrder) {
        QueryWrapper<RechargeSetting> q = new QueryWrapper<>();
        q.orderBy(true, "asc".equalsIgnoreCase(sortOrder), SORT_COLUMNS.getOrDefault(sortField, "recharge_id"));
        Page<RechargeSetting> rp = mapper.selectPage(new Page<>(page, size), q);
        List<Map<String, Object>> rows = rp.getRecords().stream().map(this::toMap).toList();
        return R.ok(new TableDataInfo(rows, rp.getTotal()));
    }

    /** 原版 detail：不存在时抛「余额充值不存在」 */
    @RequiresPermissions("shop:rechargeSetting:query")
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestParam Integer id) {
        RechargeSetting item = mapper.selectById(id);
        if (item == null) return R.fail("余额充值不存在");
        return R.ok(toMap(item));
    }

    /** 原版 create：money / discount_money / is_show / sort_order(默认 50) */
    @RequiresPermissions("shop:rechargeSetting:add")
    @Log(title = "余额充值-create", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody RechargeSettingFormDTO form) {
        String error = validate(form);
        if (error != null) return R.fail(error);
        RechargeSetting entity = toEntity(form);
        if (mapper.insert(entity) < 1) return R.fail("余额充值添加失败");
        return R.ok(true);
    }

    /** 原版 update：id 取自请求参数，字段同上 */
    @RequiresPermissions("shop:rechargeSetting:edit")
    @Log(title = "余额充值-update", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody RechargeSettingFormDTO form,
                             @RequestParam(required = false) Integer id) {
        Integer rid = id != null ? id : form.resolveId();
        if (rid == null || rid <= 0) return R.fail("#id错误");
        if (mapper.selectById(rid) == null) return R.fail("余额充值不存在");
        String error = validate(form);
        if (error != null) return R.fail(error);
        RechargeSetting entity = toEntity(form);
        entity.setRechargeId(rid);
        if (mapper.updateById(entity) < 1) return R.fail("余额充值更新失败");
        return R.ok(true);
    }

    /** 原版 updateField：字段白名单 + val */
    @RequiresPermissions("shop:rechargeSetting:edit")
    @Log(title = "余额充值-updateField", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field, @RequestParam String val) {
        String column = FIELD_COLUMNS.get(field);
        if (column == null) return R.fail("#field 错误");
        if (mapper.selectById(id) == null) return R.fail("余额充值不存在");
        Object value;
        try {
            value = ("sort_order".equals(column) || "is_show".equals(column))
                    ? Integer.valueOf(val) : new BigDecimal(val);
        } catch (Exception e) {
            return R.fail("参数格式错误");
        }
        if (("money".equals(column) || "discount_money".equals(column))
                && ((BigDecimal) value).signum() <= 0) {
            return R.fail("金额不能为0或者为空！");
        }
        mapper.update(null, new UpdateWrapper<RechargeSetting>().eq("recharge_id", id).set(column, value));
        return R.ok(true);
    }

    /** 原版 del 为物理删除 */
    @RequiresPermissions("shop:rechargeSetting:remove")
    @Log(title = "余额充值-del", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        if (id == null || id <= 0) return R.fail("#id错误");
        mapper.deleteById(id);
        return R.ok(true);
    }

    /** 原版 batch 仅支持 type=del，且要求事务 */
    @RequiresPermissions("shop:rechargeSetting:remove")
    @Log(title = "余额充值-batch", businessType = BusinessType.DELETE)
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam(required = false) List<Integer> ids,
                            @RequestParam(required = false, defaultValue = "del") String type) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        if (!"del".equals(type)) return R.fail("#type 错误");
        mapper.deleteBatchIds(ids);
        return R.ok(true);
    }

    // ---------------- 内部逻辑 ----------------

    /** 对齐原版 Info.vue 的 validateMoney：金额不能为 0 / 空 / 负数 */
    private static String validate(RechargeSettingFormDTO form) {
        if (form.getMoney() == null || form.getMoney().signum() <= 0) return "金额不能为0或者为空！";
        if (form.getDiscountMoney() != null && form.getDiscountMoney().signum() < 0) return "金额必须大于0！";
        return null;
    }

    private static RechargeSetting toEntity(RechargeSettingFormDTO f) {
        RechargeSetting e = new RechargeSetting();
        e.setMoney(f.getMoney());
        e.setDiscountMoney(f.getDiscountMoney() == null ? BigDecimal.ZERO : f.getDiscountMoney());
        e.setIsShow(f.getIsShow() == null ? 1 : f.getIsShow());
        e.setSortOrder(f.getSortOrder() == null ? 50 : f.getSortOrder());
        return e;
    }

    /** 对齐原版输出（PHP camelCase）：rechargeId / money / discountMoney / isShow / sortOrder */
    private Map<String, Object> toMap(RechargeSetting r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rechargeId", r.getRechargeId());
        m.put("money", r.getMoney());
        m.put("discountMoney", r.getDiscountMoney());
        m.put("isShow", r.getIsShow());
        m.put("sortOrder", r.getSortOrder());
        return m;
    }
}
