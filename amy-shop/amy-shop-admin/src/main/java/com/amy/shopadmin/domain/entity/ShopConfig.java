package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 系统配置项（amy_shop.config），对齐 Tigshop app/model/setting/Config.php。
 *
 * <p>原版以 biz_code → biz_val 的键值表存放全部设置项，模型带 del 全局作用域（is_del=0）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("config")
public class ShopConfig extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 业务编码（camelCase，如 shopName / showMarketprice） */
    private String bizCode;

    /** 业务值（统一以字符串存储，读取时按 type_config 转 int） */
    private String bizVal;

    private Long createTime;

    private Long createById;

    private String createByName;

    private Long updateTime;

    private Long updateById;

    private String updateByName;

    /** 是否删除；0-否，1-是 */
    private Integer isDel;
}
