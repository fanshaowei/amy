package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 活动赠品 tigshop.product_gift */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_gift")
public class ProductGift extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer giftId;
    private String giftName;
    private Integer giftStock;
    private Integer productId;
    private Integer skuId;
    private Integer shopId;
}
