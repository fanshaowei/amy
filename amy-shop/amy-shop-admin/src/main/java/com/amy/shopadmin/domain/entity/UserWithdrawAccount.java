package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 会员提现账号 user_withdraw_account */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_withdraw_account")
public class UserWithdrawAccount extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer accountId;
    private Integer userId;
    /** 1 银行卡 2 支付宝 3 微信 */
    private Integer accountType;
    private String accountName;
    private String accountNo;
    private String identity;
    private String bankName;
}
