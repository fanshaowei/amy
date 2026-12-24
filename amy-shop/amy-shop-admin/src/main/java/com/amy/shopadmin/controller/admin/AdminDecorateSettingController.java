package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.common.ShopConfigStore;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 后台「装修 → 主题风格 / 移动端装修 → 分类页」配置读写，严格对齐 Tigshop：
 * adminapi/route/setting.php 的 themeStyleSettings / saveThemeStyle / categoryDecorateSettings /
 * saveCategoryDecorate，及 controller/setting/Config.php 中对应方法、ConfigService 读写语义。
 *
 * <p>原版这些配置接口挂在 setting/config 下，配置项存 config 表 biz_code → biz_val：
 * 主题风格 themeStyle（JSON 字符串）、分类页 productCategoryDecorateType（1/2/3）。</p>
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/setting/config")
public class AdminDecorateSettingController {

    private static final List<String> THEME_STYLE_KEYS = List.of("themeStyle");
    private static final List<String> CATEGORY_DECORATE_KEYS = List.of("productCategoryDecorateType");

    private static final String THEME_QUERY = "shop:themeStyle:query";
    private static final String THEME_EDIT = "shop:themeStyle:edit";
    private static final String CATEGORY_QUERY = "shop:categoryDecorate:query";
    private static final String CATEGORY_EDIT = "shop:categoryDecorate:edit";

    private final ShopConfigStore store;

    /** 原版 Config::themeStyleSettings：读取 config.themeStyle 原文 */
    @RequiresPermissions(THEME_QUERY)
    @GetMapping("/themeStyleSettings")
    public R<Map<String, Object>> themeStyleSettings() {
        return R.ok(store.read(THEME_STYLE_KEYS, false));
    }

    /** 原版 Config::saveThemeStyle：保存主题风格 JSON 字符串 */
    @RequiresPermissions(THEME_EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "主题风格", businessType = BusinessType.UPDATE)
    @PostMapping("/saveThemeStyle")
    public R<Boolean> saveThemeStyle(@RequestBody Map<String, Object> data) {
        return store.save(data, THEME_STYLE_KEYS) ? R.ok(true) : R.fail("设置项更新失败");
    }

    /** 原版 Config::categoryDecorateSettings：读取分类页装修样式 1/2/3 */
    @RequiresPermissions(CATEGORY_QUERY)
    @GetMapping("/categoryDecorateSettings")
    public R<Map<String, Object>> categoryDecorateSettings() {
        return R.ok(store.read(CATEGORY_DECORATE_KEYS, false));
    }

    /** 原版 Config::saveCategoryDecorate：保存分类页装修样式 */
    @RequiresPermissions(CATEGORY_EDIT)
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "分类页装修", businessType = BusinessType.UPDATE)
    @PostMapping("/saveCategoryDecorate")
    public R<Boolean> saveCategoryDecorate(@RequestBody Map<String, Object> data) {
        return store.save(data, CATEGORY_DECORATE_KEYS) ? R.ok(true) : R.fail("设置项更新失败");
    }
}
