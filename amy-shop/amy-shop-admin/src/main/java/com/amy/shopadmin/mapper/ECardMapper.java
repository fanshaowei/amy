package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.ECard;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 电子卡券数据层：单表CRUD由MyBatis-Plus BaseMapper提供 */
@Mapper
public interface ECardMapper extends BaseMapper<ECard> {
}
