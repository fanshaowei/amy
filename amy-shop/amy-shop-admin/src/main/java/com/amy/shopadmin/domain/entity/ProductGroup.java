package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 商品分组 tigshop.product_group */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_group")
public class ProductGroup extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer productGroupId;
    private String productGroupName;
    private String productGroupSn;
    private String productGroupDescription;
    /** [JSON] 商品id集合 */
    private String productIds;
    private Integer addTime;
    private Integer shopId;
}
