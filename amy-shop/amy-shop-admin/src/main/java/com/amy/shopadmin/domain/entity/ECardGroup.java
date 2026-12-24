package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 电子卡券分组 tigshop.e_card_group */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("e_card_group")
public class ECardGroup extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer groupId;
    private String groupName;
    private Integer shopId;
    private String remark;
    /** 0不使用 1使用 */
    private Integer isUse;
    private Integer addTime;
    private Integer upTime;
}
