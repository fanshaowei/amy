package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 品牌 tigshop.brand */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("brand")
public class Brand extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer brandId;
    private String brandName;
    private String brandLogo;
    private String brandDesc;
    private String siteUrl;
    private Integer sortOrder;
    private Integer isShow;
    private String brandType;
    private Integer brandIsHot;
    private String firstWord;
    private Integer checkStatus;
    private String brandEnName;
    private Integer shopId;
    /** 审核状态 0待审 1通过 2拒绝 */
    private Integer status;
    private String rejectRemark;
}
