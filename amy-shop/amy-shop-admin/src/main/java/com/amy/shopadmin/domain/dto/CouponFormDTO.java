package com.amy.shopadmin.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 优惠券新增/编辑请求（对齐 Tigshop Coupon::requestData + CouponFormState）
 * 日期用字符串传递，由后端 CouponService::dataJudge 转成 Unix 秒；
 * JSON 字段用数组，落库时序列化成 JSON 字符串（对应原版 Model 的 $json 配置）。
 *
 * @author amy
 */
@Data
public class CouponFormDTO {
    private Integer couponId;
    private String couponName;
    private String couponDesc;
    private BigDecimal couponMoney;
    private BigDecimal couponDiscount;
    /** 1 满减券，2 折扣券 */
    private Integer couponType;
    /** 0 全部商品，3 指定商品，4 不包含指定商品 */
    private Integer sendRange;
    private List<Integer> sendRangeData;
    private BigDecimal minOrderAmount;
    private BigDecimal maxOrderAmount;
    /** 0 领券后 N 天内，1 固定时间范围 */
    private Integer sendType;
    /** yyyy-MM-dd HH:mm:ss */
    private String useStartDate;
    private String useEndDate;
    private Integer delayDay;
    private Integer useDay;
    private Integer sendNum;
    private Integer limitNum;
    /** 1 满多少，2 无门槛 */
    private Integer reduceType;
    /** 1 元，2 件 */
    private Integer couponUnit;
    private Integer isShow;
    private Integer isGlobal;
    /** 0 无限制，1 新人专享，2 会员专享 */
    private Integer isNewUser;
    private Integer enabledClickGet;
    private List<Integer> limitUserRank;
    private Integer shopId;
}
