package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** 商品属性 tigshop.product_attributes */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_attributes")
public class ProductAttributes extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer attributesId;
    private Integer productId;
    /** 0普通 1规格 2附加规格 */
    private Integer attrType;
    private String attrName;
    private String attrValue;
    private BigDecimal attrPrice;
    private String attrColor;
    private String attrPic;
    private String attrPicThumb;
}
