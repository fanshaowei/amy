package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** ShippingType（amy_shop.shipping_type） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("shipping_type")
public class ShippingType extends ShopBaseEntity {

    /** 配送类型id */
    @TableId(type = IdType.AUTO)
    private Integer shippingTypeId;

    /** 类型名称 */
    private String shippingTypeName;

    /** 默认发货物流公司ID */
    private Integer shippingDefaultId;

    /** 描述 */
    private String shippingTypeDesc;

    /** 发货时间描述 */
    private String shippingTimeDesc;

    /** 是否支持货到付款 */
    private Integer isSupportCod;

    /** 排序 */
    private Integer sortOrder;

    /** 店铺id */
    private Integer shopId;
}
