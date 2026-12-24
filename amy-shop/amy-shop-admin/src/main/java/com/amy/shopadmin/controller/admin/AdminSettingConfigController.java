package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.ShopConfig;
import com.amy.shopadmin.mapper.ShopConfigMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 后台「设置 → 商城设置」配置读写，严格对齐 Tigshop：
 * adminapi/route/setting.php（config 组）、adminapi/controller/setting/Config.php 的
 * basicSettings / productSettings / shoppingSettings / saveBasic / saveProduct / saveShopping，
 * 以及 service/admin/setting/ConfigService.php 的 getConfigByBizCode / saveConfig。
 *
 * <p>配置项存 config 表的 biz_code → biz_val；读取按各页面的 $properties 白名单，
 * 并按 ConfigService::$type_config 对 int 字段转型；保存为 upsert（不存在则新增），
 * 对应原版 ConfigService::saveConfig 的语义。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/setting/config")
public class AdminSettingConfigController {

    private final ShopConfigMapper configMapper;

    /** 原版 Config::basicSettings 的 $properties（去掉重复项） */
    private static final List<String> BASIC_KEYS = List.of(
            "shopLogo", "shopName", "shopCompany", "shopCompanyTxt", "poweredBy", "poweredByLogo",
            "poweredByStatus", "kefuAddress", "shopIcpNo", "shopIcpNoUrl", "shop110No", "shop110Link",
            "shopRegClosed", "closeOrder", "defaultCopyright", "defaultTechSupport");

    /** 原版 Config::productSettings 的 $properties */
    private static final List<String> PRODUCT_KEYS = List.of(
            "dollarSign", "dollarSignCn", "snPrefix", "showSelledCount", "showMarketprice", "marketPriceRate");

    /** 原版 Config::shoppingSettings 的 $properties */
    private static final List<String> SHOPPING_KEYS = List.of(
            "childAreaNeedRegion", "integralName", "integralScale", "orderSendPoint", "integralPercent",
            "commentSendPoint", "showSendPoint", "useQiandaoPoint", "canInvoice", "invoiceAdded",
            "returnConsignee", "returnMobile", "returnAddress");

    /** ConfigService::$type_config 中这三组涉及的 int 字段，读取时转 Integer */
    private static final Set<String> INT_KEYS = Set.of(
            "shopCompany", "poweredBy", "poweredByStatus", "closeOrder", "shopRegClosed",
            "showSelledCount", "showMarketprice", "childAreaNeedRegion", "integralScale",
            "useQiandaoPoint", "canInvoice", "invoiceAdded", "showSendPoint");

    /** 商城设置读取权限（三个页面共用，对齐原版 configManage 目录） */
    private static final String QUERY = "shop:settingConfig:query";
    /** 商城设置保存权限（对齐原版 saveBasicManage 等子权限，三个页面共用） */
    private static final String EDIT = "shop:settingConfig:edit";

    @RequiresPermissions(QUERY)
    @GetMapping("/basicSettings")
    public R<Map<String, Object>> basicSettings() {
        return R.ok(read(BASIC_KEYS));
    }

    @RequiresPermissions(QUERY)
    @GetMapping("/productSettings")
    public R<Map<String, Object>> productSettings() {
        return R.ok(read(PRODUCT_KEYS));
    }

    @RequiresPermissions(QUERY)
    @GetMapping("/shoppingSettings")
    public R<Map<String, Object>> shoppingSettings() {
        return R.ok(read(SHOPPING_KEYS));
    }

    @RequiresPermissions(EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "商城基础信息", businessType = BusinessType.UPDATE)
    @PostMapping("/saveBasic")
    public R<Boolean> saveBasic(@RequestBody Map<String, Object> data) {
        // 原版 ConfigService::saveConfig 在 data 为空时抛 #data数据错误
        return save(data, BASIC_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    @RequiresPermissions(EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "商品设置", businessType = BusinessType.UPDATE)
    @PostMapping("/saveProduct")
    public R<Boolean> saveProduct(@RequestBody Map<String, Object> data) {
        // 原版 ConfigService::saveConfig 在 data 为空时抛 #data数据错误
        return save(data, PRODUCT_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    @RequiresPermissions(EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "交易设置", businessType = BusinessType.UPDATE)
    @PostMapping("/saveShopping")
    public R<Boolean> saveShopping(@RequestBody Map<String, Object> data) {
        // 原版 ConfigService::saveConfig 在 data 为空时抛 #data数据错误
        return save(data, SHOPPING_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    /** getConfigByBizCode + dealConfigData：只返回库中已有项，int 字段转型 */
    private Map<String, Object> read(List<String> keys) {
        List<ShopConfig> rows = configMapper.selectList(new LambdaQueryWrapper<ShopConfig>()
                .in(ShopConfig::getBizCode, keys).eq(ShopConfig::getIsDel, 0));
        Map<String, Object> result = new LinkedHashMap<>();
        for (ShopConfig row : rows) {
            String value = row.getBizVal();
            if (INT_KEYS.contains(row.getBizCode())) {
                result.put(row.getBizCode(), value == null ? 0 : toInt(value));
            } else {
                result.put(row.getBizCode(), value);
            }
        }
        return result;
    }

    /** saveConfig：按 biz_code upsert，仅接受当前页面的字段白名单 */
    protected boolean save(Map<String, Object> data, List<String> keys) {
        if (data == null || data.isEmpty()) return false;
        long now = Instant.now().getEpochSecond();
        for (String key : keys) {
            if (!data.containsKey(key)) continue;
            Object raw = data.get(key);
            String value = raw == null ? null : String.valueOf(raw);
            ShopConfig exist = configMapper.selectOne(new LambdaQueryWrapper<ShopConfig>()
                    .eq(ShopConfig::getBizCode, key).eq(ShopConfig::getIsDel, 0).last("limit 1"));
            if (exist == null) {
                ShopConfig row = new ShopConfig();
                row.setBizCode(key);
                row.setBizVal(value);
                row.setCreateTime(now);
                row.setIsDel(0);
                configMapper.insert(row);
            } else {
                configMapper.update(null, new LambdaUpdateWrapper<ShopConfig>()
                        .eq(ShopConfig::getId, exist.getId())
                        .set(ShopConfig::getBizVal, value)
                        .set(ShopConfig::getUpdateTime, now));
            }
        }
        return true;
    }

    /** PHP (int) 转型语义：非数字文本按前缀数字解析，无前缀为 0 */
    private static int toInt(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            StringBuilder digits = new StringBuilder();
            for (char c : value.trim().toCharArray()) {
                if (Character.isDigit(c)) digits.append(c);
                else break;
            }
            return digits.length() == 0 ? 0 : Integer.parseInt(digits.toString());
        }
    }
}
