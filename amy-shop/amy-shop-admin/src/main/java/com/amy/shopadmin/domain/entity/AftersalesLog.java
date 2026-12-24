package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** AftersalesLog（amy_shop.aftersales_log） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("aftersales_log")
public class AftersalesLog extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer logId;

    /** 售后申请id */
    private Integer aftersaleId;

    /** 申请原因 */
    private String logInfo;

    /** 添加时间 */
    private Integer addTime;

    /** 后台操作人 */
    private String adminName;

    /** 退款金额 */
    private BigDecimal refundMoney;

    /** 售后类型 */
    private Integer refundType;

    /** 售后描述 */
    private String refundDesc;

    /** 用户名 */
    private String userName;

    /** 回复图片 */
    private String returnPic;
}
