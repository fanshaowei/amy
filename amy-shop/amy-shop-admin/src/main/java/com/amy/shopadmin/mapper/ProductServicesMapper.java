package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.ProductServices;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 商品服务数据层：单表CRUD由MyBatis-Plus BaseMapper提供 */
@Mapper
public interface ProductServicesMapper extends BaseMapper<ProductServices> {
}
