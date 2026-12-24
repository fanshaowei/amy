package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 店铺收藏 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("collect_shop")
public class CollectShop extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer collectId;
    private Integer userId;
    private Integer shopId;
    private Integer addTime;
}
