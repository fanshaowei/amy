package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 商品收藏 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("collect_product")
public class CollectProduct extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer collectId;
    private Integer userId;
    private Integer productId;
    private Integer addTime;
}
