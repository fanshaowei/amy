package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.ProductAttributes;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 商品属性数据层：单表CRUD由MyBatis-Plus BaseMapper提供 */
@Mapper
public interface ProductAttributesMapper extends BaseMapper<ProductAttributes> {
}
