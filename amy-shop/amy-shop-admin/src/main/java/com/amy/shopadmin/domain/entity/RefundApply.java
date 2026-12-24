package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** RefundApply（amy_shop.refund_apply） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("refund_apply")
public class RefundApply extends ShopBaseEntity {

    /** 退款申请id */
    @TableId(type = IdType.AUTO)
    private Integer refundId;

    /** 1:订单,2:商品 */
    private Integer refundType;

    /** 订单id */
    private Integer orderId;

    /** 会员id */
    private Integer userId;

    /** 售后id */
    private Integer aftersaleId;

    /** 0:未处理,1:处理中，2已处理,3:取消 */
    private Integer refundStatus;

    /** 添加时间 */
    private Integer addTime;

    /** 回复内容 */
    private String refundNote;

    /** 线上退款金额 */
    private BigDecimal onlineBalance;

    /** 线下退款金额 */
    private BigDecimal offlineBalance;

    /** 退款余额 */
    private BigDecimal refundBalance;

    /** 线上金额是否到账:0 无需处理1处理中 2已处理 */
    private Integer isOnline;

    /** 线下金额是否到账:0 无需处理1处理中 2已处理 */
    private Integer isOffline;

    /** 余额是否到账:0 无需处理1处理中 2已处理 */
    private Integer isReceive;

    /** 线上退款的关联id */
    private Integer paylogRefundId;

    /** 店铺id */
    private Integer shopId;

    /** 打款凭证 */
    private String paymentVoucher;
}
