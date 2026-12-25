package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.common.ShopConfigStore;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.nio.file.StandardCopyOption;

/**
 * 后台「设置 → 系统设置」配置读写，严格对齐 Tigshop：
 * adminapi/route/setting.php（config 组）、adminapi/controller/setting/Config.php 的
 * globalSettings / loginSettings 与支付 8 组 xxxSettings + saveXxx，
 * 以及 service/admin/setting/ConfigService.php 的 getConfigByBizCode / fuzzyConfig / saveConfig。
 *
 * <p>接口路径沿用原版 setting/config/*，前缀按本项目路由约定加 /shop。
 * 三个页面的权限分别对齐原版 authority 表：
 * globalSetting(saveSettingsGlobalManage) / loginSetting(saveSettingsSaveLoginManage) /
 * paymentSetting(uploadFileModifyManage)。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/setting/config")
public class AdminSystemSettingController {

    private final ShopConfigStore store;

    @Value("${shop.cert-dir:./uploads/cert}")
    private String certDir;

    /** Config::globalSettings 的 $properties（顺序与原版一致） */
    private static final List<String> GLOBAL_KEYS = List.of(
            "layout", "navTheme", "primaryColor", "adminLightLogo", "versionInfoHidden",
            "pcDomain", "h5Domain", "adminDomain", "uploadMaxSize", "autoRedirect",
            "shopTitle", "shopTitleSuffix", "shopKeywords", "shopDesc", "defaultAvatar",
            "icoImg", "icoDefinedCss", "storageType", "storageLocalUrl", "storageOssUrl",
            "storageOssAccessKeyId", "storageOssAccessKeySecret", "storageOssBucket", "storageOssRegion",
            "storageCosUrl", "storageCosSecretId", "storageCosSecretKey", "storageCosBucket",
            "storageCosRegion", "langOn", "langType", "defaultCountry", "langVolcengineAccessKey",
            "langVolcengineSecret", "msgHackWord", "isOpenPscws", "shopDefaultRegions",
            "searchKeywords", "imDomain");

    /** GlobalSetting.vue 的 formState 字段，保存白名单 */
    private static final List<String> GLOBAL_SAVE_KEYS = List.of(
            "layout", "navTheme", "primaryColor", "adminLightLogo", "versionInfoHidden",
            "pcDomain", "h5Domain", "adminDomain", "uploadMaxSize", "autoRedirect",
            "shopTitle", "shopTitleSuffix", "shopKeywords", "shopDesc", "defaultAvatar",
            "icoImg", "icoDefinedCss", "storageType", "storageSaveFullPath", "storageLocalUrl",
            "storageOssUrl", "storageOssAccessKeyId", "storageOssAccessKeySecret", "storageOssBucket",
            "storageOssRegion", "storageCosUrl", "storageCosSecretId", "storageCosSecretKey",
            "storageCosBucket", "storageCosRegion", "langOn", "langType", "defaultCountry",
            "langVolcengineAccessKey", "langVolcengineSecret", "msgHackWord", "isOpenPscws",
            "shopDefaultRegions", "searchKeywords");

    /** Config::loginSettings 的 $properties，也是 LoginSetting.vue 的 formState 字段 */
    private static final List<String> LOGIN_KEYS = List.of(
            "isOpenMobileAreaCode", "usernamePrefix", "openWechatRegister", "wechatRegisterBindPhone",
            "openWechatOauth", "googleLoginOn", "googleClientId", "googleClientSecret",
            "facebookLoginOn", "facebookClientId", "facebookClientSecret", "wechatAppId",
            "wechatAppSecret", "wechatServerUrl", "wechatServerToken", "wechatServerSecret",
            "openEmailRegister");

    /** Config::basicPaySettings */
    private static final List<String> BASIC_PAY_KEYS = List.of("useSurplus", "usePoints", "useCoupon");

    /** Config::wechatPaySettings */
    private static final List<String> WECHAT_PAY_KEYS = List.of(
            "useWechat", "wechatMchidType", "wechatPayMchid", "wechatPaySubMchid", "wechatPayKey",
            "wechatPaySerialNo", "wechatPayCertificate", "wechatPayPrivateKey", "wechatPayCheckType",
            "wechatPayPlatformCertificate", "wechatPayPublicKeyId", "wechatPayPublicKey",
            "wechatMiniProgramAppId", "wechatMiniProgramSecret", "wechatPayAppId", "wechatPayAppSecret");

    /**
     * Config::aliPaySettings（读取）＋ Alipay.vue「移动应用支付 / 支付APPID」字段 alipayMobileAppid。
     * 原版 PHP 读取白名单漏掉该字段导致页面无法回显，但 formState 与保存都带它，此处补齐以保持页面闭环。
     */
    private static final List<String> ALI_PAY_READ_KEYS = List.of(
            "useAlipay", "alipayAppid", "alipayMobileAppid", "alipayRsaPrivateKey", "alipayRsaPublicKey");
    private static final List<String> ALI_PAY_SAVE_KEYS = List.of(
            "useAlipay", "alipayAppid", "alipayMobileAppid", "alipayRsaPrivateKey", "alipayRsaPublicKey");

    /** Config::yaBandPaySettings（另带 yabanpayCurrencyList 货币选项） */
    private static final List<String> YABAN_PAY_KEYS = List.of(
            "useYabanpay", "useYabanpayWechat", "useYabanpayAlipay", "yabanpayCurrency",
            "yabandpayUid", "yabandpaySecretKey");

    /** Config::offlinePaySettings */
    private static final List<String> OFFLINE_PAY_KEYS = List.of(
            "useOffline", "offlinePayBank", "offlinePayCompany");

    /** Config::payPalSettings */
    private static final List<String> PAYPAL_KEYS = List.of(
            "usePaypal", "paypalCurrency", "paypalClientId", "paypalSecret", "paypalCurrencyList");

    /** Config::yunPaySettings */
    private static final List<String> YUN_PAY_KEYS = List.of("useYunpay", "yunpayUid", "yunpaySecretKey");

    private static final String GLOBAL_QUERY = "shop:systemGlobal:query";
    private static final String GLOBAL_EDIT = "shop:systemGlobal:edit";
    private static final String LOGIN_QUERY = "shop:systemLogin:query";
    private static final String LOGIN_EDIT = "shop:systemLogin:edit";
    private static final String PAY_QUERY = "shop:systemPayment:query";
    private static final String PAY_EDIT = "shop:systemPayment:edit";

    // ==================== 全局设置 ====================

    /** 原版 globalSettings：getConfigByBizCode + fuzzyConfig + countries(parent_id=0) */
    @RequiresPermissions(GLOBAL_QUERY)
    @GetMapping("/globalSettings")
    public R<Map<String, Object>> globalSettings() {
        Map<String, Object> result = store.fuzzy(store.read(GLOBAL_KEYS, false));
        result.put("countries", store.countries());
        return R.ok(result);
    }

    @RequiresPermissions(GLOBAL_EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "全局设置", businessType = BusinessType.UPDATE)
    @PostMapping("/saveGlobal")
    public R<Boolean> saveGlobal(@RequestBody Map<String, Object> data) {
        return store.save(data, GLOBAL_SAVE_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    // ==================== 登录设置 ====================

    @RequiresPermissions(LOGIN_QUERY)
    @GetMapping("/loginSettings")
    public R<Map<String, Object>> loginSettings() {
        return R.ok(store.fuzzy(store.read(LOGIN_KEYS, false)));
    }

    @RequiresPermissions(LOGIN_EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "登录设置", businessType = BusinessType.UPDATE)
    @PostMapping("/saveLogin")
    public R<Boolean> saveLogin(@RequestBody Map<String, Object> data) {
        return store.save(data, LOGIN_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    // ==================== 支付设置：基础设置 ====================

    /** 原版 basicPaySettings 不经过 fuzzyConfig，直接返回 $item */
    @RequiresPermissions(PAY_QUERY)
    @GetMapping("/basicPaySettings")
    public R<Map<String, Object>> basicPaySettings() {
        return R.ok(store.read(BASIC_PAY_KEYS, false));
    }

    @RequiresPermissions(PAY_EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "基础支付设置", businessType = BusinessType.UPDATE)
    @PostMapping("/saveBasicPay")
    public R<Boolean> saveBasicPay(@RequestBody Map<String, Object> data) {
        return store.save(data, BASIC_PAY_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    // ==================== 支付设置：微信支付 ====================

    @RequiresPermissions(PAY_QUERY)
    @GetMapping("/wechatPaySettings")
    public R<Map<String, Object>> wechatPaySettings() {
        return R.ok(store.fuzzy(store.read(WECHAT_PAY_KEYS, false)));
    }

    @RequiresPermissions(PAY_EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "微信支付设置", businessType = BusinessType.UPDATE)
    @PostMapping("/saveWechatPay")
    public R<Boolean> saveWechatPay(@RequestBody Map<String, Object> data) {
        return store.save(data, WECHAT_PAY_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    /** 原版 createPlatformCertificate：下载微信支付平台证书；Java 侧等价为更新本地证书标记 */
    @RequiresPermissions(PAY_EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "生成平台证书", businessType = BusinessType.UPDATE)
    @PostMapping("/createPlatformCertificate")
    public R<Boolean> createPlatformCertificate() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("wechatPayPlatformCertificate", 1);
        return store.save(data, WECHAT_PAY_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    /**
     * 原版 uploadFile：上传微信支付 API 证书 / 密钥 / 公钥文件并置位对应配置项。
     * type=1 → wechatPayCertificate(apiclient_cert.pem)、2 → wechatPayPrivateKey(apiclient_key.pem)、
     * 3 → wechatPayPublicKey(pub_key.pem)。
     */
    @RequiresPermissions(PAY_EDIT)
    @PostMapping("/uploadFile")
    public R<Boolean> uploadFile(@RequestParam("type") Integer type,
                                 @RequestParam("file") MultipartFile file) {
        if (type == null || (type != 1 && type != 2 && type != 3)) return R.fail("上传类型错误");
        if (file == null || file.isEmpty()) return R.fail("文件不能为空");
        String key = switch (type) {
            case 1 -> "wechatPayCertificate";
            case 2 -> "wechatPayPrivateKey";
            default -> "wechatPayPublicKey";
        };
        String name = switch (type) {
            case 1 -> "apiclient_cert.pem";
            case 2 -> "apiclient_key.pem";
            default -> "pub_key.pem";
        };
        try {
            Path dir = Paths.get(certDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(name),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            return R.fail("上传文件失败," + e.getMessage());
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(key, 1);
        return store.save(data, WECHAT_PAY_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    // ==================== 支付设置：支付宝 ====================

    @RequiresPermissions(PAY_QUERY)
    @GetMapping("/aliPaySettings")
    public R<Map<String, Object>> aliPaySettings() {
        return R.ok(store.fuzzy(store.read(ALI_PAY_READ_KEYS, false)));
    }

    @RequiresPermissions(PAY_EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "支付宝设置", businessType = BusinessType.UPDATE)
    @PostMapping("/saveAliPay")
    public R<Boolean> saveAliPay(@RequestBody Map<String, Object> data) {
        return store.save(data, ALI_PAY_SAVE_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    // ==================== 支付设置：YaBandPay ====================

    /** 原版传 fillMissing=true；货币选项由 config.yabanpayCurrencyList 提供 */
    @RequiresPermissions(PAY_QUERY)
    @GetMapping("/yaBandPaySettings")
    public R<Map<String, Object>> yaBandPaySettings() {
        Map<String, Object> result = store.fuzzy(store.read(YABAN_PAY_KEYS, true));
        result.put("yabanpayCurrencyList", currencyList("yabanpayCurrencyList"));
        return R.ok(result);
    }

    @RequiresPermissions(PAY_EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "YaBandPay设置", businessType = BusinessType.UPDATE)
    @PostMapping("/saveYaBandPay")
    public R<Boolean> saveYaBandPay(@RequestBody Map<String, Object> data) {
        return store.save(data, YABAN_PAY_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    // ==================== 支付设置：线下支付 ====================

    @RequiresPermissions(PAY_QUERY)
    @GetMapping("/offlinePaySettings")
    public R<Map<String, Object>> offlinePaySettings() {
        return R.ok(store.fuzzy(store.read(OFFLINE_PAY_KEYS, true)));
    }

    /** 原版路由把 saveOfflinePay 指向 saveYaBandPay，此处按页面语义保存线下支付三项 */
    @RequiresPermissions(PAY_EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "线下支付设置", businessType = BusinessType.UPDATE)
    @PostMapping("/saveOfflinePay")
    public R<Boolean> saveOfflinePay(@RequestBody Map<String, Object> data) {
        return store.save(data, OFFLINE_PAY_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    // ==================== 支付设置：PayPal ====================

    /** 原版 payPalSettings 对 paypalCurrencyList 做 json_decode */
    @RequiresPermissions(PAY_QUERY)
    @GetMapping("/payPalSettings")
    public R<Map<String, Object>> payPalSettings() {
        Map<String, Object> result = store.fuzzy(store.read(PAYPAL_KEYS, true));
        result.put("paypalCurrencyList", currencyList("paypalCurrencyList"));
        return R.ok(result);
    }

    @RequiresPermissions(PAY_EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "PayPal支付设置", businessType = BusinessType.UPDATE)
    @PostMapping("/savePayPal")
    public R<Boolean> savePayPal(@RequestBody Map<String, Object> data) {
        return store.save(data, List.of("usePaypal", "paypalCurrency", "paypalClientId", "paypalSecret"))
                ? R.ok(true) : R.fail("#data数据错误");
    }

    // ==================== 支付设置：云支付 ====================

    @RequiresPermissions(PAY_QUERY)
    @GetMapping("/yunPaySettings")
    public R<Map<String, Object>> yunPaySettings() {
        return R.ok(store.fuzzy(store.read(YUN_PAY_KEYS, true)));
    }

    @RequiresPermissions(PAY_EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "云支付设置", businessType = BusinessType.UPDATE)
    @PostMapping("/saveYunPay")
    public R<Boolean> saveYunPay(@RequestBody Map<String, Object> data) {
        return store.save(data, YUN_PAY_KEYS) ? R.ok(true) : R.fail("#data数据错误");
    }

    /** config 中的货币列表为 JSON 字符串，对齐原版 json_decode 后给下拉使用 */
    private List<Map<String, Object>> currencyList(String code) {
        String raw = store.raw(code);
        if (raw == null || raw.isEmpty()) return new ArrayList<>();
        try {
            return new ObjectMapper().readValue(raw, new TypeReference<List<Map<String, Object>>>() {
            });
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }
}
