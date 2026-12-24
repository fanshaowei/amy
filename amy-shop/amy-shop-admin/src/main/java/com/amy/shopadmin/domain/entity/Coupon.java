package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

/** 优惠券 tigshop.coupon */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("coupon")
public class Coupon extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer couponId;
    private String couponName;
    /** 优惠券金额（满减券） */
    private BigDecimal couponMoney;
    /** 优惠券折扣（折扣券，0.1 - 9.9） */
    private BigDecimal couponDiscount;
    private String couponDesc;
    /** 1 满减券，2 折扣券 */
    private Integer couponType;
    /** 使用范围：0 全部商品，3 指定商品，4 不包含指定商品 */
    private Integer sendRange;
    /** [JSON] 使用范围相关信息 */
    private String sendRangeData;
    private BigDecimal minOrderAmount;
    /** 已废弃：可领取开始/结束时间 */
    private Integer sendStartDate;
    private Integer sendEndDate;
    /** 用券时间方式：0 领取后 N 天内可用，1 固定时间范围 */
    private Integer sendType;
    private Integer useDay;
    private Integer useStartDate;
    private Integer useEndDate;
    private Integer isShow;
    /** 全场通用券（跨店铺） */
    private Integer isGlobal;
    /** 0 无限制，1 新人专享，2 会员专享 */
    private Integer isNewUser;
    private Integer enabledClickGet;
    /** [JSON] 仅限会员等级 */
    private String limitUserRank;
    private Integer shopId;
    private Integer isDelete;
    /** 每个用户限领次数，0 不限 */
    private Integer limitNum;
    /** 延迟天数，0 立即生效 */
    private Integer delayDay;
    /** 发放总量 */
    private Integer sendNum;
    /** 折扣券优惠金额上限，0 不限 */
    private BigDecimal maxOrderAmount;
    /** 优惠单位：1 元，2 件 */
    private Integer couponUnit;
    /** 满减类型：1 满多少，2 无门槛 */
    private Integer reduceType;
    private Integer addTime;

    /** 非表字段：原版 Model 的 JSON 数组形态，供表单回显 */
    @TableField(exist = false)
    private List<Integer> sendRangeDataList;
    @TableField(exist = false)
    private List<Integer> limitUserRankList;
}
