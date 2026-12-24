package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.OrderCouponDetail;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 订单优惠券明细数据层：单表CRUD由MyBatis-Plus BaseMapper提供 */
@Mapper
public interface OrderCouponDetailMapper extends BaseMapper<OrderCouponDetail> {
}
