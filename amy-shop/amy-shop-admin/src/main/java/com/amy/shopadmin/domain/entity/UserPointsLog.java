package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 会员积分日志 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_points_log")
public class UserPointsLog extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer logId;
    private Integer userId;
    /** 变动积分 */
    private Integer points;
    /** 变动时间 */
    private Integer changeTime;
    /** 描述 */
    private String changeDesc;
    /** 类型 */
    private Integer changeType;
    /** 关联类型 */
    private Integer relationType;
    /** 关联id */
    private Integer relationId;
}
