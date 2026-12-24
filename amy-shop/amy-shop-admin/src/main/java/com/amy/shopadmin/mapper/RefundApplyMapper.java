package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.RefundApply;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 退款申请数据层：单表CRUD由MyBatis-Plus BaseMapper提供 */
@Mapper
public interface RefundApplyMapper extends BaseMapper<RefundApply> {
}
