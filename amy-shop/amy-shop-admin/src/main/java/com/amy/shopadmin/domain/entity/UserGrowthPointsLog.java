package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 会员成长值日志 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_growth_points_log")
public class UserGrowthPointsLog extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer logId;
    private Integer userId;
    /** 成长值 */
    private Integer points;
    private Integer changeTime;
    private String changeDesc;
    private Integer changeType;
}
