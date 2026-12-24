package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** 限时折扣商品 tigshop.time_discount_item */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("time_discount_item")
public class TimeDiscountItem extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer itemId;
    private Integer discountId;
    private Integer startTime;
    private Integer endTime;
    private Integer productId;
    /** [JSON] 参与折扣的 sku_id 数组；空表示全部规格 */
    private String skuIds;
    /** 折扣值：discount_type 1 折(如 8.5) 2 减金额 3 固定价 */
    private BigDecimal value;
    /** 1 折 2 减金额 3 固定价 */
    private Integer discountType;
}
