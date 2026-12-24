package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Feedback;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 会员留言数据层 */
@Mapper
public interface FeedbackMapper extends BaseMapper<Feedback> {
}
