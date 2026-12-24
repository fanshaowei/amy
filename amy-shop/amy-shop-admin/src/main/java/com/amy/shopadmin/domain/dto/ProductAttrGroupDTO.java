package com.amy.shopadmin.domain.dto;

import lombok.Data;

import java.util.List;

/**
 * 商品属性分组（对齐 Tigshop 商品编辑 attrList.normal/spe/extra 元素）
 *
 * @author amy
 */
@Data
public class ProductAttrGroupDTO {
    /** 属性名/规格名 */
    private String attrName;
    /** 该属性名下的值列表 */
    private List<ProductAttrItemDTO> attrList;
}
