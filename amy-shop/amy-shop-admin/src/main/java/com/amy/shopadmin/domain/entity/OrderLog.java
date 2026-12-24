package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** OrderLog（amy_shop.order_log） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("order_log")
public class OrderLog extends ShopBaseEntity {

    /** 流水号 */
    @TableId(type = IdType.AUTO)
    private Integer logId;

    /** 被操作的订单id */
    private Integer orderId;

    /** 订单号 */
    private String orderSn;

    /** 操作管理员（后台） */
    private Integer adminId;

    /** 操作会员（前台） */
    private Integer userId;

    /** 操作备注 */
    private String description;

    /** 操作时间 */
    private Integer logTime;

    /** 店铺id */
    private Integer shopId;
}
