package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Coupon;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 优惠券数据层：单表 CRUD 由 MyBatis-Plus BaseMapper 提供 */
@Mapper
public interface CouponMapper extends BaseMapper<Coupon> {
}
