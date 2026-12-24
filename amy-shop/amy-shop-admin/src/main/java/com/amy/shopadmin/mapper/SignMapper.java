package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Sign;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 会员签到数据层 */
@Mapper
public interface SignMapper extends BaseMapper<Sign> {
}
