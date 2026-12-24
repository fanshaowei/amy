package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.ProductGallery;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 商品相册数据层 */
@Mapper
public interface ProductGalleryMapper extends BaseMapper<ProductGallery> {
    List<ProductGallery> selectByProductId(@Param("productId") Integer productId);
}
