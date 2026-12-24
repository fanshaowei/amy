package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 消息模板 tigshop.message_template（小程序订阅消息模板）
 *
 * @author amy
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("message_template")
public class MessageTemplate extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer id;
    private Integer messageId;
    /** 模板类型：2 小程序 */
    private Integer type;
    private String templateName;
    private String toUserid;
    /** 小程序订阅消息模板id */
    private String templateId;
    private String templateNum;
    private String content;
}
