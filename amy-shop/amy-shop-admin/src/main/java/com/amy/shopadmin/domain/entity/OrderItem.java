package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** OrderItem（amy_shop.order_item） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("order_item")
public class OrderItem extends ShopBaseEntity {

    /** 订单商品信息自增id */
    @TableId(type = IdType.AUTO)
    private Integer itemId;

    /** 订单ID */
    private Integer orderId;

    /** 订单编号 */
    private String orderSn;

    /** 会员ID */
    private Integer userId;

    /** 商品最终单价 */
    private BigDecimal price;

    /** 商品的购买数量 */
    private Integer quantity;

    /** 商品ID */
    private Integer productId;

    /** 商品的名称 */
    private String productName;

    /** 商品的唯一货号 */
    private String productSn;

    /** 商品缩略图 */
    private String picThumb;

    /** 规格ID */
    private Integer skuId;

    /** 【JSON】sku信息[{sku_id,sku_value,sku_name}] */
    private String skuData;

    /** 发货数量 */
    private Integer deliveryQuantity;

    /** 商品类型，1：实体，2：虚拟，3赠品 */
    private Integer productType;

    /** 是否为赠品 */
    private Integer isGift;

    /** 店铺ID */
    private Integer shopId;

    /** 是否拼团 */
    private Integer isPin;

    /** 预售价格 */
    private BigDecimal prepayPrice;

    /** 佣金数据 */
    private String commission;

    /** 商品初始价格 */
    private BigDecimal originPrice;

    /** 优惠信息 */
    private String promotionData;

    /** 是否秒杀 */
    private Integer isSeckill;

    /** 附加属性 */
    private String extraSkuData;

    /** 供应商id */
    private Integer suppliersId;

    /** 卡密商品组名称 */
    private String cardGroupName;

    /** 供应商产品表id */
    private Integer vendorProductId;

    /** 供应商产品sku表id */
    private Integer vendorProductSkuId;

    /** 供应商id */
    private Integer vendorId;
}
