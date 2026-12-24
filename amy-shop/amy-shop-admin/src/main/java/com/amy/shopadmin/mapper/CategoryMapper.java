package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Category;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 分类数据层：简单CRUD走BaseMapper，树形/带商品数的列表走XML */
@Mapper
public interface CategoryMapper extends BaseMapper<Category> {

    /** 后台分页列表（带子级/商品数），分页由拦截器完成 */
    List<Category> selectCategoryList(@Param("category") Category category);

    /** 全部分类（树形，前台 all/getAllCategory） */
    List<Category> selectAllCategory(@Param("parentId") Integer parentId,
                                     @Param("isShow") Integer isShow);

    /** 父级分类链（parentTree） */
    List<Category> selectParentTree(@Param("categoryId") Integer categoryId);

    /** 统计某分类下的商品数（删除校验用） */
    int countProductByCategory(@Param("categoryId") Integer categoryId);
}
