package com.amy.shopadmin.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 装修模板分享码 tigshop.decorate_share */
@Data
@TableName("decorate_share")
public class DecorateShare {
    @TableId(type = IdType.AUTO)
    private Integer shareId;
    private String shareSn;
    private String shareToken;
    private Integer decorateId;
    private Integer validTime;
    private Integer createTime;
    private Integer updateTime;
}
