package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** ShippingTpl（amy_shop.shipping_tpl） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("shipping_tpl")
public class ShippingTpl extends ShopBaseEntity {

    /** id */
    @TableId(type = IdType.AUTO)
    private Integer shippingTplId;

    /** 配送时间 */
    private String shippingTime;

    /** 模板名称 */
    private String shippingTplName;

    /** 是否包邮 */
    private Integer isFree;

    /** 1：件数，2：重量 */
    private Integer pricingType;

    /** 是否默认 */
    private Integer isDefault;

    /** 店铺id */
    private Integer shopId;
}
