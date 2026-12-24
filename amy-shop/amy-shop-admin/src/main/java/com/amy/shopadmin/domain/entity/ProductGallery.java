package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 商品相册 tigshop.product_gallery */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_gallery")
public class ProductGallery extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer picId;
    private Integer productId;
    private String picUrl;
    private String picDesc;
    private String picThumb;
    private String picOriginal;
    private String picLarge;
    private Integer sortOrder;
}
