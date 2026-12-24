package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** OrderConfig（amy_shop.order_config） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("order_config")
public class OrderConfig extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 店铺id */
    private Integer shopId;

    /** 编码 */
    private String code;

    /** [json]配置数据 */
    private String data;
}
