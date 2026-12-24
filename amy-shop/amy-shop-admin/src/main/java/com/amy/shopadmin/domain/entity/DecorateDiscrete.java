package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 散模块装修 tigshop.decorate_discrete（data 为 JSON 文本） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("decorate_discrete")
public class DecorateDiscrete extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer id;
    private String decorateSn;
    private String decorateName;
    /** JSON 数据，如 mobileNav 的 navList */
    private String data;
    private Integer shopId;
}
