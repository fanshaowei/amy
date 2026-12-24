package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Region;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 地区数据层 */
@Mapper
public interface RegionMapper extends BaseMapper<Region> {
}
