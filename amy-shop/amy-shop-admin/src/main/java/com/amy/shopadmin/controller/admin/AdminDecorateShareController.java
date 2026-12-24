package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.service.DecorateShareService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 后台「商城装修 → 页面管理」分享 / 导入装修模板，对齐 Tigshop：
 * adminapi/route/decorate.php 的 decorateShare/share、decorateShare/import。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/decorate/decorateShare")
public class AdminDecorateShareController {

    private final DecorateShareService shareService;

    /** 原版 DecorateShare::share：返回 {sn, token, apiUrl} */
    @RequiresPermissions("shop:mobileDecorate:list")
    @GetMapping("/share")
    public R<Map<String, Object>> share(@RequestParam(name = "decorate_id", required = false, defaultValue = "0") Integer decorateId,
                                        @RequestParam(required = false) Integer decorateIdCamel) {
        int id = decorateIdCamel != null ? decorateIdCamel : (decorateId == null ? 0 : decorateId);
        Map<String, Object> result = shareService.share(id);
        return result == null ? R.fail("首页装修模板不存在") : R.ok(result);
    }

    /** 原版 DecorateShare::import：粘贴分享链接导入模板 */
    @RequiresPermissions("shop:mobileDecorate:edit")
    @PostMapping("/import")
    public R<Boolean> importDecorate(@RequestBody Map<String, Object> body) {
        Object url = body == null ? null : body.get("url");
        return shareService.importByUrl(url == null ? null : String.valueOf(url))
                ? R.ok(true) : R.fail("未获取到有用的模板信息，请重新导入分享模板链接！");
    }
}
