package com.amy.shopadmin.domain.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 余额充值新增/编辑请求（对齐 Tigshop RechargeSetting::create/update 的 request->only 字段）。
 * 原版 update 还接受 URL 参数 id，这里一并兼容。
 */
@Data
public class RechargeSettingFormDTO {
    private Integer rechargeId;
    private Integer id;
    private BigDecimal money;
    @JsonAlias("discount_money")
    private BigDecimal discountMoney;
    @JsonAlias("is_show")
    private Integer isShow;
    @JsonAlias("sort_order")
    private Integer sortOrder;

    public Integer resolveId() {
        return rechargeId != null ? rechargeId : id;
    }
}
