package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.UserAuthorize;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 会员第三方授权数据层 */
@Mapper
public interface UserAuthorizeMapper extends BaseMapper<UserAuthorize> {
}
