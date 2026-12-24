package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 会员站内信 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_message")
public class UserMessage extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer messageId;
    private Integer messageLogId;
    private Integer userId;
    private Integer userRank;
    /** 是否已读 */
    private Integer isRead;
    /** 标题 */
    private String title;
    /** 内容 */
    private String content;
    /** 链接 */
    private String link;
    /** 时间 */
    private Integer addTime;
}
