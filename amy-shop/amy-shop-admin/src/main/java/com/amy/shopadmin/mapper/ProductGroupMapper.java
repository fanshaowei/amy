package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.ProductGroup;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 商品分组数据层：单表CRUD由MyBatis-Plus BaseMapper提供 */
@Mapper
public interface ProductGroupMapper extends BaseMapper<ProductGroup> {
}
