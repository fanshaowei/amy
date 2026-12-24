package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 余额变动日志 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_balance_log")
public class UserBalanceLog extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer logId;
    private Integer userId;
    private BigDecimal balance;
    private BigDecimal frozenBalance;
    private BigDecimal beforeFrozenBalance;
    private BigDecimal afterFrozenBalance;
    private BigDecimal newBalance;
    private BigDecimal newFrozenBalance;
    private Integer changeTime;
    private String changeDesc;
    private Integer changeType;
    private BigDecimal afterBalance;
}
