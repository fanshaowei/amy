package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 首页分类栏 tigshop.mobile_cat_nav（child_cat_ids/brand_ids/img_url 兼容 JSON 与逗号串） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mobile_cat_nav")
public class MobileCatNav extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer mobileCatNavId;
    private Integer categoryId;
    private String catColor;
    private String childCatIds;
    private String brandIds;
    private Integer isShow;
    private String imgUrl;
    private Integer sortOrder;
    private String catNameAlias;
}
