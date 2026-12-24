package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 电子卡券 tigshop.e_card */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("e_card")
public class ECard extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer cardId;
    private Integer groupId;
    private String cardNumber;
    private String cardPwd;
    /** 0未使用 1已使用 */
    private Integer isUse;
    private Integer orderId;
    private Integer orderItemId;
    private Integer addTime;
    private Integer upTime;
}
