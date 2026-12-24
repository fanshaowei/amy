package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 站内信模板/发送日志 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_message_log")
public class UserMessageLog extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer messageLogId;
    private Integer messageType;
    private Integer sendUserType;
    /** 用户id[JSON] */
    private String userIds;
    private Integer userRank;
    private String messageTitle;
    private String messageContent;
    private String messageLink;
    private Integer sendTime;
    /** 是否撤回 */
    private Integer isRecall;
}
