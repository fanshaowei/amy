package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** Paylog（amy_shop.paylog） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("paylog")
public class Paylog extends ShopBaseEntity {

    /** 支付日志id */
    @TableId(type = IdType.AUTO)
    private Integer paylogId;

    /** 支付号 */
    private String paySn;

    /** 支付方式名称 */
    private String payName;

    /** 订单id */
    private Integer orderId;

    /** 订单sn */
    private String orderSn;

    /** 订单金额 */
    private BigDecimal orderAmount;

    /** 订单类型0订单1充值 */
    private Integer orderType;

    /** 支付金额 */
    private BigDecimal payAmount;

    /** 支付状态，0:待支付，1：已支付，2：支付失败 */
    private Integer payStatus;

    /** 支付方式code，比如wechat */
    private String payCode;

    /** 添加时间 */
    private Integer addTime;

    /** 交易流水号 */
    private String transactionId;

    /** 回调参数 */
    private String notifyData;

    /** 退款金额 */
    private BigDecimal refundAmount;

    private String tokenCode;

    /** 微信支付返回的appid */
    private String appid;
}
