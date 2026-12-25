package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.Map;
import java.time.LocalDate;

/** 会员 tigshop.user */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user")
public class User extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer userId;
    private String username;
    private String avatar;
    private String mobile;
    private Integer mobileValidated;
    private String email;
    private Integer emailValidated;
    private String nickname;
    /** bcrypt(password_hash) */
    private String password;
    private LocalDate birthday;
    private BigDecimal balance;
    private BigDecimal frozenBalance;
    private Integer points;
    private Integer growthPoints;
    private Integer addressId;
    private Integer regTime;
    private Integer lastLogin;
    private String lastIp;
    private Integer rankId;
    private Integer referrerUserId;
    /** 1公众号 2小程序 3H5 4PC 5APP */
    private Integer fromTag;
    private Integer isSvip;
    private Integer svipExpireTime;
    private Integer orderCount;
    private BigDecimal orderAmount;
    /** [JSON] 历史浏览商品id */
    private String historyProductIds;
    private String wechatImg;
    private Integer isCompanyAuth;
    /** 0禁用 1启用 */
    private Integer status;

    /** 非表字段：会员等级名称（后台列表展示） */
    @TableField(exist = false)
    private String rankName;
    /** 非表字段：会员等级图标 */
    @TableField(exist = false)
    private String rankLogo;
    /** 非表字段：来源名称 */
    @TableField(exist = false)
    private String fromTagName;
    /** 非表字段：默认收货地址，对齐原版 UserService::getDetail 的 user_address 关联 */
    @TableField(exist = false)
    private Map<String, Object> userAddress;
}
