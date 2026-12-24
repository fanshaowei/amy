package com.amy.shopadmin.common;

import com.amy.shopadmin.domain.entity.Region;
import com.amy.shopadmin.domain.entity.ShopConfig;
import com.amy.shopadmin.mapper.RegionMapper;
import com.amy.shopadmin.mapper.ShopConfigMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 配置项存取公共语义，严格对齐 Tigshop php/app/service/admin/setting/ConfigService.php：
 * getConfigByBizCode / dealConfigData / fuzzyConfig / dealFuzzyConfigData / saveConfig。
 *
 * <p>配置项统一存 amy_shop.config 的 biz_code → biz_val（is_del=0）；
 * 读取按各接口的 $properties 白名单，int 字段按 $type_config 转型；
 * 敏感字段按 $fuzzyFields 居中打码，保存时如果值仍是打码串则还原库中原文，避免把 ****** 写进库。
 */
@Component
@RequiredArgsConstructor
public class ShopConfigStore {

    private final ShopConfigMapper configMapper;
    private final RegionMapper regionMapper;

    /** ConfigService::$type_config 中值为 int 的全部字段（用于 dealConfigData） */
    private static final Set<String> INT_KEYS = Set.of(
            "personApplyEnabled", "merchantApplyNeedCheck", "shopProductNeedCheck", "childAreaNeedRegion",
            "integralScale", "invoiceAdded", "useQiandaoPoint", "showSendPoint", "canInvoice", "closeOrder",
            "shopRegClosed", "autoRedirect", "isOpenMobileAreaCode", "type", "isIdentity", "isEnquiry",
            "smsNote", "isOpenPscws", "showCatLevel", "wechatOauth", "storageType", "langOn", "langType",
            "orderPayEmail", "sendServiceEmail", "sendShipEmail", "showSelledCount", "showMarketprice",
            "kefuType", "kefuYzfType", "kefuCodeBlank", "deCopyright", "poweredByStatus", "versionInfoHidden",
            "useSurplus", "usePoints", "useCoupon", "useWechat", "wechatMchidType", "useAlipay",
            "useYabanpay", "useYabanpayWechat", "useYabanpayAlipay", "useOffline", "usePaypal", "useYunpay",
            "openWechatRegister", "wechatRegisterBindPhone", "openWechatOauth", "autoReturnGoods",
            "mailService", "smtpSsl", "isEnterprise", "facebookLoginOn", "googleLoginOn",
            "productCategoryDecorateType", "sendConfirmEmail", "wechatPayCheckType", "poweredBy",
            "shopCompany", "uploadMaxSize", "wechatPayPlatformCertificate", "defaultCountry",
            "openEmailRegister", "termsOfServiceShow", "privacyPolicyShow", "afterSalesServiceShow",
            "vendorProductNeedCheck", "vendorMaxSubAdministrator", "vendorSetPriceType",
            "vendorSetPriceAutoType", "isChangeOrderStatus", "autoDeliveryDays", "autoReturnGoodsDays",
            "afterSalesLimitDays", "autoCancelOrderMinute", "isPlatformCancelPaidOrder",
            "isPlatformCancelDeliverOrder", "isShopCancelDeliverOrder", "billingNode", "collectionNode",
            "collectionMethod", "splitPaymentMethod", "withdrawalEnabled");

    /** ConfigService::$fuzzyFields（去重后），读取时打码、保存时还原 */
    private static final Set<String> FUZZY_FIELDS = Set.of(
            "smsKeySecret", "wechatMiniProgramSecret", "wechatAppSecret", "wechatPayKey",
            "wechatPayAppSecret", "storageOssAccessKeySecret", "storageCosSecretKey",
            "langVolcengineAccessKey", "langVolcengineSecret", "paypalSecret", "yabandpaySecretKey",
            "alipayRsaPrivateKey", "alipayRsaPublicKey", "alipayAppid", "alipayMobileAppid",
            "wechatPayMchid", "wechatPaySubMchid", "wechatPaySerialNo", "wechatPayPublicKeyId",
            "wechatPayAppId", "wechatMiniProgramAppId", "yabandpayUid", "paypalClientId", "yunpayUid",
            "kdniaoApiKey", "facebookClientSecret", "googleClientSecret", "wechatServerSecret",
            "yunpaySecretKey", "wechatAppId", "wechatServerToken", "facebookClientId", "googleClientId",
            "smsKeyId", "storageOssAccessKeyId", "storageCosSecretId", "kdniaoBusinessId", "corpId",
            "kefuWorkwxId", "kefuYzfSign", "smtpPass");

    /**
     * getConfigByBizCode + dealConfigData：只返回库中已有项（fillMissing=true 时补空串），int 字段转 Integer。
     */
    public Map<String, Object> read(Collection<String> keys, boolean fillMissing) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (fillMissing) {
            for (String key : keys) result.put(key, "");
        }
        if (keys.isEmpty()) return result;
        List<ShopConfig> rows = configMapper.selectList(new LambdaQueryWrapper<ShopConfig>()
                .in(ShopConfig::getBizCode, keys).eq(ShopConfig::getIsDel, 0));
        for (ShopConfig row : rows) {
            String value = row.getBizVal();
            result.put(row.getBizCode(), INT_KEYS.contains(row.getBizCode()) ? toInt(value) : value);
        }
        return result;
    }

    /** fuzzyConfig：对非空敏感字段居中打码 */
    public Map<String, Object> fuzzy(Map<String, Object> config) {
        Map<String, Object> result = new LinkedHashMap<>(config);
        for (String field : FUZZY_FIELDS) {
            Object value = result.get(field);
            if (value != null && !String.valueOf(value).isEmpty()) {
                result.put(field, maskMiddle(String.valueOf(value)));
            }
        }
        return result;
    }

    /**
     * saveConfig：先按 dealFuzzyConfigData 把未改动的打码字段还原为库中原文，
     * 再按 biz_code upsert；data 为空返回 false（原版抛 #data数据错误）。
     */
    public boolean save(Map<String, Object> data, Collection<String> allowedKeys) {
        if (data == null || data.isEmpty()) return false;
        Map<String, Object> payload = new LinkedHashMap<>();
        for (String key : allowedKeys) {
            if (data.containsKey(key)) payload.put(key, data.get(key));
        }
        if (payload.isEmpty()) return false;
        // dealFuzzyConfigData：读全量配置 → 打码 → 与提交值比对，一致则说明未修改
        Map<String, Object> all = readAllRaw();
        Map<String, Object> masked = fuzzy(all);
        for (String field : FUZZY_FIELDS) {
            if (!payload.containsKey(field)) continue;
            Object submitted = payload.get(field);
            Object fuzzyValue = masked.get(field);
            if (fuzzyValue != null && submitted != null && String.valueOf(submitted).equals(String.valueOf(fuzzyValue))) {
                Object original = all.get(field);
                payload.put(field, original == null ? "" : original);
            }
        }
        long now = Instant.now().getEpochSecond();
        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            String key = entry.getKey();
            Object raw = entry.getValue();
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

    /** 原版 UtilsConfig::get($code)：读单个配置项原文 */
    public String raw(String code) {
        ShopConfig row = configMapper.selectOne(new LambdaQueryWrapper<ShopConfig>()
                .eq(ShopConfig::getBizCode, code).eq(ShopConfig::getIsDel, 0).last("limit 1"));
        return row == null ? null : row.getBizVal();
    }

    /** 原版 ConfigService::getAllConfig：全量 biz_code → biz_val（int 字段按 type_config 转 int） */
    public Map<String, Object> allConfig() {
        Map<String, Object> raw = readAllRaw();
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (INT_KEYS.contains(key)) {
                result.put(key, toInt(value == null ? null : String.valueOf(value)));
            } else {
                result.put(key, value);
            }
        }
        return result;
    }

    /** 全量配置原始值（biz_code → biz_val），供会员端基础配置聚合读取 */
    public Map<String, Object> allRaw() {
        return readAllRaw();
    }

    /** Region::where('parent_id', 0)->select()，对应 globalSettings 返回的 countries */
    public List<Map<String, Object>> countries() {
        List<Region> rows = regionMapper.selectList(new LambdaQueryWrapper<Region>()
                .eq(Region::getParentId, 0).orderByAsc(Region::getRegionId));
        List<Map<String, Object>> result = new ArrayList<>(rows.size());
        for (Region row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("regionId", row.getRegionId());
            item.put("regionName", row.getRegionName());
            result.add(item);
        }
        return result;
    }

    /** getAllConfig：全量 biz_code → biz_val（不脱敏），供 dealFuzzyConfigData 比对 */
    private Map<String, Object> readAllRaw() {
        List<ShopConfig> rows = configMapper.selectList(new LambdaQueryWrapper<ShopConfig>()
                .eq(ShopConfig::getIsDel, 0));
        Map<String, Object> result = new LinkedHashMap<>();
        for (ShopConfig row : rows) {
            result.put(row.getBizCode(), row.getBizVal());
        }
        return result;
    }

    /** PHP (int) 转型语义：非数字文本按前缀数字解析，无前缀为 0 */
    private static int toInt(String value) {
        if (value == null) return 0;
        String text = value.trim();
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException ignored) {
            StringBuilder digits = new StringBuilder();
            for (char c : text.toCharArray()) {
                if (Character.isDigit(c)) digits.append(c);
                else break;
            }
            return digits.length() == 0 ? 0 : Integer.parseInt(digits.toString());
        }
    }

    /** maskMiddle：保留首尾若干字符，短值或中等长度值整段打码 */
    private static String maskMiddle(String str) {
        int length = str.codePointCount(0, str.length());
        int head = 4;
        int tail = 4;
        if (length <= head + tail) return "******";
        head = Math.min(head, length / 8);
        tail = Math.min(tail, length / 8);
        if (head == 0 || tail == 0) return "******";
        int headIndex = str.offsetByCodePoints(0, head);
        int tailIndex = str.offsetByCodePoints(0, length - tail);
        return str.substring(0, headIndex) + "******" + str.substring(tailIndex);
    }
}
