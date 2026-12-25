package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.baomidou.mybatisplus.annotation.TableField;

/** 活动表 tigshop.promotion（优惠券创建/更新/删除时由 CouponService 同步） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("promotion")
public class Promotion extends ShopBaseEntity {
    /** 类型 1秒杀 2优惠券 3满减 4折扣 5满赠 6限时折扣 */
    public static final int TYPE_SECKILL = 1;
    public static final int TYPE_COUPON = 2;

    @TableId(type = IdType.AUTO)
    private Integer promotionId;
    private String promotionName;
    private Integer startTime;
    private Integer endTime;
    private Integer type;
    private Integer shopId;
    private Integer relationId;
    /** 活动范围：0 全部商品，3 指定商品，4 不含以下商品 */
    @TableField("`range`")
    private Integer range;
    /** [JSON] 活动范围相关信息 */
    private String rangeData;
    private String skuIds;
    private Integer isAvailable;
    private Integer isDelete;
}
