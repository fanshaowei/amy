package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Brand;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 品牌数据层：单表CRUD由MyBatis-Plus BaseMapper提供 */
@Mapper
public interface BrandMapper extends BaseMapper<Brand> {
}
