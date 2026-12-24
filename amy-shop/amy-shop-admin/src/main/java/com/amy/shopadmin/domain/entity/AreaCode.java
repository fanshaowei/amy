package com.amy.shopadmin.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 区号维护 amy_shop.area_code */
@Data
@TableName("area_code")
public class AreaCode {

    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** 区号 */
    private String code;

    /** 名称 */
    private String name;

    /** 是否开启：1是 0否 */
    private Integer isAvailable;

    /** 是否默认：1是 0否 */
    private Integer isDefault;
}
