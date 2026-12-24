package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 会员留言/咨询 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("feedback")
public class Feedback extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer id;
    /** 父id */
    private Integer parentId;
    private Integer userId;
    private String username;
    private String email;
    private String mobile;
    /** 标题 */
    private String title;
    /** 类型 */
    private Integer type;
    /** 状态 */
    private Integer status;
    /** 内容 */
    private String content;
    /** 时间 */
    private Integer addTime;
    /** 图片[JSON] */
    private String feedbackPics;
    private Integer productId;
    private Integer orderId;
    private String complaintInfo;
    private Integer shopId;
}
