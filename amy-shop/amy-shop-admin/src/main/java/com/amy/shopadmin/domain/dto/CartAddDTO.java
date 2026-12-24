package com.amy.shopadmin.domain.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

/**
 * 加入购物车请求（对齐 Tigshop Cart.addToCart）
 *
 * @author amy
 */
@Data
public class CartAddDTO {
    /** 商品id */
    private Integer id;
    /** 数量 */
    private Integer number = 1;
    /** 规格id */
    @JsonAlias({"sku_id"})
    private Integer skuId = 0;
    /** 规格项（对象或数组 [{sku_id, sku_value, sku_name, num}]） */
    @JsonAlias({"sku_item"})
    private Object skuItem;
    /** 商品类型：2拼团 3积分兑换 4赠品 5砍一砍（其余按商品类型推导） */
    private Integer type = 1;
    /** 分销员id */
    @JsonAlias({"salesman_id"})
    private Integer salesmanId = 0;
    /** 是否立即购买（不入库结算） */
    @JsonAlias({"is_quick"})
    private Integer isQuick = 0;
    /** 附加属性id，逗号分隔 */
    @JsonAlias({"extra_attr_ids"})
    private String extraAttrIds = "";
}
