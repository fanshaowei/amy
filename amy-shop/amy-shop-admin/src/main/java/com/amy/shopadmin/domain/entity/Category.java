package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 商品分类 tigshop.category */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("category")
public class Category extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer categoryId;
    private String categoryName;
    private String keywords;
    private String categoryDesc;
    private Integer parentId;
    private Integer sortOrder;
    private String measureUnit;
    private Integer isShow;
    private String seoTitle;
    private String shortName;
    private String categoryPic;
    private String categoryIco;
    private Integer isHot;
    private String searchKeywords;
}
