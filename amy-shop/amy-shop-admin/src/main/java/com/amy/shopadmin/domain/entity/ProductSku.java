package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** 商品规格SKU tigshop.product_sku */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_sku")
public class ProductSku extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer skuId;
    private Integer productId;
    /** 规格值组合文本 */
    private String skuValue;
    /** [JSON] 规格值 */
    private String skuData;
    private String skuSn;
    private Integer skuStock;
    private String skuTsn;
    private BigDecimal skuPrice;
    private Integer vendorProductSkuId;
}
