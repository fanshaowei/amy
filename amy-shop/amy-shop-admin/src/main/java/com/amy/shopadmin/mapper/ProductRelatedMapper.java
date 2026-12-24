package com.amy.shopadmin.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 关联商品 product_related */
@Mapper
public interface ProductRelatedMapper {

    @Select("select related_product_id from product_related where product_id = #{productId}")
    List<Integer> selectRelatedIds(@Param("productId") Integer productId);
}
