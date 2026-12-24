package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 会员优惠券 tigshop.user_coupon */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_coupon")
public class UserCoupon extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer id;
    private Integer couponId;
    private String couponSn;
    private Integer userId;
    private Integer usedTime;
    private Integer orderId;
    private Integer startDate;
    private Integer endDate;
}
