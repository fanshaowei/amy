package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopDecorateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会员端装修相关接口，对齐 Tigshop php/app/api/route/decorate.php：
 * GET decorate/discrete/getOpenAdvertising（controller decorate/Discrete::getOpenAdvertising）。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/decorate")
public class ApiDecorateController {

    private final ShopDecorateStore decorateStore;

    /** 开屏广告：读 decorate_discrete 的 data；不存在返回 data=null（原版 success()） */
    @GetMapping("/discrete/getOpenAdvertising")
    public R<Object> getOpenAdvertising(@RequestParam(required = false) String decorateSn,
                                        @RequestParam(name = "decorate_sn", required = false) String decorateSnSnake) {
        String sn = (decorateSn != null && !decorateSn.isEmpty()) ? decorateSn
                : (decorateSnSnake != null && !decorateSnSnake.isEmpty()) ? decorateSnSnake : "openAdvertising";
        Object data = decorateStore.discreteData(sn);
        if (data == null) return R.ok();
        return R.ok(data);
    }
}
