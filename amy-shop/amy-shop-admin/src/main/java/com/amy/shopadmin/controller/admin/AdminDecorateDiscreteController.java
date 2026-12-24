package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.common.ShopDecorateStore;
import com.amy.shopadmin.domain.entity.DecorateDiscrete;
import com.amy.shopadmin.mapper.DecorateDiscreteMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 后台「商城装修 → 主导航栏」，对齐 Tigshop：
 * adminapi/route/decorate.php 的 decorate/decorateDiscrete 组、
 * adminapi/controller/decorate/DecorateDiscrete.php、
 * service/admin/decorate/DecorateDiscreteService.php。
 *
 * <p>主导航栏数据存 decorate_discrete(decorate_sn='mobileNav', shop_id=0) 的 data JSON，
 * 与会员端 /home/home/mobileNav 直接共享，保存后小程序底部导航立即生效。</p>
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/decorate/decorateDiscrete")
public class AdminDecorateDiscreteController {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final DecorateDiscreteMapper decorateDiscreteMapper;
    private final ShopDecorateStore decorateStore;

    /** 原版 DecorateDiscrete::detail：data 解析为对象后随行返回 */
    @RequiresPermissions("shop:mobileNav:list")
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestParam(required = false) String decorateSn,
                                         @RequestParam(name = "decorate_sn", required = false) String decorateSnSnake) {
        String sn = StringUtils.hasText(decorateSn) ? decorateSn
                : (StringUtils.hasText(decorateSnSnake) ? decorateSnSnake : "mobileNav");
        DecorateDiscrete row = decorateStore.findDiscrete(sn);
        return row == null ? R.ok() : R.ok(decorateStore.discreteRow(row));
    }

    /** 原版 DecorateDiscrete::update：不存在时按 decorate_sn 新建 */
    @RequiresPermissions("shop:mobileNav:update")
    @Log(title = "主导航栏-update", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody Map<String, Object> body) {
        Object snObj = body.get("decorateSn") != null ? body.get("decorateSn") : body.get("decorate_sn");
        String sn = snObj == null ? "" : String.valueOf(snObj).trim();
        if (!StringUtils.hasText(sn)) return R.fail("#decorate_sn错误");
        if (!body.containsKey("data")) return R.fail("#data错误");
        String json;
        try {
            json = JSON.writeValueAsString(body.get("data"));
        } catch (Exception ignored) {
            return R.fail("导航数据格式错误");
        }
        DecorateDiscrete exists = decorateStore.findDiscrete(sn);
        if (exists != null) {
            exists.setData(json);
            decorateDiscreteMapper.updateById(exists);
        } else {
            DecorateDiscrete entity = new DecorateDiscrete();
            entity.setDecorateSn(sn);
            entity.setDecorateName(sn);
            entity.setData(json);
            entity.setShopId(0);
            decorateDiscreteMapper.insert(entity);
        }
        return R.ok(true);
    }
}
