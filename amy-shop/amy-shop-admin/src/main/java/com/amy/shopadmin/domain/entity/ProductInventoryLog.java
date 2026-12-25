package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.baomidou.mybatisplus.annotation.TableField;

/** 商品库存日志 tigshop.product_inventory_log */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_inventory_log")
public class ProductInventoryLog extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer logId;
    private Integer productId;
    private Integer specId;
    /** 剩余库存 */
    private Integer number;
    private Integer addTime;
    /** 原始库存 */
    private Integer oldNumber;
    /** 1增 2减 */
    private Integer type;
    private Integer changeNumber;
    /** desc 为 MySQL 关键字，映射到 描述列 */
    @TableField("`desc`")
    private String changeDesc;
    private Integer shopId;
}
