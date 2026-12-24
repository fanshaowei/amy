package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** OrderSplitLog（amy_shop.order_split_log） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("order_split_log")
public class OrderSplitLog extends ShopBaseEntity {

    /** 拆份订单 */
    @TableId(type = IdType.AUTO)
    private Integer logId;

    /** 父订单id */
    private Integer parentOrderId;

    /** 拆分后的订单id */
    private Integer orderId;

    /** 拆分时间 */
    private Integer splitTime;

    /** 父订单信息 */
    private String parentOrderData;
}
