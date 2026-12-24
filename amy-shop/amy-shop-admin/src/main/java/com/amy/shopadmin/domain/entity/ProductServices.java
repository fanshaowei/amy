package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 商品服务项 tigshop.product_services */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_services")
public class ProductServices extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer productServiceId;
    private String productServiceName;
    private String productServiceDesc;
    private String icoImg;
    private Integer sortOrder;
    /** 默认开启 */
    private Integer defaultOn;
    private Integer shopId;
}
