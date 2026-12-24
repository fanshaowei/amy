package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 会员等级配置 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_rank_config")
public class UserRankConfig extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer id;
    private String code;
    private Integer rankType;
    /** [JSON] */
    private String data;
}
