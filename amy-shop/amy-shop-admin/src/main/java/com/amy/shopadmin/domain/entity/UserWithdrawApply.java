package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.Map;

/** 会员提现申请 user_withdraw_apply（对齐 Tigshop app/model/finance/UserWithdrawApply） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_withdraw_apply")
public class UserWithdrawApply extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer id;
    private Integer userId;
    private BigDecimal amount;
    private Integer addTime;
    private Integer finishedTime;
    private String postscript;
    private Integer status;

    /** 表字段 account_data（JSON 文本，原版 setAccountDataAttr 以 camelCase 存储） */
    @JsonIgnore
    @TableField("account_data")
    private String accountDataRaw;

    /** 出参 accountData（camelCase Map，与原版 getAccountDataAttr 一致） */
    @TableField(exist = false)
    private Map<String, Object> accountData;

    /** 原版 append("status_type")：待处理 / 已完成 / 拒绝申请 */
    @TableField(exist = false)
    private String statusType;

    /** 原版 user 关联 bind(["username"]) 绑定到父模型的 username 字段 */
    @TableField(exist = false)
    private String username;

    /** 原版 with("user") */
    @TableField(exist = false)
    private Map<String, Object> user;
}
