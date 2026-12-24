package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.Map;

/** 会员充值申请 user_recharge_order（对齐 Tigshop app/model/finance/UserRechargeOrder） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_recharge_order")
public class UserRechargeOrder extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer orderId;
    private Integer userId;
    private BigDecimal amount;
    private BigDecimal discountMoney;
    private Integer addTime;
    private Integer paidTime;
    private String postscript;
    private Integer status;

    /** 原版 append("status_type")：待确认 / 已支付 / 无效 */
    @TableField(exist = false)
    private String statusType;

    /** 原版 with("user")：username / nickname / user_id / mobile */
    @TableField(exist = false)
    private Map<String, Object> user;
}
