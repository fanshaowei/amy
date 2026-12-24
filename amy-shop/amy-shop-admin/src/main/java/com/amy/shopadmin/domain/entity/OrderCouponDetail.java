package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** OrderCouponDetail（amy_shop.order_coupon_detail） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("order_coupon_detail")
public class OrderCouponDetail extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer orderCouponDetailId;

    private Integer orderId;

    private Integer shopId;

    /** 优惠券id */
    private Integer couponId;

    /** 优惠金额 */
    private BigDecimal couponFee;
}
