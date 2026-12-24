package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** LogisticsApiLog（amy_shop.logistics_api_log） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("logistics_api_log")
public class LogisticsApiLog extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 商城订单号 */
    private Integer orderId;

    /** 快递订单编号 */
    private String orderCode;

    /** 物流单号 */
    private String logisticCode;

    /** 发起时间 */
    private Integer addTime;

    /** 返回模板 */
    private String printTemplate;
}
