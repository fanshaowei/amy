package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Aftersales（amy_shop.aftersales） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("aftersales")
public class Aftersales extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer aftersaleId;

    /** 申请类型：1、退货退款，2、换货，3、维修，4、其它，5，仅退款 */
    private Integer aftersaleType;

    /** 状态：1、正在审核处理，2、售后审核通过,待处理，3、售后审核未通过，4、售后要求寄回，5、快递已寄回，6、已完成7.已取消 */
    private Integer status;

    /** 用户凭证 */
    private String pics;

    /** 描述 */
    private String description;

    /** 回复 */
    private String reply;

    /** 添加时间 */
    private Integer addTime;

    /** 物流编号 */
    private String trackingNo;

    /** 物流公司 */
    private String logisticsName;

    /** 退款地址和联系电话。 */
    private String returnAddress;

    /** 售后原因 */
    private String aftersaleReason;

    /** 售后编号 */
    private String aftersalesSn;

    /** 订单id */
    private Integer orderId;

    /** 用户id */
    private Integer userId;

    /** 可退款金额 */
    private BigDecimal refundAmount;

    /** 店铺id */
    private Integer shopId;

    /** 审核时间 */
    private Integer auditTime;

    /** 处理时间 */
    private Integer dealTime;

    /** 完结时间 */
    private Integer finalTime;

    /** 售后退货提示 */
    private String returnGoodsTip;

    /** 供应商id */
    private Integer vendorId;

    /** 列表展示用：订单编号（非表字段） */
    @TableField(exist = false)
    private String orderSn;

    /** 列表展示用：订单发货时间（非表字段） */
    @TableField(exist = false)
    private Integer shippingTime;

    /** 列表展示用：申请人会员昵称（非表字段） */
    @TableField(exist = false)
    private String userName;

    /** 列表展示用：售后商品项 {picThumb, productName, productSn, productId, price, quantity, number}（非表字段） */
    @TableField(exist = false)
    private List<Map<String, Object>> aftersalesItems;
}
