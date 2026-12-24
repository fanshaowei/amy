package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** AftersalesItem（amy_shop.aftersales_item） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("aftersales_item")
public class AftersalesItem extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer aftersalesItemId;

    /** 订单商品id */
    private Integer orderItemId;

    /** 申请数量 */
    private Integer number;

    /** 售后申请id */
    private Integer aftersaleId;
}
