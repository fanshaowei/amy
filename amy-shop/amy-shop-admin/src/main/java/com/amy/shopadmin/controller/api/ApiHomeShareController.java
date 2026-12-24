package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.service.DecorateShareService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 会员端分享模板数据，对齐 Tigshop php/app/api/route/home.php 的 share/import
 * （controller/home/Share.php → DecorateShareService::getInfoBySn）。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/home/share")
public class ApiHomeShareController {

    private final DecorateShareService shareService;

    @GetMapping("/import")
    public R<Map<String, Object>> importShare(@RequestParam(required = false) String sn,
                                              @RequestParam(required = false) String token) {
        Map<String, Object> result = shareService.getInfoBySn(sn, token);
        if (result == null) return R.fail("分享链接不存在或已失效!");
        return R.ok(result);
    }
}
