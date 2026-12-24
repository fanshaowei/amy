package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** Cart（amy_shop.cart） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("cart")
public class Cart extends ShopBaseEntity {

    /** 自增id号 */
    @TableId(type = IdType.AUTO)
    private Integer cartId;

    /** 用户登录ID;取自session */
    private Integer userId;

    /** 商品id */
    private Integer productId;

    /** 货号 */
    private String productSn;

    /** 商品缩略图 */
    private String picThumb;

    /** 市场价 */
    private BigDecimal marketPrice;

    /** 添加时的价格 */
    private BigDecimal originalPrice;

    /** 数量 */
    private Integer quantity;

    /** 规格ID */
    private Integer skuId;

    /** 【JSON】sku信息[{sku_id,sku_value,sku_name}] */
    private String skuData;

    /** 商品类型，1：实体，2：虚拟 */
    private Integer productType;

    /** 是否选中 */
    private Integer isChecked;

    /** 店铺id */
    private Integer shopId;

    /** 类型：1：普通购物车商品，2：拼团,3积分兑换4赠品，5砍一砍 6 虚拟 7 付费商品 8 卡密商品 */
    private Integer type;

    /** 购物车商品更新时间 */
    private Integer updateTime;

    /** 分销员 */
    private Integer salesmanId;

    /** 【JSON】附加属性信息[{attr_id,attr_value,attr_name}] */
    private String extraSkuData;
}
