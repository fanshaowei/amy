package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** 满减/满折/满赠活动 tigshop.product_promotion */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_promotion")
public class ProductPromotion extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer promotionId;
    private String promotionName;
    private Integer startTime;
    private Integer endTime;
    /** [JSON] 仅限会员等级 */
    private String limitUserRank;
    @TableField("`range`")
    private Integer range;
    /** [JSON] 活动范围商品 */
    private String rangeData;
    private BigDecimal minOrderAmount;
    private BigDecimal maxOrderAmount;
    /** 1 满减 2 满折 3 赠品 */
    private Integer promotionType;
    /** [JSON] 规则明细 */
    private String promotionTypeData;
    private Integer isAvailable;
    private Integer sortOrder;
    private Integer shopId;
    /** 0 每满 1 满 */
    private Integer rulesType;
    /** 1 元 2 件 */
    private Integer unit;
}
