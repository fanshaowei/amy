package com.amy.shopadmin.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 店铺表 shop：订单导出等场景按店铺 id 取店铺名称 */
@Mapper
public interface ShopMapper {

    @Select("select shop_title from shop where shop_id = #{shopId} limit 1")
    String selectShopTitle(@Param("shopId") Integer shopId);
}
