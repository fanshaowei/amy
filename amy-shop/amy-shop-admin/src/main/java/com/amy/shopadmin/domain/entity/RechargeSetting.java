package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** 用户充值金额快捷表 tigshop.recharge_setting */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("recharge_setting")
public class RechargeSetting extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer rechargeId;
    private BigDecimal money;
    private BigDecimal discountMoney;
    private Integer sortOrder;
    private Integer isShow;
}
