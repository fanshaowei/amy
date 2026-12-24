package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.UserRank;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 会员等级数据层 */
@Mapper
public interface UserRankMapper extends BaseMapper<UserRank> {
}
