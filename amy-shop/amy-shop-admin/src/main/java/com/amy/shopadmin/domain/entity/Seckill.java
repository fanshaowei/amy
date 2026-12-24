package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 秒杀活动表 tigshop.seckill（时间列均为 Unix 秒） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("seckill")
public class Seckill extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer seckillId;
    private String seckillName;
    private Integer seckillStartTime;
    private Integer seckillEndTime;
    /** 限购数量 */
    private Integer seckillLimitNum;
    private Integer productId;
    /** 店铺ID，平台为 0 */
    private Integer shopId;
}
