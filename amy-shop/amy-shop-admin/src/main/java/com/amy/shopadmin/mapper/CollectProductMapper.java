package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.CollectProduct;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 商品收藏数据层 */
@Mapper
public interface CollectProductMapper extends BaseMapper<CollectProduct> {
}
