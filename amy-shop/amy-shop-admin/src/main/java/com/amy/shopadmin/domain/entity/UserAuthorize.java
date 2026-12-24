package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 会员第三方授权 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_authorize")
public class UserAuthorize extends ShopBaseEntity {
    /** 授权id */
    @TableId(type = IdType.AUTO)
    private Integer authorizeId;
    /** 类型 */
    private Integer authorizeType;
    private Integer userId;
    /** openid */
    private String openId;
    /** 原始数据 */
    private String openData;
    private String openName;
    private String openPhoto;
    /** unionid */
    private String unionid;
    private Integer addTime;
}
