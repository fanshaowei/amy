package com.amy.sunpalaceartspace.controller;

import com.amy.common.core.domain.R;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.sunpalaceartspace.domain.req.MinaAppStyleReq;
import com.amy.sunpalaceartspace.service.IMiniStyleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序主题配置后台维护（独立权限，与系统样式菜单平级）
 *
 * <p>刻意不使用 /mina/app/** 前缀：该前缀在网关 ignore.whites 中对所有 HTTP 方法放行，
 * 写操作必须走非白名单路径，由统一鉴权 + {@link RequiresPermissions} 双重保护。</p>
 *
 * @author amy
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/mini/style")
public class MiniStyleAdminController {
    private final IMiniStyleService miniStyleService;

    /** PUT /spas/mini/style —— 保存小程序主题配置 */
    @RequiresPermissions("system:miniappstyle:edit")
    @PutMapping
    public R<Boolean> save(@Valid @RequestBody MinaAppStyleReq req) {
        miniStyleService.saveStyle(req);
        return R.ok(true);
    }
}
