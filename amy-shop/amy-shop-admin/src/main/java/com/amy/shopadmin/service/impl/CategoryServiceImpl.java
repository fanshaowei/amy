package com.amy.shopadmin.service.impl;

import com.amy.shopadmin.domain.entity.Category;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.mapper.CategoryMapper;
import com.amy.shopadmin.mapper.ProductMapper;
import com.amy.shopadmin.service.ICategoryService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 分类服务实现 */
@RequiredArgsConstructor
@Service
public class CategoryServiceImpl extends ServiceImpl<CategoryMapper, Category> implements ICategoryService {

    private final ProductMapper productMapper;

    @Override
    public List<Category> selectCategoryList(Category category) {
        return baseMapper.selectCategoryList(category);
    }

    @Override
    public List<Category> selectAllCategory(Integer parentId, Integer isShow) {
        return baseMapper.selectAllCategory(parentId, isShow);
    }

    @Override
    public List<Category> selectParentTree(Integer categoryId) {
        return baseMapper.selectParentTree(categoryId);
    }

    @Override
    public List<Category> listAllHot() {
        // 对齐 CategoryService::getHotCategory：is_show=1、is_hot=1，sort_order desc limit 20
        return list(Wrappers.<Category>lambdaQuery()
                .eq(Category::getIsHot, 1)
                .eq(Category::getIsShow, 1)
                .orderByDesc(Category::getSortOrder)
                .last("limit 20"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCategory(Integer categoryId) {
        // 存在子分类不允许删除
        long children = count(Wrappers.<Category>lambdaQuery().eq(Category::getParentId, categoryId));
        if (children > 0) {
            return false;
        }
        // 分类下有商品不允许删除
        if (baseMapper.countProductByCategory(categoryId) > 0) {
            return false;
        }
        return removeById(categoryId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean moveCat(Integer categoryId, Integer targetCatId) {
        Product update = new Product();
        update.setCategoryId(targetCatId);
        productMapper.update(update, Wrappers.<Product>lambdaUpdate()
                .eq(Product::getCategoryId, categoryId));
        return true;
    }
}
