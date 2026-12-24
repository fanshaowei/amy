package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** OrderAmountDetail（amy_shop.order_amount_detail） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("order_amount_detail")
public class OrderAmountDetail extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer orderDiscountDetailId;

    private Integer orderId;

    private Integer shopId;

    /** 运费金额 */
    private BigDecimal shippingFee;

    /** 除优惠券之外的金额 */
    private BigDecimal discountAmount;

    /** 优惠券金额 */
    private BigDecimal couponAmount;

    /** 限时折扣金额 */
    private BigDecimal timeDiscountAmount;
}
