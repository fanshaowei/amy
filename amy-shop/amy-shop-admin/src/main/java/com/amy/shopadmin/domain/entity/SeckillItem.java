package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** 秒杀活动商品 tigshop.seckill_item */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("seckill_item")
public class SeckillItem extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer recId;
    private Integer seckillId;
    private Integer productId;
    private Integer skuId;
    private BigDecimal seckillPrice;
    private Integer seckillStock;
    private Integer seckillSales;
    /** 冗余活动起止时间，便于按时间查询冲突 */
    private Integer seckillStartTime;
    private Integer seckillEndTime;
}
