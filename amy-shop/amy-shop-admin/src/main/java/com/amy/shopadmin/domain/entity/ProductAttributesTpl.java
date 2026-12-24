package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 属性模板 tigshop.product_attributes_tpl */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_attributes_tpl")
public class ProductAttributesTpl extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer tplId;
    private String tplName;
    /** [JSON] 属性内容 */
    private String tplData;
    private Integer shopId;
}
