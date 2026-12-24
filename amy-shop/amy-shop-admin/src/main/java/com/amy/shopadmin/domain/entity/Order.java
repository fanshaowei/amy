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

/** Order（amy_shop.order） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("`order`")
public class Order extends ShopBaseEntity {

    /** 自增ID */
    @TableId(type = IdType.AUTO)
    private Integer orderId;

    /** 订单号,唯一 */
    private String orderSn;

    /** 用户id,同users的user_id */
    private Integer userId;

    /** 父订单id */
    private Integer parentOrderId;

    /** 父订单号 */
    private String parentOrderSn;

    /** 订单的状态：0 待确定，待支付 1 已确定，待发货 2处理中，已发货 3 已取消 4 无效 5 已完成 */
    private Integer orderStatus;

    /** 商品配送情况;0未发货,1已发货,2已收货,4退货 */
    private Integer shippingStatus;

    /** 支付状态：0未支付 1支付中 2已支付 3退款中 4 已退款 */
    private Integer payStatus;

    /** 订单生成时间 */
    private Integer addTime;

    /** 收货人的姓名,用户页面填写,默认取值表user_address */
    private String consignee;

    /** 详细地址 */
    private String address;

    /** 【JSON】地址id，number[] */
    private String regionIds;

    /** 【JSON】地址name, string[] */
    private String regionNames;

    /** 【JSON】收货人信息 */
    private String addressData;

    /** 收货人的手机 */
    private String mobile;

    /** 收货人的Email */
    private String email;

    /** 买家备注 */
    private String buyerNote;

    /** 商家备注，仅商家可见 */
    private String adminNote;

    /** 发货方式：1：物流，2：商家自提，3：无需配送 */
    private Integer shippingMethod;

    /** 快递公司id/为0则表示商家配送或无需配送 */
    private Integer logisticsId;

    /** 具体物流公司名称/商家配送/无需配送 */
    private String logisticsName;

    /** 配送类型id */
    private Integer shippingTypeId;

    /** 配送类型名称 */
    private String shippingTypeName;

    /** 发货单号 */
    private String trackingNo;

    /** 订单配送时间 */
    private Integer shippingTime;

    /** 订单收货时间 */
    private Integer receivedTime;

    /** 支付类型:1,在线支付（微信、支付等）;2,货到付款（支持先发货，后付款）;3,线下支付 */
    private Integer payTypeId;

    /** 订单支付时间 */
    private Integer payTime;

    /** 使用的积分的数量 */
    private Integer usePoints;

    /** 是否需要分佣 */
    private Integer isNeedCommisson;

    /** 是否已分销分成 */
    private Integer distributionStatus;

    /** 推广人userId */
    private Integer referrerUserId;

    /** 是否删除 */
    private Integer isDel;

    /** 店铺id */
    private Integer shopId;

    /** 是否已按店铺拆分:0,否;1,是 */
    private Integer isStoreSplited;

    /** 是否已评价 */
    private Integer commentStatus;

    /** 订单总金额（商品总价 + 运费等 - 优惠券 - 各种优惠活动） */
    private BigDecimal totalAmount;

    /** 已支付金额(包含使用余额+线上支付金额+线下支付金额) */
    private BigDecimal paidAmount;

    /** 未付款金额（计算方式为：total_amount - paid_amount） */
    private BigDecimal unpaidAmount;

    /** 未退款金额（一般出现在订单取消或修改金额、商品后） */
    private BigDecimal unrefundAmount;

    /** 商品的总金额 */
    private BigDecimal productAmount;

    /** 使用优惠券金额  */
    private BigDecimal couponAmount;

    /** 使用积分金额 */
    private BigDecimal pointsAmount;

    /** 参加优惠活动金额，如折扣、满减等 */
    private BigDecimal discountAmount;

    /** 使用余额金额 */
    private BigDecimal balance;

    /** 线上支付金额（支付宝、微信等） */
    private BigDecimal onlinePaidAmount;

    /** 线下支付金额（银行汇款等） */
    private BigDecimal offlinePaidAmount;

    /** 服务费 */
    private BigDecimal serviceFee;

    /** 配送费用 */
    private BigDecimal shippingFee;

    /** 发票费用 */
    private BigDecimal invoiceFee;

    /** 【JSON】记录订单使用的优惠券、优惠活动、不同店铺配送等的具体细节信息 */
    private String orderExtension;

    /** 下单来源设备，APP|PC|H5|微信公众号|微信小程序 */
    private String orderSource;

    /** 【JSON】发票信息 */
    private String invoiceData;

    /** 订单支付平台单号 */
    private String outTradeNo;

    /** 是否结算0未结算1已结算 */
    private Integer isSettlement;

    /** 是否是积分抵扣订单 */
    private Integer isExchangeOrder;

    /** 订单类型：1普通订单，3积分订单，2拼团，5砍一砍 6 虚拟订单 7 付费商品订单 8 卡密订单 */
    private Integer orderType;

    /** 标记12345 */
    private Integer mark;

    /** 供应商id */
    private Integer vendorId;

    /** 列表展示用：订单商品项（非表字段） */
    @TableField(exist = false)
    private List<OrderItem> items;

    /** 列表展示用：下单会员 {userId, username, nickname}（非表字段） */
    @TableField(exist = false)
    private Map<String, Object> user;

    /** 列表展示用：支付流水（非表字段） */
    @TableField(exist = false)
    private Paylog payLog;
}
