package com.amy.sunpalaceartspace.controller;

import com.amy.common.core.domain.R;
import com.amy.sunpalaceartspace.domain.resp.mina.MinaAppStyleResp;
import com.amy.sunpalaceartspace.service.IMiniStyleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序主题配置（游客可读）
 *
 * <p>路径沿用 /spas/mina/app/**，网关 ignore.whites 已放行，无需 token；
 * 配置来自 sys_config 的 spas.mini.style，与后台 amy-ui 主题配置完全独立。</p>
 *
 * @author amy
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/mina/app")
public class MinaStyleController {
    private final IMiniStyleService miniStyleService;

    /** GET /spas/mina/app/style */
    @GetMapping("/style")
    public R<MinaAppStyleResp> style() {
        return R.ok(miniStyleService.getStyle());
    }
}
