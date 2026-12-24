package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 收货地址 tigshop.user_address */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_address")
public class UserAddress extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer addressId;
    private String addressTag;
    private Integer userId;
    private String consignee;
    private String email;
    /** [JSON] 地区id */
    private String regionIds;
    /** [JSON] 地区名称 */
    private String regionNames;
    private String address;
    private String postcode;
    private String telephone;
    private String mobile;
    private Integer isDefault;
    private Integer isSelected;
}
