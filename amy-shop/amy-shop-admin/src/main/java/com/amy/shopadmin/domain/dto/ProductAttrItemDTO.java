package com.amy.shopadmin.domain.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 商品属性值项（对齐 Tigshop 商品编辑 attrList 结构）
 *
 * @author amy
 */
@Data
public class ProductAttrItemDTO {
    /** 属性类型：0普通 1规格 2附加规格（由分组决定，可忽略入参） */
    private Integer attrType;
    /** 属性名（由分组决定，可忽略入参） */
    private String attrName;
    /** 属性值 */
    private String attrValue;
    /** 附加金额（附加规格用） */
    private BigDecimal attrPrice;
    /** 属性颜色 */
    private String attrColor;
    /** 规格图片（资源key） */
    private String attrPic;
    /** 规格缩略图（资源key） */
    private String attrPicThumb;
}
