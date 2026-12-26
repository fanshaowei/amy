package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopConfigStore;
import com.amy.shopadmin.common.ShopDecorateStore;
import com.amy.shopadmin.common.ShopQrCodeService;
import com.amy.shopadmin.domain.entity.AreaCode;
import com.amy.shopadmin.mapper.AreaCodeMapper;
import com.amy.shopadmin.service.ShopUploadService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 会员端公共配置接口，严格对齐 Tigshop：
 * php/app/api/route/common.php（config/base、config/initConfigSettings、config/themeSettings、log）
 * 与 php/app/api/controller/common/Config.php（base、themeSettings）、common/Log.php（index）。
 *
 * <p>同时提供 /config/initConfigSettings 与 /config/base 两个路径（原版两路由指向同一个 base 方法）。</p>
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/common")
public class ApiCommonController {

    /** 原版 config('app.default_company') */
    private static final String DEFAULT_COMPANY = "Copyright © 2024 Tigshop. All Rights Reserved";

    private final ShopConfigStore configStore;
    private final ShopDecorateStore decorateStore;
    private final AreaCodeMapper areaCodeMapper;
    private final ShopUploadService uploadService;
    private final ShopQrCodeService qrCodeService;

    /**
     * 基础配置 /common/config/initConfigSettings（= /common/config/base）
     * 对齐 Config::base()：逐字段从 config 表取值并与原版缺省逻辑一致。
     */
    @GetMapping({"/config/initConfigSettings", "/config/base"})
    public R<Map<String, Object>> base(@RequestParam(required = false) Integer previewId,
                                      @RequestParam(name = "preview_id", required = false) Integer previewIdSnake) {
        int pid = previewId != null && previewId > 0 ? previewId
                : (previewIdSnake != null && previewIdSnake > 0 ? previewIdSnake : 0);
        Map<String, Object> cfg = configStore.allRaw();
        Map<String, Object> data = new LinkedHashMap<>();

        data.put("theme_id", cfg.get("themeId"));
        data.put("theme_style", cfg.get("themeStyle"));
        data.put("shop_name", str(cfg, "shopName"));
        data.put("shop_title", str(cfg, "shopTitle"));
        data.put("shop_title_suffix", str(cfg, "shopTitleSuffix"));
        data.put("shop_logo", str(cfg, "shopLogo"));
        data.put("shop_keywords", str(cfg, "shopKeywords"));
        data.put("shop_desc", str(cfg, "shopDesc"));
        data.put("storage_url", storageUrl(cfg));
        data.put("dollar_sign", cfg.get("dollarSign") == null ? "¥" : str(cfg, "dollarSign"));
        data.put("dollar_sign_cn", cfg.get("dollarSignCn") == null ? "元" : str(cfg, "dollarSignCn"));
        data.put("ico_img", cfg.get("icoImg") == null ? "" : str(cfg, "icoImg"));
        data.put("auto_redirect", cfg.get("autoRedirect") == null ? 1 : intVal(cfg, "autoRedirect", 1));
        data.put("open_wechat_oauth", intOrNull(cfg, "openWechatOauth"));
        data.put("person_apply_enabled", cfg.get("personApplyEnabled") == null ? "" : str(cfg, "personApplyEnabled"));
        data.put("h5_domain", cfg.get("h5Domain") == null ? "" : str(cfg, "h5Domain"));
        data.put("pc_domain", cfg.get("pcDomain") == null ? "" : str(cfg, "pcDomain"));
        data.put("admin_domain", cfg.get("adminDomain") == null ? "" : str(cfg, "adminDomain"));
        data.put("show_service", intVal(cfg, "kefuType", 0) > 0 ? 1 : 0);
        data.put("version_type", "B2C");
        data.put("shop_icp_no", cfg.get("shopIcpNo"));
        data.put("shop_icp_no_url", blank(cfg.get("shopIcpNoUrl"))
                ? "https://beian.miit.gov.cn" : str(cfg, "shopIcpNoUrl"));
        data.put("shop_110_no", cfg.get("shop110No"));
        data.put("shop_110_link", blank(cfg.get("shop110Link"))
                ? "https://beian.mps.gov.cn/#/query/webSearch" : str(cfg, "shop110Link"));
        data.put("shop_company", cfg.get("shopCompany"));
        data.put("company_address", cfg.get("companyAddress"));
        data.put("kefu_phone", cfg.get("kefuPhone"));
        data.put("kefu_time", cfg.get("kefuTime"));
        data.put("is_enterprise", intOrNull(cfg, "isEnterprise"));
        data.put("de_copyright", intOrNull(cfg, "deCopyright"));
        data.put("powered_by_status", intOrNull(cfg, "poweredByStatus"));
        data.put("powered_by", intOrNull(cfg, "poweredBy"));
        data.put("category_decorate_type", cfg.get("productCategoryDecorateType") == null
                ? 1 : intVal(cfg, "productCategoryDecorateType", 1));
        data.put("can_invoice", intVal(cfg, "canInvoice", 0));
        data.put("invoice_added", intVal(cfg, "invoiceAdded", 0));
        data.put("default_shop_name", cfg.get("defaultShopName"));
        data.put("is_open_mobile_area_code", intVal(cfg, "isOpenMobileAreaCode", 0));
        data.put("show_selled_count", intVal(cfg, "showSelledCount", 0));
        data.put("show_marketprice", intVal(cfg, "showMarketprice", 0));
        data.put("use_surplus", cfg.get("useSurplus") == null ? "" : intVal(cfg, "useSurplus", 0));
        data.put("use_points", cfg.get("usePoints") == null ? "" : intVal(cfg, "usePoints", 0));
        data.put("use_coupon", cfg.get("useCoupon") == null ? "" : intVal(cfg, "useCoupon", 0));
        data.put("close_order", intVal(cfg, "closeOrder", 0));
        data.put("shop_reg_closed", intVal(cfg, "shopRegClosed", 0));
        data.put("company_data_type", cfg.get("type") == null ? 2 : intVal(cfg, "type", 2));
        data.put("company_data_tips", cfg.get("tips") == null ? "" : str(cfg, "tips"));
        data.put("is_identity", intVal(cfg, "isIdentity", 0));
        data.put("is_enquiry", intVal(cfg, "isEnquiry", 0));
        data.put("openWechatRegister", intVal(cfg, "openWechatRegister", 0));
        data.put("wechatRegisterBindPhone", intVal(cfg, "wechatRegisterBindPhone", 0));
        data.put("googleLoginOn", intOrNull(cfg, "googleLoginOn"));
        data.put("facebookLoginOn", intOrNull(cfg, "facebookLoginOn"));
        data.put("defaultTechSupport", cfg.get("defaultTechSupport") == null
                ? "" : str(cfg, "defaultTechSupport"));
        data.put("poweredByLogo", cfg.get("poweredByLogo") == null ? "" : str(cfg, "poweredByLogo"));
        data.put("openEmailRegister", intVal(cfg, "openEmailRegister", 0));
        data.put("integralName", cfg.get("integralName"));
        data.put("lightShopLogo", cfg.get("lightShopLogo") == null ? "" : str(cfg, "lightShopLogo"));

        // UserRankService::getGrowConfig()
        data.put("grow_up_setting", decorateStore.growConfig());

        // 原版：de_copyright ? shop_company : config('app.default_company')
        Object deCopyright = cfg.get("deCopyright");
        boolean hasDeCopyright = !blank(deCopyright) && !"0".equals(String.valueOf(deCopyright));
        if (!hasDeCopyright) data.put("shop_company", DEFAULT_COMPANY);

        // DecorateService::getPcIndexDecoratePageConfig($preview_id) / getDefaultDecoratePageHeaderStyle
        data.put("decorate_page_config", decorateStore.pcIndexPageModule(pid > 0 ? pid : null));
        data.put("defaultHeaderStyle", decorateStore.defaultPcHeaderStyle());
        return R.ok(data);
    }

    /** 主题配置 /common/config/themeSettings：返回 config.themeStyle 原始 JSON 串 */
    @GetMapping("/config/themeSettings")
    public R<Map<String, Object>> themeSettings() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("theme_style", configStore.raw("themeStyle"));
        return R.ok(data);
    }

    /**
     * 售后服务配置 /common/config/afterSalesService
     * 对齐 PHP Config::afterSalesService：UtilsConfig::getConfig('afteSalesService') 实际返回
     * ConfigService::getAllConfig()（全量基础配置，int 字段转型），uniapp 取 templateContent 等字段。
     */
    @GetMapping("/config/afterSalesService")
    public R<Map<String, Object>> afterSalesService() {
        return R.ok(configStore.allConfig());
    }

    /**
     * 手机区号列表 /common/config/mobileAreaCode
     * 对齐 AreaCodeService::getFilterList(['is_available'=>1,'sort_field'=>'is_default','sort_order'=>'desc','size'=>-1])；
     * model 追加 label = "+" + code。
     */
    @GetMapping("/config/mobileAreaCode")
    public R<List<Map<String, Object>>> mobileAreaCode() {
        List<AreaCode> rows = areaCodeMapper.selectList(new LambdaQueryWrapper<AreaCode>()
                .eq(AreaCode::getIsAvailable, 1)
                .orderByDesc(AreaCode::getIsDefault)
                .orderByAsc(AreaCode::getId));
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (AreaCode row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.getId());
            item.put("code", row.getCode());
            item.put("name", row.getName());
            item.put("is_available", row.getIsAvailable());
            item.put("is_default", row.getIsDefault());
            item.put("label", "+" + (row.getCode() == null ? "" : row.getCode()));
            list.add(item);
        }
        return R.ok(list);
    }

    /** 会员端上传图片访问 /common/upload/**（ShopUploadService 生成地址的落盘文件读取） */
    @GetMapping("/upload/**")
    public ResponseEntity<Resource> upload(HttpServletRequest request) {
        String uri = request.getRequestURI();
        int idx = uri.indexOf("/upload/");
        String key = idx >= 0 ? uri.substring(idx + "/upload/".length()) : "";
        Path path = uploadService.resolve(key);
        if (path == null || !Files.isRegularFile(path)) {
            return ResponseEntity.notFound().build();
        }
        MediaType type = MediaTypeFactory.getMediaType(path.getFileName().toString())
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .contentType(type)
                .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS))
                .body(new FileSystemResource(path));
    }

    /**
     * 工具-二维码 /common/util/qrCode?url=
     * 对齐 Util::qrCode：返回 PNG 二维码 base64（data:image/png;base64,...）
     */
    @GetMapping("/util/qrCode")
    public R<String> qrCode(@RequestParam(value = "url", required = false) String url) {
        try {
            return R.ok(qrCodeService.qrCode(url));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * 工具-小程序码 /common/util/miniCode?path=&id=
     * 对齐 Util::getMiniProgramCode → WechatOAuthService::getMiniCode
     */
    @GetMapping("/util/miniCode")
    public R<String> miniCode(@RequestParam(value = "path", required = false, defaultValue = "") String path,
                              @RequestParam(value = "id", required = false, defaultValue = "0") Integer id) {
        try {
            return R.ok(qrCodeService.miniCode(path, id == null ? 0 : id));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 统计日志 /common/log：对齐 Log::index，当前只接收并返回成功（不阻塞前台渲染） */
    @GetMapping("/log")
    public R<Object> log() {
        return R.ok();
    }

    private static String storageUrl(Map<String, Object> cfg) {
        int storageType = intVal(cfg, "storageType", -1);
        if (storageType == 0) return str(cfg, "storageLocalUrl");
        if (storageType == 1) return str(cfg, "storageOssUrl");
        if (storageType == 2) return str(cfg, "storageCosUrl");
        return "";
    }

    private static String str(Map<String, Object> cfg, String key) {
        Object value = cfg.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private static Integer intOrNull(Map<String, Object> cfg, String key) {
        Object value = cfg.get(key);
        if (value == null) return null;
        return intVal(cfg, key, 0);
    }

    /** PHP (int) 转型：非数字前缀取 0 */
    private static int intVal(Map<String, Object> cfg, String key, int defaultValue) {
        Object value = cfg.get(key);
        if (value == null) return defaultValue;
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) return defaultValue;
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException ignored) {
            StringBuilder digits = new StringBuilder();
            for (char c : text.toCharArray()) {
                if (Character.isDigit(c)) digits.append(c);
                else break;
            }
            return digits.length() == 0 ? defaultValue : Integer.parseInt(digits.toString());
        }
    }

    private static boolean blank(Object value) {
        return value == null || String.valueOf(value).trim().isEmpty();
    }
}
