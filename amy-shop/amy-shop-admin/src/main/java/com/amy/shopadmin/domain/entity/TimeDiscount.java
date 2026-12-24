package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 限时折扣活动 tigshop.time_discount */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("time_discount")
public class TimeDiscount extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer discountId;
    private String promotionName;
    private Integer startTime;
    private Integer endTime;
    private Integer shopId;
    private Integer addTime;
}
