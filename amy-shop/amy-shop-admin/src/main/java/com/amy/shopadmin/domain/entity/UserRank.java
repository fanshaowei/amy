package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 会员等级 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_rank")
public class UserRank extends ShopBaseEntity {
    /** 等级id */
    @TableId(type = IdType.AUTO)
    private Integer rankId;
    /** 等级名称 */
    private String rankName;
    /** 最小成长值 */
    private Integer minGrowthPoints;
    /** 最大成长值 */
    private Integer maxGrowthPoints;
    /** 折扣 */
    private BigDecimal discount;
    /** 显示价格 */
    private Integer showPrice;
    /** 等级类型 */
    private Integer rankType;
    /** 等级图标 */
    private String rankLogo;
    /** 等级ico */
    private String rankIco;
    /** 等级背景 */
    private String rankBg;
    /** 等级积分 */
    private String rankPoint;
    /** 免运费 */
    private Integer freeShipping;
    /** 卡片类型 */
    private Integer rankCardType;
    /** 权益[JSON] */
    private String rights;
    /** 等级 */
    private String rankLevel;
}
