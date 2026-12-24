package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Comment;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 商品评价/评论晒单数据层 */
@Mapper
public interface CommentMapper extends BaseMapper<Comment> {
}
