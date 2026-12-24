package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.ShippingType;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 配送类型数据层 */
@Mapper
public interface ShippingTypeMapper extends BaseMapper<ShippingType> {

    IPage<ShippingType> selectPageList(Page<ShippingType> page,
                                   @Param("keyword") String keyword,
                                   @Param("shopId") Integer shopId);
}
