package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Promotion;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 活动数据层：优惠券 CouponService 同步写入 */
@Mapper
public interface PromotionMapper extends BaseMapper<Promotion> {
}
