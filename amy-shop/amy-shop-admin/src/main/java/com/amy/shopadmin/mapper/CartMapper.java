package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Cart;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/** 购物车数据层：join商品/SKU取出实时价格库存走XML */
@Mapper
public interface CartMapper extends BaseMapper<Cart> {

    /**
     * 购物车列表（关联商品/SKU，带出实时价格、库存、商品名、状态）
     * 返回 Map 便于透传 sku_price/stock/product_status 等非Cart列
     */
    List<Map<String, Object>> selectCartList(@Param("userId") Integer userId,
                                             @Param("isChecked") Boolean isChecked,
                                             @Param("type") Integer type,
                                             @Param("productId") Integer productId);

    /** 按店铺分组的购物车（结算页用） */
    List<Map<String, Object>> selectCartListGroupByShop(@Param("userId") Integer userId,
                                                        @Param("type") Integer type);
}
