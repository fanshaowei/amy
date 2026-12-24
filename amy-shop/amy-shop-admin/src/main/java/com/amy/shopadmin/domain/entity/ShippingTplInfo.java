package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** ShippingTplInfo（amy_shop.shipping_tpl_info） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("shipping_tpl_info")
public class ShippingTplInfo extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 配送类型ID */
    private Integer shippingTypeId;

    /** 运费模板ID */
    private Integer shippingTplId;

    /** 是否包邮 */
    private Integer isFree;

    /** 是否默认 */
    private Integer isDefault;

    /** [JSON]地区信息，含id和name */
    private String regionData;

    /** 起重或起件 */
    private BigDecimal startNumber;

    /** 起价 */
    private BigDecimal startPrice;

    /** 每增重或增价 */
    private BigDecimal addNumber;

    /** 增价 */
    private BigDecimal addPrice;

    /** 满多少包邮件 */
    private BigDecimal freePrice;

    /** 按重还是按件，1:按件，2：按重 */
    private Integer pricingType;
}
