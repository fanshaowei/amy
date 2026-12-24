package com.amy.shopadmin.service;

import com.amy.shopadmin.domain.entity.Category;
import com.baomidou.mybatisplus.spring.service.IService;

import java.util.List;

/** 分类服务 */
public interface ICategoryService extends IService<Category> {

    /** 后台分页列表 */
    List<Category> selectCategoryList(Category category);

    /** 全部分类（可选父级/是否显示） */
    List<Category> selectAllCategory(Integer parentId, Integer isShow);

    /** 父级分类链 */
    List<Category> selectParentTree(Integer categoryId);

    /** 热门分类（前台首页分类栏） */
    List<Category> listAllHot();

    /** 删除分类：有子级或商品时拒绝，返回是否成功 */
    boolean deleteCategory(Integer categoryId);

    /** 商品转移到目标分类 */
    boolean moveCat(Integer categoryId, Integer targetCatId);
}
