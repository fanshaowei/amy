package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.OrderConfig;
import com.amy.shopadmin.mapper.OrderConfigMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 后台订单配置：对齐 /order/config/*（按 code 存 JSON） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/order/config")
public class AdminOrderConfigController {

    private final OrderConfigMapper orderConfigMapper;

    @RequiresPermissions("shop:orderConfig:query")
    @GetMapping("/detail")
    public R<OrderConfig> detail(@RequestParam String code,
                                 @RequestParam(required = false, defaultValue = "0") Integer shopId) {
        OrderConfig config = orderConfigMapper.selectOne(Wrappers.<OrderConfig>lambdaQuery()
                .eq(OrderConfig::getCode, code).eq(OrderConfig::getShopId, shopId).last("limit 1"));
        return R.ok(config);
    }

    @RequiresPermissions("shop:orderConfig:edit")
    @PostMapping("/save")
    public R<Boolean> save(@RequestBody OrderConfig config) {
        OrderConfig exist = orderConfigMapper.selectOne(Wrappers.<OrderConfig>lambdaQuery()
                .eq(OrderConfig::getCode, config.getCode())
                .eq(OrderConfig::getShopId, config.getShopId() == null ? 0 : config.getShopId())
                .last("limit 1"));
        if (exist != null) {
            config.setId(exist.getId());
            return R.ok(orderConfigMapper.updateById(config) > 0);
        }
        return R.ok(orderConfigMapper.insert(config) > 0);
    }
}
