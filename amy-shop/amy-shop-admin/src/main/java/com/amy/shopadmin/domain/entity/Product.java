package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** 商品SPU tigshop.product */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product")
public class Product extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer productId;
    private String productName;
    private String productSn;
    private String productTsn;
    private Integer productStock;
    private BigDecimal productPrice;
    private BigDecimal marketPrice;
    private Integer shippingTplId;
    /** 1上架 0下架 */
    private Integer productStatus;
    /** 1普通 2虚拟 3卡密 4付费内容 */
    private Integer productType;
    private Integer categoryId;
    private Integer brandId;
    private Integer shopId;
    private String keywords;
    private Integer shopCategoryId;
    /** 0待审 1通过 2未通过 */
    private Integer checkStatus;
    private String checkReason;
    private Integer clickCount;
    private BigDecimal productWeight;
    private Integer isPromote;
    private Integer isPromoteActivity;
    private BigDecimal promotePrice;
    private Integer promoteStartDate;
    private Integer promoteEndDate;
    private Integer seckillMaxNum;
    private String productBrief;
    private String productDesc;
    private String picUrl;
    private String picThumb;
    private String picOriginal;
    private String commentTag;
    private Integer freeShipping;
    private Integer integral;
    private Integer addTime;
    private Integer sortOrder;
    private Integer storeSortOrder;
    /** 0正常 1删除（回收站） */
    private Integer isDelete;
    private Integer isBest;
    private Integer isNew;
    private Integer isHot;
    private Integer lastUpdate;
    private String remark;
    private Integer giveIntegral;
    private Integer rankIntegral;
    private Integer suppliersId;
    private Integer virtualSales;
    private Integer limitNumber;
    private String productCare;
    /** [JSON] 关联推荐商品id */
    private String productRelated;
    /** [JSON] 服务项id */
    private String productServiceIds;
    private Integer isSupportReturn;
    private Integer isSupportCod;
    private String productVideo;
    private BigDecimal prepayPrice;
    private Integer cardGroupId;
    private String virtualSample;
    private String paidContent;
    private Integer noShipping;
    private Integer fixedShippingType;
    private BigDecimal fixedShippingFee;
    private Integer vendorProductId;
    private Integer vendorId;
}
