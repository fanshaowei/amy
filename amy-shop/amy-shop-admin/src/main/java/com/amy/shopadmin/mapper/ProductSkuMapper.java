package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.ProductSku;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 商品SKU数据层 */
@Mapper
public interface ProductSkuMapper extends BaseMapper<ProductSku> {

    /** 按商品id查SKU列表（后台详情/前台详情） */
    List<ProductSku> selectSkuByProductId(@Param("productId") Integer productId);

    /** 批量按SKU id查（购物车/批量价格） */
    List<ProductSku> selectSkuByIds(@Param("ids") List<Integer> ids);
}
