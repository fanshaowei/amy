package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 会员等级变更日志 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_rank_log")
public class UserRankLog extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer id;
    private Integer userId;
    private Integer rankId;
    private Integer rankType;
    private String rankName;
    private Integer changeTime;
    private String remark;
}
